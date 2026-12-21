package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 织机（踞织机）：一排经线绷在木架上，一纬一纬把草纤维织成一匹草布。
 *
 * <p>没有 GUI。手上拿着草纤维右键就是上经，空手右键织一纬，潜行空手把还没织完的纤维取回：
 * <ul>
 *   <li>经架上最多挂 {@link #MAX_FIBER} 份草纤维</li>
 *   <li>一纬吃 {@link #FIBER_PER_WEAVE} 份纤维</li>
 *   <li>织满 {@link #WEAVES_NEEDED} 纬落下一匹织草布（{@code straw_cloth}）</li>
 * </ul>
 * 织机是草布的**唯一**来路：草甲三件都要从布上裁，徒手面板做不出来。
 * 干草捆反过来退回徒手捆扎，只当窑炉燃料——捆是绳缚的活，不该由织机出。
 */
public class LoomBlockEntity extends BlockEntity {

    /** 一纬要几份草纤维。 */
    public static final int FIBER_PER_WEAVE = 2;
    /** 织成一捆要几纬。 */
    public static final int WEAVES_NEEDED = 3;
    /** 经架上最多挂几份纤维：正好织满一整捆。 */
    public static final int MAX_FIBER = FIBER_PER_WEAVE * WEAVES_NEEDED;

    private int fiberCount;
    private int wefts;

    public LoomBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LOOM_BLOCK_ENTITY.get(), pos, state);
    }

    /** 手上这件是不是能上经的纤维。 */
    public static boolean isFiber(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.GRASS_FIBER.get());
    }

    public int fiberCount() {
        return fiberCount;
    }

    public int wefts() {
        return wefts;
    }

    /** 挂一份草纤维上经。满了返回 false（由方块负责提示）。 */
    public boolean addFiber() {
        if (fiberCount >= MAX_FIBER) {
            return false;
        }
        fiberCount++;
        setChanged();
        sync();
        return true;
    }

    /** 把经架上的纤维整把取下（纬数一并作废，织了一半的没法接着织）。 */
    public ItemStack takeFiber() {
        if (fiberCount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack back = new ItemStack(ModItems.GRASS_FIBER.get(), fiberCount);
        fiberCount = 0;
        wefts = 0;
        setChanged();
        sync();
        return back;
    }

    /**
     * 织一纬（真扣纤维、真记纬数），织满时把布交还给调用方而不是直接掉出来。
     * 玩家和村民共用这一份规则：玩家掉到地上，村民抱进怀里。
     *
     * @return 织成一匹时的草布；还没织满、或纤维不够时返回空栈
     */
    public ItemStack weaveOnce() {
        if (level == null || level.isClientSide || fiberCount < FIBER_PER_WEAVE) {
            return ItemStack.EMPTY;
        }
        fiberCount -= FIBER_PER_WEAVE;
        wefts++;
        level.playSound(null, worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS,
            0.5F, 0.85F + level.random.nextFloat() * 0.2F);

        ItemStack out = ItemStack.EMPTY;
        if (wefts >= WEAVES_NEEDED) {
            fiberCount = 0;
            wefts = 0;
            out = new ItemStack(ModItems.STRAW_CLOTH.get());
        }
        setChanged();
        sync();
        return out;
    }

    /**
     * 织一纬。
     *
     * @return 是否真的织了（纤维不够时返回 false）
     */
    public boolean weave(Player player) {
        if (level == null || level.isClientSide) {
            return false;
        }
        if (fiberCount < FIBER_PER_WEAVE) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.loom.need_fiber",
                    new ItemStack(ModItems.GRASS_FIBER.get()).getHoverName()),
                true
            );
            return false;
        }

        ItemStack out = weaveOnce();
        if (!out.isEmpty()) {
            // 名字得在交出去之前取好：dropItemStack 会把这个栈就地抽干（count→0），
            // 事后再 getHoverName() 就只剩「空气」
            Component outName = out.getHoverName();
            Containers.dropItemStack(level,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, out);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.loom.done", outName),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.loom.progress", wefts, WEAVES_NEEDED),
                true
            );
        }
        return true;
    }

    public void dropContents() {
        if (level == null || fiberCount <= 0) {
            return;
        }
        Containers.dropItemStack(level,
            worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5,
            new ItemStack(ModItems.GRASS_FIBER.get(), fiberCount));
        fiberCount = 0;
        wefts = 0;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Fiber", fiberCount);
        tag.putInt("Wefts", wefts);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fiberCount = tag.getInt("Fiber");
        wefts = tag.getInt("Wefts");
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
