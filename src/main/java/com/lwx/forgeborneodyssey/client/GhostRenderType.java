package com.lwx.forgeborneodyssey.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/**
 * 营造图预览用的半透明填充渲染类型。
 * <p>
 * 不能直接用 {@code RenderType.debugFilledBox()}：它在这个 Forge 版本上的顶点格式不止 position+color，
 * 自己写顶点会抛 {@code IllegalStateException: Not filled all elements of the vertex}（实测崩过）。
 * 也不能从外部直接引用 {@code RenderStateShard} 的状态常量——那些是 protected，
 * 所以这里继承 {@code RenderStateShard}，用继承来的常量自己拼一个只有 position+color 的 QUADS 类型。
 */
final class GhostRenderType extends RenderStateShard {

    static final RenderType FILL = RenderType.create(
            "forgeborneodyssey_ghost_fill",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            1536, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    private GhostRenderType() {
        super("forgeborneodyssey_ghost", () -> {
        }, () -> {
        });
    }
}
