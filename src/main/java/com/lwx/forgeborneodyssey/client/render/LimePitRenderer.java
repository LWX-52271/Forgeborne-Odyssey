package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.LimePitBlock;
import com.lwx.forgeborneodyssey.blocks.LimePitBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 浸灰池的清水水面：水倒到几成就涨到几成，池底到池沿一路看得见。
 *
 * <p>池子模型里原本有一块写死的清水片（只有注满才出现），现在把它去掉，改由这里按
 * 水量画水面；撒了生石灰之后走阶段 2 的石灰水模型，那层液面仍是模型画的，两者高度一致，
 * 换过去看不出接缝。
 */
@OnlyIn(Dist.CLIENT)
public class LimePitRenderer implements BlockEntityRenderer<LimePitBlockEntity> {

    /** 池底泥面到满水线：模型里泥面画在 y 1/16，满水线 3/16。 */
    private static final float FLOOR_Y = 1.0F;
    private static final float FULL_Y = 3.0F;
    /** 池内净空，和模型的清水片同尺寸，免得贴着石沿闪。 */
    private static final float INNER_MIN = 2.05F;
    private static final float INNER_MAX = 13.95F;
    private static final ResourceLocation WATER = new ResourceLocation("forgeborneodyssey", "block/lime_pit_water");

    public LimePitRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(LimePitBlockEntity pit, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Level level = pit.getLevel();
        if (level == null) {
            return;
        }
        int water = pit.water();
        int stage = pit.getBlockState().getValue(LimePitBlock.STAGE);
        // 撒了石灰、泡上皮之后液面归模型管
        if (water <= 0 || stage > LimePitBlock.STAGE_WATER) {
            pit.renderWater = -1.0F;
            return;
        }
        float target = Math.min(1.0F, water / (float) LimePitBlock.WATER_NEEDED);
        pit.renderWater = RisingWater.approach(pit.renderWater, target);
        float rise = Math.max(0.0F, Math.min(1.0F, pit.renderWater));
        float y = (FLOOR_Y + (FULL_Y - FLOOR_Y) * rise) / 16.0F;
        RisingWater.surface(poseStack, bufferSource, WATER, y,
            INNER_MIN / 16.0F, INNER_MIN / 16.0F, INNER_MAX / 16.0F, INNER_MAX / 16.0F,
            0xFFFFFF, packedLight);
    }
}
