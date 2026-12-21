package com.lwx.forgeborneodyssey.client.renderer;

import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/**
 * 村民干活时往右手（hand_right 骨骼）上挂一把家伙：石锤、骨针、石锄、刮刀。
 * 出门上工/收工回家路上则往胸前（chest 骨骼）挂一捆柴/一匹布/一团泥（carry 走姿）。
 *
 * <p>变体自带武器的（族长木杖、武士石矛）几何本来就长在 hand_right 上，这里给空栈不重复叠。
 * 贴图区域是物品自己的（handheld 朝 +Y 向上），所以要绕 X 轴翻 195° 让柄尾朝掌心外，
 * 再沿手骨局部 -Y 挪到掌心里；物品 NONE 变换下以模型原点为中心跨 0.5 格，缩放后按长度贴手。
 */
public class XiaVillagerHeldToolLayer extends BlockAndItemGeoLayer<XiaVillagerEntity> {

    public XiaVillagerHeldToolLayer(GeoRenderer<XiaVillagerEntity> renderer) {
        super(renderer, (bone, entity) -> ItemStack.EMPTY, (bone, entity) -> null);
    }

    @Override
    protected ItemStack getStackForBone(GeoBone bone, XiaVillagerEntity entity) {
        if ("hand_right".equals(bone.getName()) && entity.isWorking() && !entity.isAsleep()) {
            return entity.getWorkToolStack();
        }
        if ("chest".equals(bone.getName()) && !entity.getCarryStack().isEmpty() && !entity.isWorking()
                && !entity.isAsleep()) {
            return entity.getCarryStack();
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, XiaVillagerEntity entity) {
        return ItemDisplayContext.NONE;
    }

    @Override
    protected void renderStackForBone(PoseStack poseStack, GeoBone bone, ItemStack stack,
                                      XiaVillagerEntity animatable, MultiBufferSource bufferSource,
                                      float partialTick, int packedLight, int packedOverlay) {
        if (stack.isEmpty()) {
            return;
        }
        if ("chest".equals(bone.getName())) {
            float carryScale = animatable.getCarryScale();
            if (carryScale <= 0.0F) {
                return;
            }
            poseStack.pushPose();
            // 抱在胸前：胸骨原点在胸口偏上，往下挪一点、往身前挪半格，再横着放（绕 Z 转 90°）
            poseStack.translate(0.0F, -0.075F, -0.33F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            poseStack.scale(carryScale, carryScale, carryScale);
            super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
            poseStack.popPose();
            return;
        }
        float scale = animatable.getWorkToolScale();
        if (scale <= 0.0F) {
            return;
        }
        poseStack.pushPose();
        // 手骨局部 -Y 是手指方向，-0.075 是掌心（hand cube 中心）；工具按长度把柄尾留在掌外
        poseStack.translate(0.0F, -0.075F - 0.28F * scale * 0.966F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(195.0F));
        poseStack.scale(scale, scale, scale);
        super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
