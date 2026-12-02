package com.lwx.forgeborneodyssey.client.render;

import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.client.model.SmeltingFurnaceModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * 熔炼炉渲染器。geo 是以方块中心为原点的 1 unit = 1/16 格模型，
 * 状态件（炭、矿、熔剂、铜粒、坩埚、陶管、皮囊、火）全靠骨头名 + blockstate 开关，
 * 炉体本身是静态的 body 骨头。
 */
public class SmeltingFurnaceRenderer extends GeoBlockRenderer<SmeltingFurnaceBlockEntity> {

    /** 每个炉子当下的“看得见的液面”（0-1），渲染时向真实金属量慢慢追。 */
    private static final java.util.Map<SmeltingFurnaceBlockEntity, float[]> RISE = new java.util.WeakHashMap<>();

    public SmeltingFurnaceRenderer(BlockEntityRendererProvider.Context context) {
        super(new SmeltingFurnaceModel());
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    /**
     * 关面剔除：炉膛是个真开口的坑，玩家从上往下看时要看到内壁的背面。
     * 用 entityCutoutNoCull 双面渲染，炉壁内侧、风口里侧、堆口内沿才不会“透”成洞。
     */
    @Override
    public net.minecraft.client.renderer.RenderType getRenderType(SmeltingFurnaceBlockEntity animatable,
                                                                  net.minecraft.resources.ResourceLocation texture,
                                                                  MultiBufferSource bufferSource, float partialTick) {
        return net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture);
    }

    /** 骨头名末尾的数字（charcoal_3 → 3），拿不到就返回 0。 */
    private static int suffix(String name) {
        int idx = name.lastIndexOf('_');
        if (idx < 0) return 0;
        try {
            return Integer.parseInt(name.substring(idx + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 铜水的颜色跟着配比走一格：锡多了往白里跑，铅多了发青，砷铜是发冷的银白。
     * 流体本身只注册了四种，颜色不能一锅一个色，所以乘在顶点色上。
     */
    private static float[] moltenTint(int[] mix) {
        int total = mix[0] + mix[1] + mix[2] + mix[3];
        if (total <= 0) return new float[]{1.0F, 1.0F, 1.0F};
        float sn = mix[1] * 100.0F / total;
        float pb = mix[2] * 100.0F / total;
        float as = mix[3] * 100.0F / total;
        if (as >= 1.0F) return new float[]{1.04F, 1.06F, 1.10F};
        if (pb >= 3.0F) return new float[]{0.96F, 1.00F, 1.06F};
        if (sn >= 15.0F) return new float[]{1.00F, 1.10F, 1.14F};
        if (sn > 0.0F && sn < 6.0F) return new float[]{0.96F, 0.88F, 0.82F};
        return new float[]{1.0F, 1.0F, 1.0F};
    }

    @Override
    public void renderRecursively(PoseStack poseStack, SmeltingFurnaceBlockEntity furnace, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        BlockState state = furnace.getBlockState();
        String name = bone.getName();
        boolean lit = state.getValue(SmeltingFurnaceBlock.LIT);
        int heat = state.getValue(SmeltingFurnaceBlock.HEAT);
        boolean crucible = state.getValue(SmeltingFurnaceBlock.CRUCIBLE);
        int ore = furnace.visualOreLevel();
        int flux = furnace.visualFluxLevel();
        int prills = furnace.visualPrillLevel();
        int matte = furnace.visualMatteLevel();
        int charcoal = furnace.visualCharcoalLevel();
        // 埚里有铜水时，埚底那些小块（矿料、铜粒、冰铜）都该沉在水下，别再画出来
        boolean metalShown = crucible && !furnace.getMoltenFluid().isEmpty();

        if (name.startsWith("fire")) {
            if (!lit) return;
            // 只剩炭床了（火苗改由代码里的粒子出），这里只按热级给炭床调色温
            float[] tint = switch (heat) {
                case 0 -> new float[]{0.80F, 0.48F, 0.36F};
                case 1 -> new float[]{0.95F, 0.66F, 0.42F};
                case 2 -> new float[]{1.00F, 0.84F, 0.58F};
                default -> new float[]{1.00F, 0.98F, 0.86F};
            };
            // 火自己发光，不吃场景光
            super.renderRecursively(poseStack, furnace, bone, renderType, bufferSource, buffer,
                    isReRender, partialTick, 0xF000F0, packedOverlay,
                    red * tint[0], green * tint[1], blue * tint[2], alpha);
            return;
        }
        if (name.startsWith("bellows_") && !state.getValue(SmeltingFurnaceBlock.BELLOWS)) return;
        if (name.equals("crucible") && !crucible) return;
        if (name.startsWith("charcoal_") && suffix(name) > charcoal) return;
        // 埚里有冰铜时焙砂已经熔成那一坨了，别再叠一层矿料上去
        if (name.startsWith("ore_pot_") && (!crucible || matte > 0 || metalShown || suffix(name) > ore)) return;
        if (name.startsWith("ore_floor_") && (crucible || suffix(name) > ore)) return;
        if (name.startsWith("flux_") && (!crucible || suffix(name) > flux)) return;
        if (name.startsWith("prill_") && (!crucible || metalShown || suffix(name) > prills)) return;
        if (name.startsWith("matte_") && (!crucible || metalShown || suffix(name) > matte)) return;
        // 埚里的铜水：液面跟着量往上爬。金属是一炉一炉出来的，硬跳会显得假，
        // 这里每帧追一点，看上去就是“慢慢化满、液面一点点顶上来”
        if (name.equals("molten")) {
            if (!crucible) return;
            float want = Math.min(1.0F, furnace.getMoltenFluid().getAmount() / 1000.0F);
            if (want <= 0.001F) return;
            float[] rise = RISE.computeIfAbsent(furnace, key -> new float[]{want});
            rise[0] += (want - rise[0]) * 0.08F;
            poseStack.pushPose();
            poseStack.translate(0.0, rise[0] * 1.7 / 16.0, 0.0);
            // 铜水自己会烧得发亮，不吃场景光；颜色再按配比乘一格
            float[] tint = moltenTint(furnace.getMoltenComposition());
            super.renderRecursively(poseStack, furnace, bone, renderType, bufferSource, buffer,
                    isReRender, partialTick, 0xF000F0, packedOverlay,
                    red * tint[0], green * tint[1], blue * tint[2], alpha);
            poseStack.popPose();
            return;
        }

        super.renderRecursively(poseStack, furnace, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
