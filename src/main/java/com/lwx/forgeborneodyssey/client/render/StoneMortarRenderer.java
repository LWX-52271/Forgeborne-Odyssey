package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.StoneMortarBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;

/**
 * 石臼里摊着的料，和那根会动的杵。
 *
 * <p>为什么要画料：臼没有 GUI，放料、开舂、取回全是右键；捣的进度只在动作条上报一下。
 * 不画的话玩家看不见臼里到底有没有料、是几件、捣到哪一步了——尤其捣药要两纤维一花，
 * 少放一件就得靠数动作条。
 *
 * <p>杵原来画死在方块模型里，舂起来一动不动，看着像块木头插在石头上。现在方块模型只留臼身
 * （block/stone_mortar_body），杵单独一个模型由这里画，按上一次捣下去的游戏刻算抬多高：
 * 捣下去先抬到顶再砸回来，六个游戏刻一轮。
 */
@OnlyIn(Dist.CLIENT)
public class StoneMortarRenderer implements BlockEntityRenderer<StoneMortarBlockEntity> {

    private static final ResourceLocation PESTLE_MODEL =
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "item/mortar_pestle");

    /** 坑内底面高度：模型上坑底约 3/16，料就摊在这个面上，别抬到半空去。 */
    private static final double CHARGE_Y = 3.55D / 16.0D;
    /**
     * 每多一件就往上一小层。三件料挤在一个坑里，平铺必然叠在一起；同一平面上两层贴图会互相
     * 抢深度，屏幕上就是一片闪。分开一层就不会闪，从上看也分得清放了几件。
     */
    private static final double CHARGE_LAYER = 0.35D / 16.0D;
    /** 三处落点（x, z），都在坑内（坑内壁 4..12）。 */
    private static final double[][] SLOTS = {{0.40D, 0.42D}, {0.62D, 0.38D}, {0.50D, 0.62D}};
    private static final float ITEM_SCALE = 0.42F;

    /** 一次捣的动画长度（游戏刻）。 */
    private static final int POUND_TICKS = 6;
    /** 杵抬到最高时离原位多少格。 */
    private static final float POUND_LIFT = 3.2F / 16.0F;

    private final ItemRenderer itemRenderer;

    public StoneMortarRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(StoneMortarBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        renderWater(blockEntity, poseStack, bufferSource, packedLight, packedOverlay);
        renderPestle(blockEntity, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        renderCharge(blockEntity, poseStack, bufferSource, packedLight, packedOverlay);
    }

    /** 臼底那层水：倒过水才有，和面用的。 */
    private void renderWater(StoneMortarBlockEntity blockEntity, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!blockEntity.wet()) {
            return;
        }
        VertexConsumer consumer = bufferSource.getBuffer(
                RenderType.entityTranslucent(new ResourceLocation("textures/atlas/blocks.png")));
        var pose = poseStack.last().pose();
        // 水面比坑底高一点，四面留出臼壁
        float y = 4.6F / 16.0F;
        float lo = 4.3F / 16.0F;
        float hi = 11.7F / 16.0F;
        float r = 0.247F;
        float g = 0.463F;
        float b = 0.894F;
        float a = 0.72F;
        consumer.vertex(pose, lo, y, lo).color(r, g, b, a).uv(0.0F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(0.0F, 1.0F, 0.0F).endVertex();
        consumer.vertex(pose, lo, y, hi).color(r, g, b, a).uv(0.0F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(0.0F, 1.0F, 0.0F).endVertex();
        consumer.vertex(pose, hi, y, hi).color(r, g, b, a).uv(1.0F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(0.0F, 1.0F, 0.0F).endVertex();
        consumer.vertex(pose, hi, y, lo).color(r, g, b, a).uv(1.0F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(0.0F, 1.0F, 0.0F).endVertex();
    }

    /** 杵：平时就插在臼里，刚舂过的那几刻先抬起来再砸回去。 */
    private void renderPestle(StoneMortarBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                              MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        long poundTime = blockEntity.poundTime();
        float lift = 0.0F;
        if (poundTime >= 0L && blockEntity.getLevel() != null) {
            float since = (blockEntity.getLevel().getGameTime() - poundTime) + partialTick;
            if (since >= 0.0F && since < POUND_TICKS) {
                // 半个正弦：0 起、6 刻回 0，中间抬到最高
                lift = (float) Math.sin(Math.PI * since / POUND_TICKS) * POUND_LIFT;
            }
        }

        BakedModel model = Minecraft.getInstance().getModelManager().getModel(PESTLE_MODEL);
        BlockState state = blockEntity.getBlockState();
        RandomSource random = RandomSource.create();

        poseStack.pushPose();
        poseStack.translate(0.0D, lift, 0.0D);
        for (RenderType renderType : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            VertexConsumer consumer = bufferSource.getBuffer(renderType);

            for (BakedQuad quad : model.getQuads(state, null, random, ModelData.EMPTY, renderType)) {
                float[] s = shade(quad.getDirection());
                consumer.putBulkData(poseStack.last(), quad, s[0], s[1], s[2], packedLight, packedOverlay);
            }
            for (Direction dir : Direction.values()) {
                float[] s = shade(dir);
                for (BakedQuad quad : model.getQuads(state, dir, random, ModelData.EMPTY, renderType)) {
                    consumer.putBulkData(poseStack.last(), quad, s[0], s[1], s[2], packedLight, packedOverlay);
                }
            }
        }
        poseStack.popPose();
    }

    /** 臼里摊着的料：最多三件，挤在凹坑里。 */
    private void renderCharge(StoneMortarBlockEntity blockEntity, PoseStack poseStack,
                              MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        List<ItemStack> charge = blockEntity.charge();
        if (charge.isEmpty()) {
            return;
        }

        long seed = blockEntity.getBlockPos().asLong();

        for (int i = 0; i < charge.size() && i < SLOTS.length; i++) {
            ItemStack stack = charge.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(SLOTS[i][0], CHARGE_Y + i * CHARGE_LAYER, SLOTS[i][1]);
            // 每件转个角度，看着像随手扔进去的，不像摆盘
            poseStack.mulPose(Axis.YP.rotationDegrees((float) Math.floorMod(seed * 41L + i * 53L, 360L)));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, blockEntity.getLevel(),
                    (int) (seed + i));
            poseStack.popPose();
        }
    }

    /** 手绘模型得自己上明暗，不然六个面一样亮，看着是块塑料。 */
    private static float[] shade(Direction dir) {
        return switch (dir) {
            case DOWN -> new float[]{0.5F, 0.5F, 0.5F};
            case UP -> new float[]{1.0F, 1.0F, 1.0F};
            case NORTH, SOUTH -> new float[]{0.8F, 0.8F, 0.8F};
            case EAST, WEST -> new float[]{0.6F, 0.6F, 0.6F};
        };
    }
}