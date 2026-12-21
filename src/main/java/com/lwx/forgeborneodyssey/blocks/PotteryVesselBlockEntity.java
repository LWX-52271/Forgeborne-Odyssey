package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FoodCookingRecipes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 陶制盛器/炊器（陶鬲、陶豆、陶盆）的方块实体：肚子里装一份东西。
 * <ul>
 *   <li>陶鬲（单独摆放时）：只收可煮熟的生食，正下方火塘点着且有余火时按火塘同一套烹饪表慢慢煮熟，火一停进度就停住（不倒退）。
 *       正常获取途径下陶鬲只能架进火塘，煮制逻辑在 {@link FirePitBlockEntity#tickLi}。</li>
 *   <li>陶豆：盛任何可食用物品（生熟都收）。</li>
 *   <li>陶盆：什么都能放。</li>
 *   <li>容量：只收同种物品，上限就是该物品的最大堆叠数（普通物品 64、不可堆叠物 1）；模型里展示的件数是另一回事（豆最多画 4、盆最多画 6）。</li>
 * </ul>
 */
public class PotteryVesselBlockEntity extends BlockEntity {

    private ItemStack held = ItemStack.EMPTY;
    private int cookTime = 0;
    private int cookTotal = 0;

    public PotteryVesselBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.POTTERY_VESSEL_BLOCK_ENTITY.get(), pos, state);
    }

    public ItemStack getHeld() {
        return held;
    }

    public boolean isEmpty() {
        return held.isEmpty();
    }

    public int getCookTime() {
        return cookTime;
    }

    public int getCookTotal() {
        return cookTotal;
    }

    /** 能不能把手里这份东西塞进来（只看容量与是否同种，食材限制在方块那层判）。 */
    public boolean hasRoomFor(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (held.isEmpty()) return true;
        return ItemStack.isSameItemSameTags(held, stack) && held.getCount() < held.getMaxStackSize();
    }

    /** 从手里放进 1 件。返回是否放成功。 */
    public boolean insertOne(ItemStack from) {
        if (!hasRoomFor(from)) return false;
        if (held.isEmpty()) {
            held = from.copy();
            held.setCount(1);
            cookTime = 0;
            cookTotal = 0;
        } else {
            held.grow(1);
        }
        setChanged();
        sync();
        return true;
    }

    /** 空手取 1 件。 */
    public ItemStack takeOne() {
        if (held.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = held.copy();
        out.setCount(1);
        held.shrink(1);
        if (held.isEmpty()) {
            held = ItemStack.EMPTY;
            cookTime = 0;
            cookTotal = 0;
        }
        setChanged();
        sync();
        return out;
    }

    /** 蹲下空手一次取走剩下的全部。 */
    public ItemStack takeAll() {
        ItemStack out = held;
        held = ItemStack.EMPTY;
        cookTime = 0;
        cookTotal = 0;
        setChanged();
        sync();
        return out;
    }

    public void dropContents(Level level) {
        if (!held.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                    worldPosition.getZ() + 0.5, held);
            held = ItemStack.EMPTY;
            cookTime = 0;
            cookTotal = 0;
            setChanged();
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** 下方是不是一口点着、灶膛里还有火的火塘。 */
    private static boolean isHeatedFromBelow(Level level, BlockPos pos) {
        BlockPos belowPos = pos.below();
        BlockState below = level.getBlockState(belowPos);
        if (!(below.getBlock() instanceof FirePitBlock) || !below.getValue(FirePitBlock.LIT)) return false;
        BlockEntity belowBe = level.getBlockEntity(belowPos);
        return belowBe instanceof FirePitBlockEntity firePit && firePit.getFuelTime() > 0;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PotteryVesselBlockEntity vessel) {
        if (level.isClientSide) return;
        if (vessel.held.isEmpty()) return;
        if (!(state.getBlock() instanceof PotteryVesselBlock block) || block.getKind() != PotteryVesselBlock.VesselKind.LI) return;
        if (!FoodCookingRecipes.canBeCooked(vessel.held)) return;
        if (!isHeatedFromBelow(level, pos)) return;
        if (vessel.cookTotal <= 0) {
            vessel.cookTotal = FoodCookingRecipes.getCookingTime(vessel.held);
            level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        vessel.cookTime++;
        if (vessel.cookTime >= vessel.cookTotal) {
            ItemStack cooked = FoodCookingRecipes.getCookedResult(vessel.held);
            if (!cooked.isEmpty()) {
                cooked.setCount(vessel.held.getCount()); // 整份同种生食一起熟，件数不能丢
                vessel.held = cooked;
                vessel.cookTime = 0;
                vessel.cookTotal = 0;
                vessel.setChanged();
                vessel.sync();
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.4F);
            } else {
                vessel.cookTime = 0;
                vessel.cookTotal = 0;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!held.isEmpty()) {
            tag.put("Held", held.save(new CompoundTag()));
        }
        tag.putInt("CookTime", cookTime);
        tag.putInt("CookTotal", cookTotal);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        held = tag.contains("Held") ? ItemStack.of(tag.getCompound("Held")) : ItemStack.EMPTY;
        cookTime = tag.getInt("CookTime");
        cookTotal = tag.getInt("CookTotal");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (!held.isEmpty()) {
            tag.put("Held", held.save(new CompoundTag()));
        }
        tag.putInt("CookTime", cookTime);
        tag.putInt("CookTotal", cookTotal);
        return tag;
    }
}
