package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.fluid.MoltenFluid;
import com.lwx.forgeborneodyssey.fluid.MoltenFluidType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 熔融金属流体：铜、锡、铅、青铜。
 * <p>
 * 四种都是真流体（Forge Fluid），能流进坩埚的流体槽、能浇进锭模；
 * 成色变体（脆青铜、加铅青铜、砷铜）不另开流体，放在 FluidStack 的 {@code Alloy} 标签里。
 * <p>
 * 注意：流体 / 方块 / Properties 互相引用成环，Java 不允许在初始化器里用「文本位置在后面」的
 * 静态字段的简单名（javac 报“非法前向引用”），所以下面的 lambdas 里一律写成 {@code ModFluids.XXX}。
 * 这些 lambda 要等到注册事件才执行，那时所有字段都已就位。
 */
public final class ModFluids {

    private ModFluids() {
    }

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ForgeborneOdyssey.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, ForgeborneOdyssey.MOD_ID);
    public static final DeferredRegister<Block> FLUID_BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ForgeborneOdyssey.MOD_ID);

    // ---------------------------------------------------------------- 类型
    public static final RegistryObject<FluidType> MOLTEN_COPPER_TYPE = registerType("molten_copper");
    public static final RegistryObject<FluidType> MOLTEN_TIN_TYPE = registerType("molten_tin");
    public static final RegistryObject<FluidType> MOLTEN_LEAD_TYPE = registerType("molten_lead");
    public static final RegistryObject<FluidType> MOLTEN_BRONZE_TYPE = registerType("molten_bronze");

    // ---------------------------------------------------------------- 方块（流出来时能看到）
    public static final RegistryObject<LiquidBlock> MOLTEN_COPPER_BLOCK =
            FLUID_BLOCKS.register("molten_copper", () -> new LiquidBlock(
                    () -> (ForgeFlowingFluid) ModFluids.MOLTEN_COPPER.get(), moltenBlockProperties()));
    public static final RegistryObject<LiquidBlock> MOLTEN_TIN_BLOCK =
            FLUID_BLOCKS.register("molten_tin", () -> new LiquidBlock(
                    () -> (ForgeFlowingFluid) ModFluids.MOLTEN_TIN.get(), moltenBlockProperties()));
    public static final RegistryObject<LiquidBlock> MOLTEN_LEAD_BLOCK =
            FLUID_BLOCKS.register("molten_lead", () -> new LiquidBlock(
                    () -> (ForgeFlowingFluid) ModFluids.MOLTEN_LEAD.get(), moltenBlockProperties()));
    public static final RegistryObject<LiquidBlock> MOLTEN_BRONZE_BLOCK =
            FLUID_BLOCKS.register("molten_bronze", () -> new LiquidBlock(
                    () -> (ForgeFlowingFluid) ModFluids.MOLTEN_BRONZE.get(), moltenBlockProperties()));

    // ---------------------------------------------------------------- 源与流
    public static final RegistryObject<Fluid> MOLTEN_COPPER = FLUIDS.register("molten_copper",
            () -> new MoltenFluid.Source(ModFluids.COPPER_PROPERTIES));
    public static final RegistryObject<Fluid> FLOWING_MOLTEN_COPPER = FLUIDS.register("flowing_molten_copper",
            () -> new MoltenFluid.Flowing(ModFluids.COPPER_PROPERTIES));
    public static final RegistryObject<Fluid> MOLTEN_TIN = FLUIDS.register("molten_tin",
            () -> new MoltenFluid.Source(ModFluids.TIN_PROPERTIES));
    public static final RegistryObject<Fluid> FLOWING_MOLTEN_TIN = FLUIDS.register("flowing_molten_tin",
            () -> new MoltenFluid.Flowing(ModFluids.TIN_PROPERTIES));
    public static final RegistryObject<Fluid> MOLTEN_LEAD = FLUIDS.register("molten_lead",
            () -> new MoltenFluid.Source(ModFluids.LEAD_PROPERTIES));
    public static final RegistryObject<Fluid> FLOWING_MOLTEN_LEAD = FLUIDS.register("flowing_molten_lead",
            () -> new MoltenFluid.Flowing(ModFluids.LEAD_PROPERTIES));
    public static final RegistryObject<Fluid> MOLTEN_BRONZE = FLUIDS.register("molten_bronze",
            () -> new MoltenFluid.Source(ModFluids.BRONZE_PROPERTIES));
    public static final RegistryObject<Fluid> FLOWING_MOLTEN_BRONZE = FLUIDS.register("flowing_molten_bronze",
            () -> new MoltenFluid.Flowing(ModFluids.BRONZE_PROPERTIES));

    private static ForgeFlowingFluid.Properties COPPER_PROPERTIES;
    private static ForgeFlowingFluid.Properties TIN_PROPERTIES;
    private static ForgeFlowingFluid.Properties LEAD_PROPERTIES;
    private static ForgeFlowingFluid.Properties BRONZE_PROPERTIES;

    // 静态块放在最后：Properties 要引用上面那些 RegistryObject，写在前头会拿到 null
    static {
        COPPER_PROPERTIES = moltenProperties(MOLTEN_COPPER_TYPE, MOLTEN_COPPER, FLOWING_MOLTEN_COPPER, MOLTEN_COPPER_BLOCK);
        TIN_PROPERTIES = moltenProperties(MOLTEN_TIN_TYPE, MOLTEN_TIN, FLOWING_MOLTEN_TIN, MOLTEN_TIN_BLOCK);
        LEAD_PROPERTIES = moltenProperties(MOLTEN_LEAD_TYPE, MOLTEN_LEAD, FLOWING_MOLTEN_LEAD, MOLTEN_LEAD_BLOCK);
        BRONZE_PROPERTIES = moltenProperties(MOLTEN_BRONZE_TYPE, MOLTEN_BRONZE, FLOWING_MOLTEN_BRONZE, MOLTEN_BRONZE_BLOCK);
    }

    private static ForgeFlowingFluid.Properties moltenProperties(RegistryObject<FluidType> type,
                                                                RegistryObject<Fluid> still,
                                                                RegistryObject<Fluid> flowing,
                                                                RegistryObject<LiquidBlock> block) {
        return new ForgeFlowingFluid.Properties(type, still, flowing)
                .block(block)
                // 熔融金属流得极慢、流不远：一滩下去就摊开一小圈，不至于把熔炼作坊变成岩浆池
                .slopeFindDistance(2)
                .levelDecreasePerBlock(3)
                .tickRate(30);
    }

    private static RegistryObject<FluidType> registerType(String name) {
        // 贴图本身已经上色，客户端不再叠 tint（getTintColor 用默认纯白）
        return FLUID_TYPES.register(name, () -> new MoltenFluidType(name, FluidType.Properties.create()
                .viscosity(8000)
                .density(2600)
                .temperature(1400)
                .lightLevel(9)
                // 熔融金属也不是"能喝的水"：不加 canConvertToSource，也不给桶
                ));
    }

    private static Block.Properties moltenBlockProperties() {
        return Block.Properties.copy(Blocks.LAVA).noLootTable();
    }

    /** 客户端渲染要用：方块层 translucent，流体贴图走 FluidType 的 client 扩展。 */
    public static boolean isMoltenBlock(Block block) {
        return block == MOLTEN_COPPER_BLOCK.get() || block == MOLTEN_TIN_BLOCK.get()
                || block == MOLTEN_LEAD_BLOCK.get() || block == MOLTEN_BRONZE_BLOCK.get();
    }

    /** 给状态机用：判断一个 FluidState 是不是本模组的熔融金属。 */
    public static boolean isMolten(FluidState state) {
        return isMoltenFluid(state.getType());
    }

    public static boolean isMoltenFluid(Fluid fluid) {
        return fluid == MOLTEN_COPPER.get() || fluid == MOLTEN_TIN.get()
                || fluid == MOLTEN_LEAD.get() || fluid == MOLTEN_BRONZE.get();
    }
}
