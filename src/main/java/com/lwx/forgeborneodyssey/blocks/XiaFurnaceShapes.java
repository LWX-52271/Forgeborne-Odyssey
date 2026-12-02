package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 竖炉 2×2×3 多方块的碰撞箱 / 指示框。
 * <p>
 * 炉体是个立起来的坛子：底下宽、往上收，口沿又略微外撇。这里按模型每段高度上的真实外半径
 * 给一层粗盒，十二格各取自己那一段；整座多方块占 2×2 底、3 格高。
 */
public final class XiaFurnaceShapes {

    /** 模型单位 → 格。最宽处（炉身中段，半径 16.084u）缩放后正好占满 2 格。 */
    public static final double SCALE = 16.0D / 16.084D;

    /** 筒身三层，加上 2×2 底座，一共 12 格。 */
    public static final int LAYERS = 3;
    public static final int CELLS = LAYERS * 4;

    /** {起始高度, 结束高度, 该段最大外半径}，单位是模型单位，由 geo 里的楔块算出来（2026-11-18 加炉基/金门/风沟后重算）。 */
    private static final float[][] BANDS = {
            {0.0F, 12.0F, 15.29F},
            {12.0F, 24.0F, 15.39F},
            {24.0F, 40.0F, 16.08F},
            {40.0F, 52.0F, 15.98F},
    };

    /**
     * 碰撞箱只求「大致贴合」，不把模型完整包住：坛子是圆的，但每格只能给方盒，
     * 按真实半径给会把四个格角也堵上（玩家贴不近、看着像有层空气墙）。
     * 按这个系数往里收一点，盒子落在炉壁以内；准星框仍用 outline() 里的半径。
     */
    private static final double FIT = 0.85D;

    /**
     * 准星框每段用的水平半宽：取该段模型真实的 |x| 最大值，不再用 BANDS 里那个外接圆半径。
     * 坛子是圆的，外接圆半径（17.14u 等）比轴向外沿（15.40u 等）大出一成，
     * 用它画出来的方框四边都悬在炉壁外面，看着就像模型没摆在框中间。
     */
    private static final float[] OUTLINE_RADII = {13.72F, 15.31F, 15.96F, 15.90F};

    private static final VoxelShape[] SHAPES = new VoxelShape[CELLS];

    static {
        // 碰撞箱：整座炉子就是一块 2×3×2 的实心长方体，十二格每格一个整格。
        // 不再按每段真实半径削边——坛子是圆的，每格削成小方盒反而拼出一圈参差的锯齿，
        // 贴墙、摆放、走路都觉得怪。准星框另外用 outline() 的两个长方体。
        for (int index = 0; index < CELLS; index++) {
            SHAPES[index] = Shapes.block();
        }
    }

    /** 主方块（炉体中心在它的 +X+Z 角上）。 */
    public static final VoxelShape MAIN = SHAPES[0];

    private XiaFurnaceShapes() {
    }

    /** 索引 0 是主方块，1..11 是跟着它走的其余十一格；索引 = dy*4 + dz*2 + dx。 */
    public static BlockPos offset(int index) {
        return new BlockPos(index & 1, index >> 2, (index >> 1) & 1);
    }

    public static VoxelShape shape(int index) {
        return SHAPES[index];
    }

    /**
     * 整座炉子的指示框：**只两个长方体**——下面一个基座（夯土台，比炉身宽一圈），上面一个炉体。
     * 以前按四段高度画四个盒，看着像被锯成四截；现在只保留能读懂轮廓的两块。
     */
    public static List<AABB> outline(BlockPos mainPos) {
        double centerX = mainPos.getX() + 1.0D;
        double centerZ = mainPos.getZ() + 1.0D;
        double u = SCALE / 16.0D;
        double baseRadius = 21.2D * u;          // 炉基最外圈
        double baseTop = mainPos.getY() + 3.4D * u;
        double bodyRadius = 15.96D * u;         // 炉体最外沿
        double bodyTop = mainPos.getY() + 52.0D * u;

        List<AABB> boxes = new ArrayList<>(2);
        boxes.add(new AABB(centerX - baseRadius, mainPos.getY(), centerZ - baseRadius,
                centerX + baseRadius, baseTop, centerZ + baseRadius));
        boxes.add(new AABB(centerX - bodyRadius, baseTop, centerZ - bodyRadius,
                centerX + bodyRadius, bodyTop, centerZ + bodyRadius));
        return boxes;
    }

    /** dy / dx / dz 是本格相对主方块的格子偏移；炉体中心在整座多方块那条 (16,16) 竖棱上。 */
    private static VoxelShape cell(int dy, int dx, int dz) {
        VoxelShape shape = Shapes.empty();
        float layerBottom = dy * 16.0F;
        float layerTop = layerBottom + 16.0F;
        for (float[] band : BANDS) {
            float from = Math.max((float) (band[0] * SCALE), layerBottom);
            float to = Math.min((float) (band[1] * SCALE), layerTop);
            if (to <= from) {
                continue;
            }
            float radius = (float) (Math.min(16.0D, band[2] * SCALE) * FIT);
            double minX = dx == 0 ? 16.0D - radius : 0.0D;
            double maxX = dx == 0 ? 16.0D : radius;
            double minZ = dz == 0 ? 16.0D - radius : 0.0D;
            double maxZ = dz == 0 ? 16.0D : radius;
            shape = Shapes.or(shape, Block.box(minX, from - layerBottom, minZ, maxX, to - layerBottom, maxZ));
        }
        return shape.optimize();
    }
}
