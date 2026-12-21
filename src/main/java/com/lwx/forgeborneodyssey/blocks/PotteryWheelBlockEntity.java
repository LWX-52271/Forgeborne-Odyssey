package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 陶轮：一块立轴上的圆盘，靠脚蹬着转，泥团在上面被提拉成器。
 *
 * <p>没有 GUI。泥一份一份按上去（最多 {@link #MAX_CLAY} 份），空手一下一下提拉，
 * 拉满 {@link #PULLS_NEEDED} 下就成型。器型不靠界面选，而靠泥有多少——手里这一团泥拉不出比它更大的罐子，
 * 这是陶轮最真实的约束：
 * <ul>
 *   <li>1 份 → 弹丸八颗（小件）</li>
 *   <li>2 份 → 纺轮</li>
 *   <li>4 份 → 水罐</li>
 *   <li>5 份 → 储物罐</li>
 * </ul>
 * 坩埚、吹管、浇包、锭模、砖这些耐火与方形器物不上轮，仍归捏制（{@code MoldCarvingMenu}）——
 * 轮上做不出方器，耐火土也不该被甩成薄胎。
 */
public class PotteryWheelBlockEntity extends BlockEntity {

    /** 轮上最多按几份泥：够拉最大的储物罐。 */
    public static final int MAX_CLAY = 5;
    /** 拉成一件要提拉几下。 */
    public static final int PULLS_NEEDED = 3;

    private int clayUnits;
    private int pulls;

    public PotteryWheelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.POTTERY_WHEEL_BLOCK_ENTITY.get(), pos, state);
    }

    /** 手上这件是不是能上轮的泥。 */
    public static boolean isClay(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.MOLD_CLAY.get());
    }

    public int clayUnits() {
        return clayUnits;
    }

    public int pulls() {
        return pulls;
    }

    /**
     * 这份泥量能拉成什么。
     *
     * @return 空栈表示这个泥量拉不成规整器型（三份就是个尴尬量）
     */
    public static ItemStack productFor(int units) {
        switch (units) {
            case 1:
                return new ItemStack(ModItems.GREENWARE_SLING_BULLET.get(), 8);
            case 2:
                return new ItemStack(ModItems.GREENWARE_SPINNING_WHORL.get(), 1);
            case 4:
                return new ItemStack(ModItems.GREENWARE_WATER_JUG.get(), 1);
            case 5:
                return new ItemStack(ModItems.GREENWARE_STORAGE_POT.get(), 1);
            default:
                return ItemStack.EMPTY;
        }
    }

    /** 往轮心按一份泥。满了返回 false（由方块负责提示）。 */
    public boolean addClay() {
        if (clayUnits >= MAX_CLAY) {
            return false;
        }
        clayUnits++;
        setChanged();
        sync();
        return true;
    }

    /** 把轮上的泥整团刮下来。 */
    public ItemStack takeClay() {
        if (clayUnits <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack back = new ItemStack(ModItems.MOLD_CLAY.get(), clayUnits);
        clayUnits = 0;
        pulls = 0;
        setChanged();
        sync();
        return back;
    }

    /**
     * 提拉一下（真扣泥、真计下数），拉满时把成型的坯交还给调用方而不是直接掉出来。
     * 玩家和村民共用这一份规则：玩家掉到地上，村民抱进怀里。
     *
     * @return 成型时的陶坯；还没拉满、泥量不成器型时返回空栈
     */
    public ItemStack pullOnce() {
        if (level == null || level.isClientSide || clayUnits <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack product = productFor(clayUnits);
        if (product.isEmpty()) {
            pulls = 0;
            setChanged();
            sync();
            return ItemStack.EMPTY;
        }
        this.pulls++;
        level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS,
            0.4F, 1.15F + level.random.nextFloat() * 0.15F);
        if (level instanceof ServerLevel serverLevel) {
            Vec3 top = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 0.28, worldPosition.getZ() + 0.5);
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,
                    new ItemStack(ModItems.MOLD_CLAY.get())),
                top.x, top.y, top.z, 2, 0.12, 0.02, 0.12, 0.0);
        }

        ItemStack out = ItemStack.EMPTY;
        if (this.pulls >= PULLS_NEEDED) {
            this.clayUnits = 0;
            this.pulls = 0;
            out = product;
        }
        setChanged();
        sync();
        return out;
    }

    /**
     * 蹬一下轮、提拉一下。
     *
     * @return 是否真的动了轮（轮上没泥时返回 false）
     */
    public boolean pull(Player player) {
        if (level == null || level.isClientSide) {
            return false;
        }
        if (clayUnits <= 0) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.need_clay",
                    new ItemStack(ModItems.MOLD_CLAY.get()).getHoverName()),
                true
            );
            return false;
        }

        ItemStack product = productFor(clayUnits);
        if (product.isEmpty()) {
            // 三份这种尴尬量：泥留着，让玩家自己再加或刮掉
            pullOnce();
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.bad_amount", clayUnits),
                true
            );
            return true;
        }

        ItemStack out = pullOnce();
        if (!out.isEmpty()) {
            // 名字得在交出去之前取好：dropItemStack 会把这个栈就地抽干（count→0），
            // 事后再 getHoverName() 就只剩「空气」
            Component productName = out.getHoverName();
            Containers.dropItemStack(level,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, out);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.done", productName),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.progress", this.pulls, PULLS_NEEDED),
                true
            );
        }
        return true;
    }

    public void dropContents() {
        if (level == null || clayUnits <= 0) {
            return;
        }
        Containers.dropItemStack(level,
            worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5,
            new ItemStack(ModItems.MOLD_CLAY.get(), clayUnits));
        clayUnits = 0;
        pulls = 0;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Clay", clayUnits);
        tag.putInt("Pulls", pulls);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        clayUnits = tag.getInt("Clay");
        pulls = tag.getInt("Pulls");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
