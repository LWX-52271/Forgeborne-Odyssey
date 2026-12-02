package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 木工墩：一段齐腰高的树桩，木料卡在上面，斧劈、刀削都在这儿使。
 *
 * <p>不是通用工作台——墩上只有一件事：把木头拆成能用的料。合木板、绑支架这些活
 * 仍在徒手活计面板里做。
 *
 * <p>放料与取料都走<b>潜行右键</b>：手一抖右键墩子不会把料卡上去、也不会把料取下来，
 * 斧劈、刀削仍是普通右键（斧劈的潜行是「整根劈柴」，与放料互不相干——手上拿的东西不同）。
 *
 * <p>手上拿着东西时，原版其实<b>不会</b>把右键交到这里：{@code ServerPlayerGameMode#useItemOn}
 * 里「潜行 + 手上有物品」会直接跳过 {@code Block#use}，于是手里那块原木被当成方块贴到墩顶上。
 * 所以 {@code BlockInteractionHandler#onRightClickBlock} 对墩子把 {@code setUseBlock(ALLOW)}
 * 打开，把方块这一半按回来，判定仍然全在这个方法里。
 */
public class CarpentryStumpBlock extends BaseEntityBlock {

    public static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 13.0D, 15.0D);

    /**
     * 墩上卡着料时放大选择框到整格高：渲染出来的原木/韧枝顶到 1.0 格，
     * 碰撞箱只到 13/16，玩家瞄着料上那段画出来的木头射线打不中方块，就只能点墩身——很烦。
     * 只改选择框（getShape），碰撞（getCollisionShape）保持不变，走路时看着还是矮墩子。
     */
    public static final VoxelShape SHAPE_WITH_ITEM = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 16.0D, 15.0D);

    /**
     * 墩上有没有料。
     *
     * <p>为什么状态要重复记一份：方块状态一定同步（走区块包与方块更新包），而方块实体数据包
     * 一旦漏发，客户端就会拿旧内容物一直画——削完树枝后墩上留着一根树枝，正是这么来的。
     * 让渲染器先看这个属性，最坏情况是「该画没画」，不会再出现「清空了还画着」。
     */
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");

    /**
     * 墩子用的是哪种木头：做的时候从哪根原木来，模型就用那根原木的树皮/年轮贴图。
     *
     * <p>这里只存一个枚举，模型靠 blockstates 的 {@code wood=xxx} 变体换贴图。
     * 1.20.1 已经没有 {@code StringProperty}（被移除了），所以用 EnumProperty。
     */
    public enum Wood implements StringRepresentable {
        OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, CRIMSON, WARPED;

        private final String name = name().toLowerCase(Locale.ROOT);

        @Override
        public String getSerializedName() {
            return name;
        }

        @Nullable
        public static Wood byName(String name) {
            for (Wood wood : values()) {
                if (wood.name.equals(name)) {
                    return wood;
                }
            }
            return null;
        }
    }

    public static final EnumProperty<Wood> WOOD = EnumProperty.create("wood", Wood.class);

    private static final TagKey<Item> AXE_TAG =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/axes"));
    private static final TagKey<Item> KNIFE_TAG =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/knives"));

    public CarpentryStumpBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FILLED, Boolean.FALSE).setValue(WOOD, Wood.OAK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILLED, WOOD);
    }

    /** 放下墩子时按手里的墩子物品定木头种类，模型才会跟着换贴图。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WOOD, woodOfStumpItem(context.getItemInHand()));
    }

    /** 拆下来时换成对应木头的那件墩子物品（掉落表给的是橡木那件，这里替换掉）。 */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack woodDrop = new ItemStack(itemFor(state.getValue(WOOD)));
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack drop : super.getDrops(state, params)) {
            if (drop.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == this) {
                result.add(woodDrop.copyWithCount(drop.getCount()));
            } else {
                result.add(drop);
            }
        }
        return result;
    }

    /** 创造模式中键取方块：拿回来的得是这一种木头的墩子，不是默认橡木那件。 */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(itemFor(state.getValue(WOOD)));
    }

    /** 这件物品是不是木工墩（十件物品共用一个方块，所以不能用方块反查）。 */
    public static boolean isStumpItem(Item item) {
        for (Wood wood : Wood.values()) {
            if (itemFor(wood) == item) {
                return true;
            }
        }
        return false;
    }

    /** 木头种类到墩子物品的对应（方块只有一个，物品按木头分成十件）。 */
    public static Item itemFor(Wood wood) {
        return switch (wood) {
            case SPRUCE -> ModItems.SPRUCE_CARPENTRY_STUMP_ITEM.get();
            case BIRCH -> ModItems.BIRCH_CARPENTRY_STUMP_ITEM.get();
            case JUNGLE -> ModItems.JUNGLE_CARPENTRY_STUMP_ITEM.get();
            case ACACIA -> ModItems.ACACIA_CARPENTRY_STUMP_ITEM.get();
            case DARK_OAK -> ModItems.DARK_OAK_CARPENTRY_STUMP_ITEM.get();
            case MANGROVE -> ModItems.MANGROVE_CARPENTRY_STUMP_ITEM.get();
            case CHERRY -> ModItems.CHERRY_CARPENTRY_STUMP_ITEM.get();
            case CRIMSON -> ModItems.CRIMSON_CARPENTRY_STUMP_ITEM.get();
            case WARPED -> ModItems.WARPED_CARPENTRY_STUMP_ITEM.get();
            case OAK -> ModItems.CARPENTRY_STUMP_ITEM.get();
        };
    }

    /** 手里的墩子物品对应哪种木头；不是墩子就按原木名推，认不出退橡木。 */
    public static Wood woodOfStumpItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return Wood.OAK;
        }
        Item item = stack.getItem();
        for (Wood wood : Wood.values()) {
            if (itemFor(wood) == item) {
                return wood;
            }
        }
        return woodOfLog(stack);
    }

    /** 从原木物品名拆出木头种类：{@code stripped_dark_oak_log} → {@code DARK_OAK}，认不出退橡木。 */
    public static Wood woodOfLog(ItemStack log) {
        if (log.isEmpty()) {
            return Wood.OAK;
        }
        String path = BuiltInRegistries.ITEM.getKey(log.getItem()).getPath();
        if (path.startsWith("stripped_")) {
            path = path.substring("stripped_".length());
        }
        for (String suffix : new String[]{"_log", "_wood", "_stem", "_hyphae"}) {
            if (path.endsWith(suffix)) {
                path = path.substring(0, path.length() - suffix.length());
                break;
            }
        }
        Wood wood = Wood.byName(path);
        return wood == null ? Wood.OAK : wood;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FILLED) ? SHAPE_WITH_ITEM : SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarpentryStumpBlockEntity(pos, state);
    }

    private static boolean isAxe(ItemStack stack) {
        return stack.getItem() instanceof AxeItem || stack.is(AXE_TAG);
    }

    private static boolean isKnife(ItemStack stack) {
        return stack.is(KNIFE_TAG);
    }

    /** 能卡在墩上的料：原木，或者有韧性的树枝。 */
    public static boolean isPlaceable(ItemStack stack) {
        return stack.is(ItemTags.LOGS) || stack.is(ModItems.FLEXIBLE_BRANCH.get());
    }

    /**
     * 手上这件东西对墩子有话说（斧、刀、能卡上去的料）。
     *
     * <p>{@code BlockInteractionHandler} 用它判断要不要把「潜行 + 手上有东西」时被原版跳过的
     * 方块交互按回来；其余物品照旧走原版语义（比如确实想把方块贴在墩顶上）。
     */
    public static boolean caresAboutStump(ItemStack stack) {
        return isAxe(stack) || isKnife(stack) || isPlaceable(stack);
    }

    /**
     * 墩面上的木屑：哪件料被劈/被削，就飞哪件的碎屑（原版 ITEM 粒子直接用物品贴图）。
     *
     * <p>只在服务端发（{@link ServerLevel#sendParticles} 会广播给看得见的玩家）；带进来的栈只借来取贴图，
     * 粒径、速度都小一点，看着像刨下来的屑而不是摔碎了东西。
     */
    private static void chips(Level level, BlockPos pos, ItemStack like, int count, double spread, double speed) {
        if (like.isEmpty() || count <= 0) return;
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack sample = like.copy();
        sample.setCount(1);
        serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, sample),
                pos.getX() + 0.5D, pos.getY() + 14.0D / 16.0D, pos.getZ() + 0.5D,
                count, spread, spread * 0.45D, spread, speed);
    }

    /**
     * 产物先塞玩家背包，塞不下才丢在玩家脚下。
     *
     * <p>不能丢在方块上方：墩顶正是渲染器画料的位置，掉在那儿的木板会被玩家当成
     * 「料还卡在墩上没处理」，和状态显示打架。
     */
    private static void handOver(Player player, List<ItemStack> products) {
        for (ItemStack product : products) {
            if (product.isEmpty()) {
                continue;
            }
            // Inventory#add 收下这栈之后会把传进去的 ItemStack setCount(0)，别在 add 之后再读它
            if (!player.getInventory().add(product)) {
                player.drop(product, false);
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof CarpentryStumpBlockEntity stump)) return InteractionResult.PASS;

        ItemStack held = player.getItemInHand(hand);
        boolean sneaking = player.isShiftKeyDown();

        // 斧劈原木：不是一下完事，得连着敲几下，进度记在方块实体上
        if (isAxe(held) && stump.holdsLog()) {
            // 锛横刃削平木头，剖板比斧少一下；整根裂成柴的活它干不了
            boolean adze = held.is(ModItems.POLISHED_STONE_ADZE.get());
            boolean intoFuel = sneaking;
            if (adze && intoFuel) {
                ActionBarGate.notify(player, Component.translatable(
                        "message.forgeborneodyssey.stump.adze_no_fuel"));
                return InteractionResult.CONSUME;
            }
            // 木屑得按「被劈的那根料」飞，splitLog 之后墩上就空了，先留一份
            ItemStack cutLog = stump.storedItem().copy();
            int need = adze ? CarpentryStumpBlockEntity.CHOPS_FOR_BOARDS_ADZE
                            : (intoFuel ? CarpentryStumpBlockEntity.CHOPS_FOR_FUEL
                                        : CarpentryStumpBlockEntity.CHOPS_FOR_BOARDS);
            int done = Math.min(stump.addChop(intoFuel), need);

            // 每一下都算一次挥砍：耐久一点、声音一点，越劈越闷（木头要裂开了）
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            level.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS,
                    0.75F, 0.95F - 0.07F * done);
            chips(level, pos, cutLog, 4 + done, 0.16D + 0.02D * done, 0.08D);

            if (done < need) {
                ActionBarGate.notify(player, Component.translatable(
                        "message.forgeborneodyssey.stump.chopping", done, need));
                return InteractionResult.CONSUME;
            }

            List<ItemStack> products = stump.splitLog(intoFuel);
            handOver(player, products);
            chips(level, pos, cutLog, intoFuel ? 16 : 12, intoFuel ? 0.34D : 0.30D, intoFuel ? 0.16D : 0.14D);
            chips(level, pos, new ItemStack(ModItems.FIREWOOD.get()), 3, 0.24D, 0.05D);
            ActionBarGate.notify(player, Component.translatable(
                    intoFuel ? "message.forgeborneodyssey.stump.fuel"
                             : (adze ? "message.forgeborneodyssey.stump.adze_boards"
                                     : "message.forgeborneodyssey.stump.boards"),
                    intoFuel ? CarpentryStumpBlockEntity.FIREWOOD_PER_LOG
                             : CarpentryStumpBlockEntity.BOARDS_PER_LOG));
            return InteractionResult.CONSUME;
        }

        // 刀削树枝
        if (isKnife(held) && stump.holdsBranch()) {
            ItemStack cutBranch = stump.storedItem().copy();
            List<ItemStack> products = stump.shaveBranch();
            handOver(player, products);
            chips(level, pos, cutBranch, 8, 0.18D, 0.10D);
            if (!products.isEmpty()) {
                chips(level, pos, products.get(0), 2, 0.16D, 0.05D);
            }
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 1.4F);
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.shaved", CarpentryStumpBlockEntity.STICKS_PER_BRANCH));
            return InteractionResult.CONSUME;
        }

        // 潜行右键、空手：把墩上的料取回来
        if (sneaking && held.isEmpty() && !stump.storedItem().isEmpty()) {
            ItemStack out = stump.takeItem();
            // Inventory#add 收下这栈之后会把传进去的 ItemStack setCount(0)，
            // 提示文案要的名字、粒子要的贴图都得在 add 之前取好
            ItemStack takenForParticles = out.copy();
            Component takenName = out.getHoverName();
            if (!player.getInventory().add(out)) {
                player.drop(out, false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
            chips(level, pos, takenForParticles, 5, 0.15D, 0.05D);
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.taken", takenName));
            return InteractionResult.CONSUME;
        }

        // 潜行右键：把料卡上墩（原木或韧枝）
        if (sneaking && !held.isEmpty() && stump.storedItem().isEmpty() && isPlaceable(held)) {
            Component placedName = held.getHoverName();
            ItemStack putForParticles = held.copy();
            if (!stump.insertItem(held)) return InteractionResult.PASS;
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
            chips(level, pos, putForParticles, 4, 0.12D, 0.03D);
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.placed", placedName));
            return InteractionResult.CONSUME;
        }

        // 潜行右键、墩上已经卡着料：别让手里这块原木顺势贴到墩顶上，给一句提示
        if (sneaking && !held.isEmpty() && isPlaceable(held) && !stump.storedItem().isEmpty()) {
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.occupied", stump.storedItem().getHoverName()));
            return InteractionResult.CONSUME;
        }

        // 不潜行就想放料/取料：只给一句提示，墩上的东西不动
        if (held.isEmpty() && !stump.storedItem().isEmpty()) {
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.sneak_take"));
            return InteractionResult.CONSUME;
        }
        if (!held.isEmpty() && stump.storedItem().isEmpty() && isPlaceable(held)) {
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.stump.sneak_place"));
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof CarpentryStumpBlockEntity stump) {
                stump.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
