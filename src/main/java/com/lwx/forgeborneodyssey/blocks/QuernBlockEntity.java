package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class QuernBlockEntity extends BlockEntity {

    private static final int GRIND_TIME = 200;
    private static final float ROTATION_PER_CRANK = 30.0F;
    private static final int PROGRESS_PER_CRANK = 10;
    private static final float ROTATION_PER_TICK = 6.0F;

    private ItemStack inputItem = ItemStack.EMPTY;
    private int progress = 0;
    private float rotationAngle = 0.0f;
    private float rotationRemaining = 0.0f;
    private boolean hasUpperPart = false;
    private long lastSoundTick = -1;

    public QuernBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.QUERN_BLOCK_ENTITY.get(), pos, state);
    }

    public void crank() {
        if (level == null || level.isClientSide) {
            if (!hasUpperPart) return;
            rotationRemaining += ROTATION_PER_CRANK;
            return;
        }
        ItemStack result = crankOnce();
        if (!result.isEmpty()) {
            Containers.dropItemStack(level,
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.7,
                    worldPosition.getZ() + 0.5, result);
        }
    }

    /**
     * 转一下磨（真加进度、真扣料），磨好的粉交还给调用方而不是直接掉出来。
     * 玩家和村民共用这一份规则：玩家掉到地上，村民抱进怀里。
     *
     * @return 磨好的一份成品；还在磨 / 没上扇 / 没料时返回空栈
     */
    public ItemStack crankOnce() {
        if (!hasUpperPart) return ItemStack.EMPTY;
        rotationRemaining += ROTATION_PER_CRANK;
        ItemStack result = ItemStack.EMPTY;
        if (!inputItem.isEmpty()) {
            progress += PROGRESS_PER_CRANK;
            if (progress >= GRIND_TIME) {
                result = getGrindResult(inputItem);
                if (result == null || result.isEmpty()) {
                    result = ItemStack.EMPTY;
                } else {
                    QualityHelper.inheritWithLossPerItem(result, inputItem, 0.05f, result.getCount());
                }
                inputItem = ItemStack.EMPTY;
                progress = 0;
            }
        }
        setChanged();
        syncToNearbyPlayers();
        return result;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, QuernBlockEntity entity) {
        if (entity.rotationRemaining > 0.0F) {
            float step = Math.min(ROTATION_PER_TICK, entity.rotationRemaining);
            entity.rotationAngle += step;
            entity.rotationRemaining -= step;
            if (entity.rotationAngle >= 360.0F) {
                entity.rotationAngle -= 360.0F;
            }
        }
    }

    public boolean insertItem(ItemStack stack) {
        if (!inputItem.isEmpty()) return false;
        if (!isGrindable(stack)) return false;
        inputItem = stack.copy();
        inputItem.setCount(1);
        stack.shrink(1);
        progress = 0;
        setChanged();
        syncToNearbyPlayers();
        return true;
    }

    public boolean hasItem() {
        return !inputItem.isEmpty();
    }

    public boolean hasUpperPart() {
        return hasUpperPart;
    }

    public void setHasUpperPart(boolean value) {
        if (this.hasUpperPart != value) {
            this.hasUpperPart = value;
            setChanged();
            if (level != null && !level.isClientSide) {
                BlockState state = level.getBlockState(worldPosition);
                level.sendBlockUpdated(worldPosition, state, state, 3);
                level.updateNeighborsAt(worldPosition, state.getBlock());
                level.getChunkSource().getLightEngine().checkBlock(worldPosition);
            }
            syncToNearbyPlayers();
        }
    }

    public boolean isGrinding() {
        return hasUpperPart && !inputItem.isEmpty() && progress > 0;
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return GRIND_TIME;
    }

    public float getRotationAngle() {
        return rotationAngle;
    }

    public float getRotationRemaining() {
        return rotationRemaining;
    }

    public boolean canPlaySound() {
        if (level == null) return true;
        long current = level.getGameTime();
        return lastSoundTick < 0 || current - lastSoundTick >= 8L;
    }

    public void markSoundPlayed() {
        if (level != null) {
            lastSoundTick = level.getGameTime();
        }
    }

    public static boolean isGrindable(ItemStack stack) {
        return getGrindResult(stack) != null;
    }

    public static ItemStack getGrindResult(ItemStack stack) {
        // 舂过的净谷才上磨：谷子先去石臼里舂掉壳，磨盘才磨得出面粉（臼杵早于旋转磨盘）
        if (stack.is(ModItems.HULLED_GRAIN.get())) return new ItemStack(ModItems.FLOUR.get(), 2);
        if (stack.is(Items.BONE)) return new ItemStack(Items.BONE_MEAL, 4);
        if (stack.is(Items.BONE_BLOCK)) return new ItemStack(Items.BONE_MEAL, 9);
        // 石器不上磨盘：燧石、石斧头都得在注水的磨石上开刃（P8），石磨盘只管碾粉
        // 粗砂碾成细砂：范料要的是能过筛的细颗粒，粗沙堆直接掺进去会开口子
        if (stack.is(ModItems.SAND_CHUNK_SMALL.get())) return new ItemStack(ModItems.FINE_SAND.get(), 1);
        if (stack.is(ModItems.SAND_CHUNK.get())) return new ItemStack(ModItems.FINE_SAND.get(), 2);
        if (stack.is(ModItems.SAND_CHUNK_LARGE.get())) return new ItemStack(ModItems.FINE_SAND.get(), 8);
        // 磨光石灰岩：镜面块是磨出来的，不是拼花拼出来的（P5）
        if (stack.is(ModGeoBlocks.getBlock(RockClass.LIMESTONE).asItem())) return new ItemStack(ModItems.POLISHED_LIMESTONE_BLOCK_ITEM.get(), 1);
        return null;
    }

    public void dropContents() {
        if (level == null) return;
        if (!inputItem.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), inputItem);
        }
        if (hasUpperPart) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    new ItemStack(ModItems.QUERN_UPPER.get()));
        }
    }

    private void syncToNearbyPlayers() {
        if (level == null || level.isClientSide) return;
        ServerLevel serverLevel = (ServerLevel) level;
        Packet<ClientGamePacketListener> packet = getUpdatePacket();
        for (Player player : serverLevel.players()) {
            if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) < 256.0) {
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    serverPlayer.connection.send(packet);
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!inputItem.isEmpty()) {
            tag.put("Input", inputItem.save(new CompoundTag()));
        }
        tag.putInt("Progress", progress);
        tag.putBoolean("HasUpperPart", hasUpperPart);
        tag.putFloat("RotationAngle", rotationAngle);
        tag.putFloat("RotationRemaining", rotationRemaining);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Input")) {
            inputItem = ItemStack.of(tag.getCompound("Input"));
        } else {
            inputItem = ItemStack.EMPTY;
        }
        progress = tag.getInt("Progress");
        hasUpperPart = tag.getBoolean("HasUpperPart");
        rotationAngle = tag.getFloat("RotationAngle");
        rotationRemaining = tag.getFloat("RotationRemaining");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (!inputItem.isEmpty()) {
            tag.put("Input", inputItem.save(new CompoundTag()));
        }
        tag.putInt("Progress", progress);
        tag.putBoolean("HasUpperPart", hasUpperPart);
        tag.putFloat("RotationAngle", rotationAngle);
        tag.putFloat("RotationRemaining", rotationRemaining);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            load(tag);
        }
    }
}