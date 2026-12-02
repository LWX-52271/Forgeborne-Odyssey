package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.IngotMoldBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.StringJoiner;

public class GrayCrucibleItem extends Item {

    public static final int CAPACITY = 1000;

    /**
     * 离开炉子以后每几刻掉一度。埚里料越多热容越大、凉得越慢：
     * 满埚三秒一度（一千一百多度往下，到凝固有一分多钟），半埚两秒，小半埚才一秒。
     */
    private static int coolPeriod(FluidStack molten) {
        int mb = molten.getAmount();
        return mb >= 800 ? 60 : mb >= 400 ? 40 : 20;
    }

    /** 过冷多少度才凝住。 */
    public static final int FREEZE_MARGIN = MoltenMetal.FREEZE_MARGIN;

    public GrayCrucibleItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            @Override
            public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
                if (cap == ForgeCapabilities.FLUID_HANDLER_ITEM) {
                    return LazyOptional.of(() -> new CrucibleFluidHandler(stack)).cast();
                }
                return LazyOptional.empty();
            }
        };
    }

    // ---------------------------------------------------------------- 端在手上的金属会凉

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide) return;
        FluidStack molten = MoltenMetal.getMolten(stack);
        if (molten.isEmpty() || MoltenMetal.isSolid(stack)) return;
        if (level.getGameTime() % coolPeriod(molten) != 0) return;

        int temp = MoltenMetal.getTemp(stack) - 1;
        MoltenMetal.setTemp(stack, temp);
        // 铜水不是一跌到熔点就硬：得过冷二十度才真的凝住，这二十度是端起埚、走到模子前面的余量
        if (temp < MoltenMetal.meltingPoint(stack) - FREEZE_MARGIN) {
            MoltenMetal.setSolid(stack, true);
            if (entity instanceof Player player) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.crucible.frozen"), true);
            }
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.5F, 0.8F);
        }
    }

    // ---------------------------------------------------------------- 在埚里配锡

    /** 埚里已经投了几 mB 锡：青铜的配比要靠它算，全熔成一锅以后就分不出来了。 */
    public static final String TAG_TIN_MB = MoltenMetal.TAG_TIN_MB;

    /**
     * 往铜水里投一块锡锭。
     * <p>
     * 锡 232 ℃ 就化，落进一千多度的铜水立刻散开，不用另外加热。
     * 锡加多少，出来的就不是一回事了——三成以上发脆，一成出头才叫青铜。
     */
    private static InteractionResult mixTin(ItemStack crucible, Player player, ItemStack tin) {
        FluidStack molten = MoltenMetal.getMolten(crucible);
        if (molten.isEmpty()) return InteractionResult.PASS;
        if (!MoltenMetal.isPourable(crucible)) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.crucible.mix_too_cold"), true);
            return InteractionResult.CONSUME;
        }
        if (molten.getAmount() + MoltenMetal.INGOT_MB > CAPACITY) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.crucible.full"), true);
            return InteractionResult.CONSUME;
        }
        String metal = MoltenMetal.metalOf(molten);
        if (!MoltenMetal.COPPER.equals(metal) && !MoltenMetal.BRONZE.equals(metal)) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.crucible.mix_wrong_metal"), true);
            return InteractionResult.CONSUME;
        }

        int[] parts = MoltenMetal.getComposition(crucible);
        // 老埚（或回炉件化的水）没记过成分：除了锡都当铜，配比照样算得出来
        int copperMb = parts[0] + parts[1] + parts[2] + parts[3] > 0
                ? parts[0]
                : Math.max(0, molten.getAmount() - parts[1]);
        int newTin = parts[1] + MoltenMetal.INGOT_MB;
        int newAmount = molten.getAmount() + MoltenMetal.INGOT_MB;
        int total = copperMb + newTin + parts[2] + parts[3];
        float sn = total <= 0 ? 0.0F : newTin * 100.0F / total;

        // 三成锡以上就当成铜锡合金算：有没有成“青铜”不再看台阶，配比本身就是那句话
        String outMetal = sn >= 3.0F ? MoltenMetal.BRONZE : MoltenMetal.COPPER;
        String alloy = sn >= 3.0F ? MoltenMetal.ALLOY_BRONZE : "";
        FluidStack updated = MoltenMetal.molten(outMetal, alloy, newAmount);
        MoltenMetal.setMolten(crucible, updated);
        MoltenMetal.setComposition(crucible, copperMb, newTin, parts[2], parts[3]);
        // 青铜比铜好化，但一埚凉铜水投进锡也化不开，温度只往上顶不往下降
        MoltenMetal.setTemp(crucible, Math.max(MoltenMetal.getTemp(crucible),
                MoltenMetal.meltingPoint(crucible) + 50));

        player.displayClientMessage(Component.translatable("message.forgeborneodyssey.crucible.tin_added",
                String.format("%.1f", sn)), true);
        if (tin.is(ModItems.CRUDE_TIN_INGOT.get())) tin.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(ModItems.CRUDE_TIN_INGOT.get()) && MoltenMetal.hasMolten(stack)) {
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            InteractionResult result = mixTin(stack, player, offhand);
            return result.consumesAction() ? InteractionResultHolder.success(stack) : InteractionResultHolder.pass(stack);
        }
        // 埚里是三层：渣浮在最上、冰铜压在中、铜沉在底。端起来一倾，按密度从上往下依次下来
        if (MoltenMetal.getSlag(stack) > 0) {
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            pourSlag(level, player, stack);
            return InteractionResultHolder.success(stack);
        }
        if (MoltenMetal.getMatte(stack) > 0) {
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            pourMatte(level, player, stack);
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    /** 撇渣：渣最轻，一倾就淌出来，凉了凝成灰黑的块。 */
    private static void pourSlag(Level level, Player player, ItemStack stack) {
        int slag = MoltenMetal.getSlag(stack);
        if (slag <= 0) return;
        MoltenMetal.setSlag(stack, 0);
        ItemStack out = new ItemStack(ModItems.COPPER_SLAG.get(), slag);
        if (!player.getInventory().add(out)) player.drop(out, false);
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.crucible.slag_poured", slag), true);
        level.playSound(null, player.blockPosition(), SoundEvents.LAVA_EXTINGUISH,
                SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    /** 倒冰铜：灰紫的一坨，比铜轻、比渣重，凉了就是块冰铜——收着还能再吹。 */
    private static void pourMatte(Level level, Player player, ItemStack stack) {
        int mb = MoltenMetal.getMatte(stack);
        int units = mb / MoltenMetal.MATTE_MB;
        if (units <= 0) {
            MoltenMetal.setMatte(stack, 0);
            return;
        }
        MoltenMetal.setMatte(stack, mb - units * MoltenMetal.MATTE_MB);
        ItemStack out = new ItemStack(ModItems.COPPER_MATTE.get(), units);
        if (!player.getInventory().add(out)) player.drop(out, false);
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.crucible.matte_poured", units), true);
        level.playSound(null, player.blockPosition(), SoundEvents.LAVA_EXTINGUISH,
                SoundSource.PLAYERS, 0.6F, 1.1F);
    }

    // ---------------------------------------------------------------- 浇进锭模

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        FluidStack molten = MoltenMetal.getMolten(stack);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos) instanceof IngotMoldBlockEntity && molten.isEmpty()) {
            // 埚里没金属时点锭模，不能让交互落到方块上——否则提示的是「空模子」，
            // 把话说到了模子上，玩家以为是模子的问题
            Player p = context.getPlayer();
            if (p != null && !level.isClientSide) {
                p.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.crucible.empty_pour"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (molten.isEmpty()) return InteractionResult.PASS;

        if (!(level.getBlockEntity(pos) instanceof IngotMoldBlockEntity mold)) return InteractionResult.PASS;

        // 冰铜比铜轻，压在铜水上面：它不先倒出去，铜水是流不出来的
        if (MoltenMetal.getMatte(stack) > 0) {
            Player p = context.getPlayer();
            if (p != null && !level.isClientSide) {
                p.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.crucible.matte_first"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        Player player = context.getPlayer();
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (MoltenMetal.isSolid(stack) || !MoltenMetal.isPourable(stack)) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.crucible.too_cold"), true);
            }
            return InteractionResult.CONSUME;
        }

        FluidStack pour = molten.copy();
        pour.setAmount(Math.min(molten.getAmount(), IngotMoldBlockEntity.CAPACITY));
        // 配比跟着这一埚铜水走：倒进模子的是哪一锅，锭上就记哪一锅的账
        int[] mix = AlloyMix.fromMolten(stack);
        int slag = MoltenMetal.getSlag(stack);
        int accepted = mold.pour(pour, MoltenMetal.getTemp(stack), slag, MoltenMetal.getOxide(stack), mix,
                AlloyMix.getPurity(stack));
        if (accepted <= 0) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.ingot_mold.full"), true);
            }
            return InteractionResult.CONSUME;
        }
        if (accepted < pour.getAmount() && player != null) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.ingot_mold.cold_short"), true);
        }

        MoltenMetal.drainMolten(stack, accepted);
        int leftMb = molten.getAmount() - accepted;
        if (player != null) {
            player.displayClientMessage(Component.translatable(
                    "message.forgeborneodyssey.crucible.poured",
                    accepted, leftMb / MoltenMetal.INGOT_MB), true);
        }
        if (slag > 0) MoltenMetal.setSlag(stack, slag - 1);
        // 浇完那一下温度会掉：倒进模子里的金属要带走一部分热
        MoltenMetal.setTemp(stack, Math.max(0, MoltenMetal.getTemp(stack) - 20));

        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.4F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5,
                    6, 0.2, 0.05, 0.2, 0.0);
        }
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        FluidStack molten = MoltenMetal.getMolten(stack);
        if (molten.isEmpty()) return;

        String metalKey = MoltenMetal.nameKey(stack);
        tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.molten",
                Component.translatable(metalKey), molten.getAmount()));
        int[] parts = MoltenMetal.getComposition(stack);
        int partTotal = parts[0] + parts[1] + parts[2] + parts[3];
        if (partTotal > 0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.ratio",
                    compositionText(parts, partTotal)));
            Component purity = AlloyMix.purityText(stack);
            if (purity != null) tooltip.add(purity);
        }
        if (MoltenMetal.isSolid(stack)) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.solid"));
        } else {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.temp",
                    MoltenMetal.getTemp(stack), MoltenMetal.meltingPoint(stack)));
        }
        if (MoltenMetal.getMatte(stack) > 0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.matte",
                    MoltenMetal.getMatte(stack) / MoltenMetal.MATTE_MB));
        }
        if (MoltenMetal.getSlag(stack) > 0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.crucible.slag",
                    MoltenMetal.getSlag(stack)));
        }
    }

    /** 成分文本：铜 88.0% · 锡 12.0%（不到 0.1% 的不报）。 */
    private static String compositionText(int[] parts, int total) {
        StringJoiner joiner = new StringJoiner(" · ");
        String[] names = {"copper", "tin", "lead", "arsenic"};
        for (int i = 0; i < parts.length && i < names.length; i++) {
            if (parts[i] <= 0) continue;
            float pct = parts[i] * 100.0F / total;
            if (pct < 0.1F) continue;
            joiner.add(Component.translatable("tooltip.forgeborneodyssey.element." + names[i]).getString()
                    + " " + String.format(java.util.Locale.ROOT, "%.1f", pct) + "%");
        }
        return joiner.toString();
    }

    // ---------------------------------------------------------------- 通用流体槽（水等，另存 "Fluid" 键）

    private static class CrucibleFluidHandler implements IFluidHandlerItem {

        private final ItemStack container;

        CrucibleFluidHandler(ItemStack container) {
            this.container = container;
        }

        @Override
        public @NotNull ItemStack getContainer() {
            return container;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            CompoundTag tag = container.getTag();
            if (tag != null && tag.contains("Fluid")) {
                return FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
            }
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return 0;

            CompoundTag tag = container.getOrCreateTag();
            FluidStack existing = FluidStack.EMPTY;
            if (tag.contains("Fluid")) {
                existing = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
            }

            if (existing.isEmpty()) {
                int amount = Math.min(resource.getAmount(), CAPACITY);
                if (action.execute()) {
                    FluidStack newFluid = resource.copy();
                    newFluid.setAmount(amount);
                    tag.put("Fluid", newFluid.writeToNBT(new CompoundTag()));
                }
                return amount;
            }

            if (!existing.isFluidEqual(resource)) return 0;

            int amount = Math.min(resource.getAmount(), CAPACITY - existing.getAmount());
            if (action.execute()) {
                existing.grow(amount);
                tag.put("Fluid", existing.writeToNBT(new CompoundTag()));
            }
            return amount;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return FluidStack.EMPTY;

            CompoundTag tag = container.getTag();
            if (tag == null || !tag.contains("Fluid")) return FluidStack.EMPTY;

            FluidStack existing = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
            if (!existing.isFluidEqual(resource)) return FluidStack.EMPTY;

            int amount = Math.min(resource.getAmount(), existing.getAmount());
            FluidStack result = existing.copy();
            result.setAmount(amount);

            if (action.execute()) {
                existing.shrink(amount);
                if (existing.isEmpty()) {
                    tag.remove("Fluid");
                } else {
                    tag.put("Fluid", existing.writeToNBT(new CompoundTag()));
                }
            }
            return result;
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            CompoundTag tag = container.getTag();
            if (tag == null || !tag.contains("Fluid")) return FluidStack.EMPTY;

            FluidStack existing = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
            if (existing.isEmpty()) return FluidStack.EMPTY;

            int amount = Math.min(maxDrain, existing.getAmount());
            FluidStack result = existing.copy();
            result.setAmount(amount);

            if (action.execute()) {
                existing.shrink(amount);
                if (existing.isEmpty()) {
                    tag.remove("Fluid");
                } else {
                    tag.put("Fluid", existing.writeToNBT(new CompoundTag()));
                }
            }
            return result;
        }
    }
}
