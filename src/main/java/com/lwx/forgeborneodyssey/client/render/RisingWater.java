package com.lwx.forgeborneodyssey.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * 会涨的水面：一格方块里水量从 0 到满，水面就跟着从池底升到满水线。
 *
 * <p>槽子/池子的静水面原本是写死的模型面（只有「满了」才有水），这里改成按水量画一张
 * 水平面，并让它在客户端慢慢靠近目标高度——倒一袋 250 能看见升上去，倒一桶 1000
 * 也是涨上去而不是「啪」地一下满。贴图走方块图集，水波动画照旧。
 */
@OnlyIn(Dist.CLIENT)
public final class RisingWater {

    /** 每帧向目标靠近的比例：约 0.15 秒走完，够看清涨水又不拖沓。 */
    private static final float SMOOTH = 0.22F;

    private RisingWater() {
    }

    /**
     * 液面比例的缓动：current 为 -1 表示这一帧还没画过（方块刚加载/刚放），直接落到目标值，
     * 免得读档进游戏时水面从池底慢慢涨一遍。
     */
    public static float approach(float current, float target) {
        float aim = Math.max(0.0F, Math.min(1.0F, target));
        if (current < 0.0F || Float.isNaN(current)) {
            return aim;
        }
        float next = current + (aim - current) * SMOOTH;
        return Math.abs(next - aim) < 0.002F ? aim : next;
    }

    /**
     * 在 y 高度铺一张朝上的水面。
     *
     * @param x0/z0 水面西北角（方块内的 0..1 坐标）
     * @param x1/z1 水面东南角
     * @param rgb   潮色，0xRRGGBB；清水取群系水色，自绘贴图给 0xFFFFFF
     */
    public static void surface(PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation texture,
                               float y, float x0, float z0, float x1, float z1, int rgb, int packedLight) {
        TextureAtlasSprite sprite = Minecraft.getInstance()
            .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
            .apply(texture);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        Matrix4f pose = poseStack.last().pose();
        // 抬高零点几毫格：贴着池底那层时不会和底面的三角面抢深度
        float ly = y + 0.0008F;
        // UV 直接用 sprite 在图集里的实际矩形插值：不依赖 getU/getV 的取值约定，
        // 动画贴图（每帧上传到同一块图集区域）也照样取到当前帧
        float su = sprite.getU1() - sprite.getU0();
        float sv = sprite.getV1() - sprite.getV0();
        float u0 = sprite.getU0() + su * x0;
        float u1 = sprite.getU0() + su * x1;
        float v0 = sprite.getV0() + sv * z0;
        float v1 = sprite.getV0() + sv * z1;
        float r = (rgb >> 16 & 0xFF) / 255.0F;
        float g = (rgb >> 8 & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        // entityTranslucent 不剔背面，铺一遍就够
        quad(consumer, pose, ly, x0, z0, x1, z1, u0, v0, u1, v1, r, g, b, packedLight, false);
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, float y,
                             float x0, float z0, float x1, float z1,
                             float u0, float v0, float u1, float v1,
                             float r, float g, float b, int packedLight, boolean flip) {
        if (flip) {
            vertex(consumer, pose, x1, y, z0, u1, v0, r, g, b, packedLight);
            vertex(consumer, pose, x1, y, z1, u1, v1, r, g, b, packedLight);
            vertex(consumer, pose, x0, y, z1, u0, v1, r, g, b, packedLight);
            vertex(consumer, pose, x0, y, z0, u0, v0, r, g, b, packedLight);
        } else {
            vertex(consumer, pose, x0, y, z0, u0, v0, r, g, b, packedLight);
            vertex(consumer, pose, x0, y, z1, u0, v1, r, g, b, packedLight);
            vertex(consumer, pose, x1, y, z1, u1, v1, r, g, b, packedLight);
            vertex(consumer, pose, x1, y, z0, u1, v0, r, g, b, packedLight);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, float x, float y, float z,
                               float u, float v, float r, float g, float b, int packedLight) {
        consumer.vertex(pose, x, y, z)
            .color(r, g, b, 1.0F)
            .uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(packedLight)
            .normal(0.0F, 1.0F, 0.0F)
            .endVertex();
    }
}
