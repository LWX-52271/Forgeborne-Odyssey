package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 磨石：一块平放的砂岩板，靠砂与水把打制出来的刃口磨光。
 *
 * <p>活儿全在右键上，没有 GUI：先把料放上去（骨料 / 石斧坯），再拿手或燧石工具一下一下地磨。
 * 磨石必须是湿的——拿水袋、水罐一类有水的容器浇一次，够磨 {@link #WET_MAX} 下；干了就磨不动。
 */
public class GrindstoneBlockEntity extends BlockEntity {

    /** 浇一次水能磨几下。 */
    public static final int WET_MAX = 16;
    /** 骨料磨出针 / 钩要几下。 */
    public static final int STROKES_BONE = 4;
    /** 石坯（斧/锛/铲/镰）磨出光刃要几下（石头比骨头硬，慢些）。 */
    public static final int STROKES_AXE_HEAD = 6;

    private ItemStack storedItem = ItemStack.EMPTY;
    private int strokes = 0;
    private int wetCharges = 0;

    public GrindstoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GRINDSTONE_BLOCK_ENTITY.get(), pos, state);
    }

    /** 料能不能上磨石。 */
    public static boolean isGrindable(ItemStack stack) {
        return !stack.isEmpty()
            && (stack.is(Items.BONE)
                || stack.is(ModItems.STONE_AXE_HEAD.get())
                || stack.is(ModItems.STONE_ADZE_HEAD.get())
                || stack.is(ModItems.STONE_SHOVEL_HEAD.get())
                || stack.is(ModItems.STONE_SICKLE_HEAD.get()));
    }

    /** 手上这工具能不能磨砧上这块料。 */
    public static boolean isGrindingTool(ItemStack tool) {
        return tool.is(ModItems.FLINT_FLAKE.get()) || tool.is(ModItems.FLINT_KNIFE_HEAD.get());
    }

    public ItemStack storedItem() {
        return storedItem;
    }

    public int strokes() {
        return strokes;
    }

    public int wetCharges() {
        return wetCharges;
    }

    public int requiredStrokes() {
        if (storedItem.isEmpty()) {
            return 0;
        }
        return storedItem.is(Items.BONE) ? STROKES_BONE : STROKES_AXE_HEAD;
    }

    public void insertItem(ItemStack stack) {
        this.storedItem = stack;
        this.strokes = 0;
        setChanged();
        sync();
    }

    /** 把料取走（空手蹲下右键 / 拆方块时用），进度一并清零。 */
    public ItemStack takeItem() {
        ItemStack back = storedItem;
        storedItem = ItemStack.EMPTY;
        strokes = 0;
        setChanged();
        sync();
        return back;
    }

    public void addWater() {
        this.wetCharges = WET_MAX;
        setChanged();
        sync();
        updateWetState();
    }

    /**
     * 水里还有没有水，直接写在顶面贴图上。
     *
     * <p>水量本来只在提示里报数，玩家磨到一半回头看见石面还是干的，会以为没浇上；
     * 这里让方块状态跟着水量走，湿了就深一块，磨干了自动浅回去。
     */
    private void updateWetState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.hasProperty(GrindstoneBlock.WET)) {
            return;
        }
        boolean wet = this.wetCharges > 0;
        if (state.getValue(GrindstoneBlock.WET) != wet) {
            level.setBlock(worldPosition, state.setValue(GrindstoneBlock.WET, Boolean.valueOf(wet)), 3);
        }
    }

    /**
     * 磨一下。
     *
     * @return 是否真的磨动了（料不齐、没水、工具不对时不磨）
     */
    public boolean grind(Player player, ItemStack tool) {
        if (level == null || level.isClientSide || storedItem.isEmpty()) {
            return false;
        }
        if (wetCharges <= 0) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.dry"),
                true
            );
            return false;
        }
        // 四种石坯都是石头，手按着就能磨；骨料才要燧石片 / 刀头刮
        boolean stoneHead = storedItem.is(ModItems.STONE_AXE_HEAD.get())
            || storedItem.is(ModItems.STONE_ADZE_HEAD.get())
            || storedItem.is(ModItems.STONE_SHOVEL_HEAD.get())
            || storedItem.is(ModItems.STONE_SICKLE_HEAD.get());
        if (!stoneHead && !isGrindingTool(tool)) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.need_flint"),
                true
            );
            return false;
        }

        // 磨下来的屑用哪件料的贴图，得在料被换成产物之前取好
        ItemStack ground = storedItem.copy();
        ground.setCount(1);

        this.wetCharges--;
        this.strokes++;
        if (this.wetCharges <= 0) {
            updateWetState();
        }
        int required = stoneHead ? STROKES_AXE_HEAD : STROKES_BONE;

        level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS,
            0.55F, 0.85F + level.random.nextFloat() * 0.3F);
        if (level instanceof ServerLevel serverLevel) {
            Vec3 top = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 0.32, worldPosition.getZ() + 0.5);
            // 水：一磨就溅出来几滴，说明砂和水真的在起作用
            serverLevel.sendParticles(ParticleTypes.SPLASH, top.x, top.y, top.z, 4, 0.22, 0.05, 0.22, 0.0);
            // 屑：直接拿摊着的那件料的贴图当碎粒，骨头掉骨屑、石斧坯掉石屑
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ground),
                top.x, top.y + 0.02, top.z, 3, 0.16, 0.02, 0.16, 0.01);
        }

        if (this.strokes >= required) {
            ItemStack output = outputFor(storedItem, tool);
            this.storedItem = ItemStack.EMPTY;
            this.strokes = 0;
            // 名字得在交出去之前取好：dropItemStack 会把这个栈就地抽干（count→0），
            // 事后再 getHoverName() 就只剩「空气」
            Component outName = output.getHoverName();
            if (!output.isEmpty()) {
                if (output.is(ModItems.POLISHED_AXE_HEAD.get()) || output.is(ModItems.POLISHED_ADZE_HEAD.get())
                    || output.is(ModItems.POLISHED_SHOVEL_HEAD.get())
                    || output.is(ModItems.POLISHED_SICKLE_HEAD.get())) {
                    QualityHelper.setWeightGrams(output, 180.0);
                }
                Containers.dropItemStack(level,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, output);
            }
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.done", outName),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.progress",
                    Component.translatable(storedItem.getDescriptionId()),
                    this.strokes, required),
                true
            );
        }

        setChanged();
        sync();
        return true;
    }

    /** 按料 + 手上工具决定磨出什么：燧石片磨出鱼钩，燧石刀头磨出针，石坯磨出光刃。 */
    private static ItemStack outputFor(ItemStack stored, ItemStack tool) {
        if (stored.is(ModItems.STONE_AXE_HEAD.get())) {
            return new ItemStack(ModItems.POLISHED_AXE_HEAD.get(), 1);
        }
        if (stored.is(ModItems.STONE_ADZE_HEAD.get())) {
            return new ItemStack(ModItems.POLISHED_ADZE_HEAD.get(), 1);
        }
        if (stored.is(ModItems.STONE_SHOVEL_HEAD.get())) {
            return new ItemStack(ModItems.POLISHED_SHOVEL_HEAD.get(), 1);
        }
        if (stored.is(ModItems.STONE_SICKLE_HEAD.get())) {
            return new ItemStack(ModItems.POLISHED_SICKLE_HEAD.get(), 1);
        }
        if (tool.is(ModItems.FLINT_KNIFE_HEAD.get())) {
            return new ItemStack(ModItems.BONE_NEEDLE.get(), 2);
        }
        if (tool.is(ModItems.FLINT_FLAKE.get())) {
            return new ItemStack(ModItems.BONE_FISH_HOOK.get(), 2);
        }
        return ItemStack.EMPTY;
    }

    public void dropContents() {
        if (level == null) {
            return;
        }
        if (!storedItem.isEmpty()) {
            Containers.dropItemStack(level,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, storedItem);
            storedItem = ItemStack.EMPTY;
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!storedItem.isEmpty()) {
            tag.put("Stored", storedItem.save(new CompoundTag()));
        }
        tag.putInt("Strokes", strokes);
        tag.putInt("Wet", wetCharges);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        storedItem = tag.contains("Stored") ? ItemStack.of(tag.getCompound("Stored")) : ItemStack.EMPTY;
        strokes = tag.getInt("Strokes");
        wetCharges = tag.getInt("Wet");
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
