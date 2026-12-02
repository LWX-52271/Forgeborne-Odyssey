package com.lwx.forgeborneodyssey.fluid;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * 熔融金属的 FluidType。
 * <p>
 * 1.20.1 Forge 没有 {@code RegisterClientExtensionsEvent}，流体贴图只能挂在 FluidType 自己身上：
 * Forge 在 {@code FluidType#initClient} 里、只在客户端且非 datagen 时回调 {@link #initializeClient}，
 * 服务端不会走到这段，所以公共包里引用客户端接口是安全的。
 */
public class MoltenFluidType extends FluidType {

    private final ResourceLocation stillTexture;
    private final ResourceLocation flowingTexture;

    public MoltenFluidType(String name, Properties properties) {
        super(properties);
        this.stillTexture = new ResourceLocation(ForgeborneOdyssey.MOD_ID, "block/" + name + "_still");
        this.flowingTexture = new ResourceLocation(ForgeborneOdyssey.MOD_ID, "block/" + name + "_flow");
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        // 必须用匿名类：FluidType 自己实现该接口会触发 Forge 的 IllegalStateException
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return stillTexture;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return flowingTexture;
            }
        });
    }
}
