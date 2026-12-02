package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import com.lwx.forgeborneodyssey.util.PlayerThirstManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CeramicWaterJugItem extends Item {

    public static final int CAPACITY = 1000;
    public static final int FILL_AMOUNT = 1000;

    /** 淘洗一次要敲多少下。 */
    public static final int WASH_HITS = 12;
    /** 每敲一下淘掉多少水。 */
    public static final int WASH_WATER_PER_HIT = 30;
    /** 投料要求罐里至少有这么多水（水太少淘不动）。 */
    public static final int WASH_MIN_WATER = 250;

    /** 罐里有没有黄土：0 = 没料，1 = 已投料还没敲，> 1 = 已敲（值-1）下。 */
    private static final String TAG_WASH = "LoessWash";
    /** 这一罐能淘出几份高粉砂（按投进去的土块大小）。 */
    private static final String TAG_YIELD = "LoessYield";

    public CeramicWaterJugItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 淘洗：副手拿黄土块是投料，副手拿木棍是敲。
        InteractionResultHolder<ItemStack> washing = tryWash(level, player, hand, stack);
        if (washing != null) return washing;

        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            BlockState blockState = level.getBlockState(pos);
            if (blockState.getBlock() == Blocks.WATER) {
                FluidStack current = getFluid(stack);
                if (current.getAmount() < CAPACITY) {
                    if (!level.isClientSide) {
                        int needed = Math.min(FILL_AMOUNT, CAPACITY - current.getAmount());
                        if (current.isEmpty()) {
                            setFluid(stack, new FluidStack(Fluids.WATER, needed));
                        } else {
                            current.grow(needed);
                            setFluid(stack, current);
                        }
                        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
                    }
                    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
                }
                return InteractionResultHolder.pass(stack);
            }
        }

        if (PlayerThirstManager.isSystemEnabled()) {
            // 罐里泡着土，这水就不是喝的
            if (getWash(stack) > 0) {
                player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.wash_dirty"), true);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
            FluidStack current = getFluid(stack);
            if (!current.isEmpty() && current.getAmount() >= 250) {
                float thirst = PlayerThirstManager.getThirst(player);
                if (thirst < PlayerThirstManager.MAX_THIRST) {
                    player.startUsingItem(hand);
                    return InteractionResultHolder.consume(stack);
                }
            }
        }

        return InteractionResultHolder.pass(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) return stack;

        FluidStack current = getFluid(stack);
        if (!current.isEmpty() && current.getAmount() >= 250) {
            float thirst = PlayerThirstManager.getThirst(player);
            if (thirst < PlayerThirstManager.MAX_THIRST) {
                if (!level.isClientSide) {
                    int drainedAmount = 250;
                    current.shrink(drainedAmount);
                    if (current.isEmpty()) {
                        setFluid(stack, FluidStack.EMPTY);
                    } else {
                        setFluid(stack, current);
                    }
                    float toRestore = Math.min(
                            PlayerThirstManager.THIRST_PER_WATER_JUG * (drainedAmount / (float) CAPACITY),
                            PlayerThirstManager.MAX_THIRST - thirst);
                    PlayerThirstManager.addThirst(player, toRestore);
                    level.playSound(null, player.blockPosition(),
                            SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5f, 1.0f);
                }
            }
        }
        return stack;
    }

    @Override
    public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            @Override
            public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
                if (cap == ForgeCapabilities.FLUID_HANDLER_ITEM) {
                    return LazyOptional.of(() -> new JugFluidHandler(stack)).cast();
                }
                return LazyOptional.empty();
            }
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (player == null) {
            return InteractionResult.PASS;
        }

        // 对着方块右键时走的是 useOn，不会自动落到 use()，所以淘洗在这里再接一道。
        InteractionResultHolder<ItemStack> washing = tryWash(level, player, context.getHand(), stack);
        if (washing != null) {
            return washing.getResult();
        }

        BlockEntity be = level.getBlockEntity(clickedPos);
        if (be != null) {
            if (be.getCapability(ForgeCapabilities.FLUID_HANDLER, context.getClickedFace()).resolve().isPresent()) {
                return InteractionResult.PASS;
            }
        }

        BlockPos waterPos = null;
        BlockState clickedState = level.getBlockState(clickedPos);
        if (clickedState.getBlock() == Blocks.WATER) {
            waterPos = clickedPos;
        } else {
            BlockPos frontPos = clickedPos.relative(context.getClickedFace());
            BlockState frontState = level.getBlockState(frontPos);
            if (frontState.getBlock() == Blocks.WATER) {
                waterPos = frontPos;
            }
        }

        if (waterPos != null) {
            FluidStack current = getFluid(stack);
            if (current.getAmount() < CAPACITY) {
                if (!level.isClientSide) {
                    int needed = Math.min(FILL_AMOUNT, CAPACITY - current.getAmount());
                    if (current.isEmpty()) {
                        setFluid(stack, new FluidStack(Fluids.WATER, needed));
                    } else {
                        current.grow(needed);
                        setFluid(stack, current);
                    }
                    level.playSound(null, waterPos, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        return InteractionResult.PASS;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        FluidStack fluid = getFluid(stack);
        if (!fluid.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.drink"));
        }
        int wash = getWash(stack);
        if (wash > 0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.jug.washing",
                    Math.max(0, wash - 1), WASH_HITS));
        }
    }

    /**
     * 淘洗黄土：主手拿罐、副手拿黄土块 → 投料；副手拿木棍 → 敲一下。
     *
     * <p>现实里的淘洗：把黄土泡进水里反复搅，粗砂沉底、细粉砂随水走，澄出来的那层就是
     * 细料——颗粒越细，翻出来的范花纹越清楚。
     *
     * @return null 表示这次交互不是淘洗，交回给喝水/装水的原逻辑
     */
    @Nullable
    private InteractionResultHolder<ItemStack> tryWash(Level level, Player player, InteractionHand hand, ItemStack jug) {
        ItemStack off = player.getOffhandItem();
        if (off.isEmpty()) return null;

        int wash = getWash(jug);
        int yield = loessYield(off);

        if (yield > 0) {
            if (wash > 0) {
                player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.loess_already"), true);
                return InteractionResultHolder.sidedSuccess(jug, level.isClientSide());
            }
            if (getFluid(jug).getAmount() < WASH_MIN_WATER) {
                player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.wash_no_water"), true);
                return InteractionResultHolder.sidedSuccess(jug, level.isClientSide());
            }
            if (!level.isClientSide) {
                off.shrink(1);
                jug.getOrCreateTag().putInt(TAG_WASH, 1);
                jug.getOrCreateTag().putInt(TAG_YIELD, yield);
                player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.loess_added"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.6F, 1.2F);
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(jug, level.isClientSide());
        }

        if (off.is(Items.STICK) && wash > 0) {
            FluidStack water = getFluid(jug);
            if (water.getAmount() < WASH_WATER_PER_HIT) {
                player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.wash_no_water"), true);
                return InteractionResultHolder.sidedSuccess(jug, level.isClientSide());
            }
            if (!level.isClientSide) {
                water.shrink(WASH_WATER_PER_HIT);
                setFluid(jug, water);
                int struck = wash;              // 已经敲了几下
                if (struck >= WASH_HITS) {
                    int count = Math.max(1, jug.getOrCreateTag().getInt(TAG_YIELD));
                    setWash(jug, 0);
                    ItemStack out = new ItemStack(ModItems.SILT_FINES.get(), count);
                    // 新澄出的这栈得马上带上与拾取时一致的重量标签，
                    // 否则和背包里旧的一栈 NBT 不同，看着是两份各 1 个、还不肯堆叠。
                    QualityHelper.ensurePhysicalWeight(out);
                    if (!player.getInventory().add(out)) player.drop(out, false);
                    player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.wash_done", count), true);
                    level.playSound(null, player.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.9F, 0.9F);
                } else {
                    setWash(jug, struck + 1);
                    player.displayClientMessage(Component.translatable("message.forgeborneodyssey.jug.wash_hit", struck, WASH_HITS), true);
                    level.playSound(null, player.blockPosition(), SoundEvents.SAND_HIT, SoundSource.PLAYERS, 0.45F, 1.0F + 0.05F * struck);
                }
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(jug, level.isClientSide());
        }

        return null;
    }

    /** 投进去的土块越大，淘出来的细粒越多。 */
    private static int loessYield(ItemStack stack) {
        if (stack.is(ModItems.LOESS_CHUNK_SMALL.get())) return 1;
        if (stack.is(ModItems.LOESS_CHUNK.get())) return 2;
        if (stack.is(ModItems.LOESS_CHUNK_LARGE.get())) return 3;
        return 0;
    }

    private static int getWash(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_WASH);
    }

    private static void setWash(ItemStack stack, int value) {
        if (value <= 0) {
            stack.removeTagKey(TAG_WASH);
            stack.removeTagKey(TAG_YIELD);
        } else {
            stack.getOrCreateTag().putInt(TAG_WASH, value);
        }
    }

    private static FluidStack getFluid(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("Fluid")) {
            return FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
        }
        return FluidStack.EMPTY;
    }

    /** 罐里是否装着水或淘洗中的土料——装了东西的水罐不许塞进陶罐里。 */
    public static boolean hasContents(ItemStack stack) {
        return getWash(stack) > 0 || !getFluid(stack).isEmpty();
    }

    private static void setFluid(ItemStack stack, FluidStack fluid) {
        if (fluid.isEmpty()) {
            stack.removeTagKey("Fluid");
        } else {
            CompoundTag tag = stack.getOrCreateTag();
            tag.put("Fluid", fluid.writeToNBT(new CompoundTag()));
        }
    }

    private static class JugFluidHandler implements IFluidHandlerItem {

        private final ItemStack container;

        JugFluidHandler(ItemStack container) {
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
            return CeramicWaterJugItem.getFluid(container);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return stack.getFluid() == Fluids.WATER;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != Fluids.WATER) return 0;

            FluidStack existing = getFluid(container);
            if (existing.isEmpty()) {
                int amount = Math.min(resource.getAmount(), CAPACITY);
                if (action.execute()) {
                    setFluid(container, new FluidStack(Fluids.WATER, amount));
                }
                return amount;
            }

            int amount = Math.min(resource.getAmount(), CAPACITY - existing.getAmount());
            if (action.execute()) {
                existing.grow(amount);
                setFluid(container, existing);
            }
            return amount;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return FluidStack.EMPTY;

            FluidStack existing = getFluid(container);
            if (existing.isEmpty() || !existing.isFluidEqual(resource)) return FluidStack.EMPTY;

            int amount = Math.min(resource.getAmount(), existing.getAmount());
            FluidStack result = new FluidStack(Fluids.WATER, amount);

            if (action.execute()) {
                existing.shrink(amount);
                if (existing.isEmpty()) {
                    setFluid(container, FluidStack.EMPTY);
                } else {
                    setFluid(container, existing);
                }
            }
            return result;
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            FluidStack existing = getFluid(container);
            if (existing.isEmpty()) return FluidStack.EMPTY;

            int amount = Math.min(maxDrain, existing.getAmount());
            FluidStack result = new FluidStack(Fluids.WATER, amount);

            if (action.execute()) {
                existing.shrink(amount);
                if (existing.isEmpty()) {
                    setFluid(container, FluidStack.EMPTY);
                } else {
                    setFluid(container, existing);
                }
            }
            return result;
        }
    }
}