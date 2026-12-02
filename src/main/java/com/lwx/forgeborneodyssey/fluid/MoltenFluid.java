package com.lwx.forgeborneodyssey.fluid;

import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * 熔融金属流体的源/流两个形态。四个金属共用这两个壳子，差别全在 FluidType 与 Properties 里。
 */
public final class MoltenFluid {

    private MoltenFluid() {
    }

    public static class Source extends ForgeFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }
    }

    public static class Flowing extends ForgeFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }
    }
}
