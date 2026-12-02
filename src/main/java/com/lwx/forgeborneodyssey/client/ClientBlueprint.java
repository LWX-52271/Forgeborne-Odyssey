package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.StructurePanelScreen;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.network.ModMessages;
import com.lwx.forgeborneodyssey.network.PlaceStructurePacket;
import com.lwx.forgeborneodyssey.world.structure.StructureDef;
import com.lwx.forgeborneodyssey.world.structure.StructurePlacement;
import com.lwx.forgeborneodyssey.world.structure.Structures;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * 「营造图」的客户端状态机：面板选中结构 → 准星跟着一个绿/红的幽灵预览 → 右键真的建起来。
 * <p>
 * 预览和服务端用的是同一个 {@link StructurePlacement#canBuild}，所以看到的颜色就是结果。
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientBlueprint {

    private static StructureDef selected;
    private static int steps;
    private static boolean warned;
    private static boolean rendered;

    /**
     * 半透明填充用的渲染类型，见 {@link GhostRenderType}。
     */
    private static final RenderType FILL = GhostRenderType.FILL;

    private ClientBlueprint() {
    }

    public static void openPanel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            // 一张纸铺开的声音——营造图是纸的
            mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.0F);
        }
        mc.setScreen(new StructurePanelScreen());
    }

    public static void start(StructureDef def) {
        selected = def;
        steps = 0;
        rendered = false;
        ForgeborneOdyssey.LOGGER.info("blueprint start: {} ({} cells)", def.id, def.cells.size());
    }

    public static boolean active() {
        return selected != null;
    }

    public static void cancel() {
        selected = null;
        steps = 0;
    }

    public static int steps() {
        return steps;
    }

    public static StructureDef selected() {
        return selected;
    }

    /** 准星指的那一格的相邻格 = 主方块要放的位置。 */
    public static BlockPos target() {
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
            return bhr.getBlockPos().relative(bhr.getDirection());
        }
        return null;
    }

    // ---------------------------------------------------------------- 输入

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        // 旋转暂时不做：多方块的格子旋转还没在游戏里验证过，先固定朝北，免得建出来是歪的。
        if (!active() || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
        }
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active() || !event.isUseItem()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            return;
        }
        BlockPos origin = target();
        event.setSwingHand(true);
        event.setCanceled(true);
        if (origin != null && selected != null) {
            ModMessages.CHANNEL.sendToServer(new PlaceStructurePacket(selected.id, origin, steps));
            cancel();
        }
    }

    // ---------------------------------------------------------------- 渲染

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        StructureDef def = selected;
        if (def == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        BlockPos origin = target();
        if (origin == null || mc.level == null) {
            return;
        }

        boolean ok = StructurePlacement.canBuild(mc.level, def, origin, steps)
                && (mc.player == null || StructurePlacement.missing(mc.player, def).isEmpty());
        float r = ok ? 0.25F : 0.95F;
        float g = ok ? 0.95F : 0.25F;
        float b = 0.25F;

        PoseStack pose = event.getPoseStack();
        var cam = event.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        List<BlockPos> cells = def.positions(origin, steps);
        if (!rendered) {
            rendered = true;
            ForgeborneOdyssey.LOGGER.info("blueprint render: {} cells at {} (ok={})", cells.size(), origin, ok);
        }

        // 线框先画：就算填充那边出问题，至少还能看到轮廓
        try {
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            for (BlockPos p : cells) {
                LevelRenderer.renderLineBox(pose, lines, cellBox(p), r, g, b, 0.9F);
            }
        } catch (RuntimeException e) {
            warn("wireframe", e);
        }
        try {
            VertexConsumer fill = buffers.getBuffer(FILL);
            for (BlockPos p : cells) {
                filledBox(pose, fill, cellBox(p), r, g, b, 0.25F);
            }
        } catch (RuntimeException e) {
            warn("fill", e);
        }

        buffers.endBatch();
        pose.popPose();
    }

    private static AABB cellBox(BlockPos p) {
        return new AABB(p.getX() + 0.02D, p.getY() + 0.02D, p.getZ() + 0.02D,
                p.getX() + 0.98D, p.getY() + 0.98D, p.getZ() + 0.98D);
    }

    private static void warn(String what, RuntimeException e) {
        if (!warned) {
            warned = true;
            ForgeborneOdyssey.LOGGER.error("structure preview {} failed", what, e);
        }
    }

    /** 六面各一个四边形（debugFilledBox 只要 position+color）。 */
    private static void filledBox(PoseStack pose, VertexConsumer vc, AABB box,
                                  float r, float g, float b, float a) {
        var m = pose.last().pose();
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        // 下 / 上
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
        quad(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a);
        // 北 / 南
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
        quad(vc, m, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, r, g, b, a);
        // 西 / 东
        quad(vc, m, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, r, g, b, a);
        quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
    }

    private static void quad(VertexConsumer vc, org.joml.Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float r, float g, float b, float a) {
        vc.vertex(m, ax, ay, az).color(r, g, b, a).endVertex();
        vc.vertex(m, bx, by, bz).color(r, g, b, a).endVertex();
        vc.vertex(m, cx, cy, cz).color(r, g, b, a).endVertex();
        vc.vertex(m, dx, dy, dz).color(r, g, b, a).endVertex();
    }
}
