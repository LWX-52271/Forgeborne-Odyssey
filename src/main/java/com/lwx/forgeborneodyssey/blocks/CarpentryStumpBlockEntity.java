package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 木工墩：木头进墩，斧劈成板、刀削成棍。
 *
 * <p>为什么有这台：原木不会自己变成柴或板，得有人扶着、有人下家伙。墩子就是那个"扶着"的——
 * 把料卡在墩上，斧头才有地方吃劲；削树枝也一样，一手扶桩一手使刀，比悬空削稳当。
 *
 * <p>手里的活有三样：
 * <ul>
 *   <li>斧劈原木：出同种木板料六条，另落一根柴（料头不算废）；潜行则整根劈成柴四根。</li>
 *   <li>刀削树枝：一根韧枝削出两根木棍。</li>
 * </ul>
 */
public class CarpentryStumpBlockEntity extends BlockEntity {

    /** 一根原木劈出几条木板料：三条料拼两块板，六条料正好四块板，与原版持平。 */
    public static final int BOARDS_PER_LOG = 6;
    /** 整根劈柴出几根柴。 */
    public static final int FIREWOOD_PER_LOG = 4;
    /** 一根韧枝削出几根木棍。 */
    public static final int STICKS_PER_BRANCH = 2;
    /** 剖板要连着敲几下：手工剖板不是一斧子的事。 */
    public static final int CHOPS_FOR_BOARDS = 4;
    /** 拿锛剖板只要三下：横刃吃木比顺纹下斧宽，这是锛的本行。 */
    public static final int CHOPS_FOR_BOARDS_ADZE = 3;
    /** 整根劈柴要敲几下。比剖板多一下：柴是通体裂开的。 */
    public static final int CHOPS_FOR_FUEL = 5;

    private ItemStack storedItem = ItemStack.EMPTY;
    /** 已经敲了几下（只在墩上有原木时有效）。 */
    private int chops = 0;
    /** 当前这几下敲的是哪个目标：剖板还是劈柴。换目标就从头数。 */
    private boolean chopIntoFuel = false;

    public CarpentryStumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CARPENTRY_STUMP_BLOCK_ENTITY.get(), pos, state);
    }

    /** 能卡在墩上的料：原木，或者有韧性的树枝。判定与方块那张表保持一致。 */
    public boolean isPlaceable(ItemStack stack) {
        return CarpentryStumpBlock.isPlaceable(stack);
    }

    public ItemStack storedItem() {
        return storedItem;
    }

    public boolean holdsLog() {
        return storedItem.is(ItemTags.LOGS);
    }

    public boolean holdsBranch() {
        return !storedItem.isEmpty() && storedItem.is(ModItems.FLEXIBLE_BRANCH.get());
    }

    public boolean insertItem(ItemStack stack) {
        if (!storedItem.isEmpty()) return false;
        if (!isPlaceable(stack)) return false;
        storedItem = stack.copy();
        storedItem.setCount(1);
        resetChops();
        setChanged();
        syncToNearbyPlayers();
        return true;
    }

    public ItemStack takeItem() {
        ItemStack out = storedItem;
        storedItem = ItemStack.EMPTY;
        resetChops();
        setChanged();
        syncToNearbyPlayers();
        return out;
    }

    /** 斧劈原木；{@code intoFuel} 为真时整根劈成柴。 */
    public List<ItemStack> splitLog(boolean intoFuel) {
        List<ItemStack> products = new ArrayList<>();
        if (!holdsLog()) return products;
        if (intoFuel) {
            products.add(new ItemStack(ModItems.FIREWOOD.get(), FIREWOOD_PER_LOG));
        } else {
            ItemStack boards = boardsOf(storedItem);
            if (!boards.isEmpty()) {
                products.add(boards);
                products.add(new ItemStack(ModItems.FIREWOOD.get(), 1));
            } else {
                // 认不出这种原木的板材，就整根当柴烧，别让人白劈
                products.add(new ItemStack(ModItems.FIREWOOD.get(), FIREWOOD_PER_LOG));
            }
        }
        storedItem = ItemStack.EMPTY;
        resetChops();
        setChanged();
        syncToNearbyPlayers();
        return products;
    }

    /** 刀削树枝出木棍。 */
    public List<ItemStack> shaveBranch() {
        List<ItemStack> products = new ArrayList<>();
        if (!holdsBranch()) return products;
        products.add(new ItemStack(Items.STICK, STICKS_PER_BRANCH));
        storedItem = ItemStack.EMPTY;
        resetChops();
        setChanged();
        syncToNearbyPlayers();
        return products;
    }

    /**
     * 记一下这一斧，返回到目前为止一共敲了几下。
     *
     * <p>进度只存在方块实体里（进 NBT），不进方块状态也不发给客户端：
     * 只有按斧头的人需要看「3/4」，渲染出来的样子不用跟着变。
     * 换目标（剖板 ↔ 劈柴）或者料换了，就从头数。
     */
    public int addChop(boolean intoFuel) {
        if (storedItem.isEmpty() || chopIntoFuel != intoFuel) {
            chops = 0;
            chopIntoFuel = intoFuel;
        }
        chops++;
        setChanged();
        return chops;
    }

    /** 已经敲了几下。 */
    public int chopsDone() {
        return chops;
    }

    private void resetChops() {
        chops = 0;
        chopIntoFuel = false;
    }

    /**
     * 原木对应的木板料：去掉剥皮前缀与木/干后缀，再拼 {@code plank_strip_<wood>}。
     * 认得就出料，认不得返回空栈（由调用方当柴处理）。
     */
    public static ItemStack boardsOf(ItemStack log) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(log.getItem());
        String path = id.getPath();
        if (path.startsWith("stripped_")) {
            path = path.substring("stripped_".length());
        }
        path = path.replaceAll("(_log|_wood|_stem|_hyphae)$", "");
        Item strip = BuiltInRegistries.ITEM.get(
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "plank_strip_" + path));
        if (strip == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(strip, BOARDS_PER_LOG);
    }

    public void dropContents() {
        if (level == null) return;
        if (!storedItem.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, storedItem);
            storedItem = ItemStack.EMPTY;
            resetChops();
        }
    }

    private void syncToNearbyPlayers() {
        if (level == null || level.isClientSide) return;
        // 先把「墩上有没有料」写进方块状态：状态一定同步，渲染器拿它当闸门，
        // 就算下面两个数据包都丢了，客户端也不会继续画一根已经不存在的树枝。
        updateFilledState();
        // 再走原版那条广播（看着这个区块的人都会收到数据包），下面那手动的循环只是兼保险
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        ServerLevel serverLevel = (ServerLevel) level;
        Packet<ClientGamePacketListener> packet = getUpdatePacket();
        for (Player player : serverLevel.players()) {
            if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5) < 256.0) {
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    serverPlayer.connection.send(packet);
                }
            }
        }
    }

    /** 把「有没有料」同步成方块状态；状态没变就什么也不做，避免无谓的方块更新。 */
    private void updateFilledState() {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(CarpentryStumpBlock.FILLED)) return;
        boolean filled = !storedItem.isEmpty();
        if (state.getValue(CarpentryStumpBlock.FILLED) != filled) {
            level.setBlock(worldPosition, state.setValue(CarpentryStumpBlock.FILLED, filled), 3);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // 旧存档里的墩子带着料、状态却还是默认的「空」：进服时补一次，免得料看不见
        updateFilledState();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!storedItem.isEmpty()) {
            tag.put("Stored", storedItem.save(new CompoundTag()));
        }
        // 敲到一半下线也别白敲：进度存在方块实体里
        if (chops > 0) {
            tag.putInt("Chops", chops);
            tag.putBoolean("ChopFuel", chopIntoFuel);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        storedItem = tag.contains("Stored") ? ItemStack.of(tag.getCompound("Stored")) : ItemStack.EMPTY;
        chops = tag.getInt("Chops");
        chopIntoFuel = tag.getBoolean("ChopFuel");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (!storedItem.isEmpty()) {
            tag.put("Stored", storedItem.save(new CompoundTag()));
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
