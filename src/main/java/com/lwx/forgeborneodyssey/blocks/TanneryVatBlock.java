package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 制革槽：一口木槽，注水后投树皮调成单宁液，再把干皮泡成鞣革。
 *
 * <p>没有 GUI，四件事都在右键上：倒水、投树皮、投干皮、起皮。池子里只有一笔账要紧——
 * 药液还能泡几张皮；表面颜色跟着池子的状态变：空槽木板色、清水偏蓝、单宁液像浓茶。
 *
 * <p>木种靠 {@link #WOOD} 状态属性换贴图：方块只有一个 {@code tannery_vat}，物品与配方按
 * 木头分成十件，槽帮和底板的木纹才跟手里的木板对得上（做法与织机、陶轮一致）。
 */
public class TanneryVatBlock extends BaseEntityBlock {

    /** 槽子只有十格高，站着看进去一目了然。 */
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 10.0D, 16.0D);

    public static final int STAGE_EMPTY = 0;
    public static final int STAGE_WATER = 1;
    public static final int STAGE_LIQUOR = 2;
    public static final int STAGE_SOAKING = 3;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);

    /**
     * 清水的四档水位：0 是没水，1~4 从槽底涨到满水线。
     *
     * <p>水面以前靠方块实体渲染器画，实测进游戏常常整片不出现（清水的半透明面
     * 在不同渲染批次里被吞掉），改成固定四档的薄片模型：水位变了就换模型，
     * 跟药液模型同一条路数，看得见也省一个渲染器。</p>
     */
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, 4);

    /** 一格水的毫桶数：一槽 1000 分四档，每档 250，跟皮水袋一次的量对得上。 */
    public static final int WATER_PER_LEVEL = 250;

    /** 毫桶水量换算成水位 0~4；有任何一点水至少显一档。 */
    public static int levelOf(int milliBuckets) {
        if (milliBuckets <= 0) {
            return 0;
        }
        return Math.min(4, (milliBuckets + WATER_PER_LEVEL - 1) / WATER_PER_LEVEL);
    }

    /**
     * 槽帮用的是哪种木板：做的时候从哪种木板来，模型就用那种板材的贴图。
     *
     * <p>与织机、陶轮共用同一套木种枚举。方块只有一个 {@code tannery_vat}，
     * 物品与配方按木头分成十件。</p>
     */
    public static final EnumProperty<CarpentryStumpBlock.Wood> WOOD = CarpentryStumpBlock.WOOD;

    /** 一槽水要多少毫桶：正好一桶，多了没有去处。 */
    public static final int WATER_NEEDED = 1000;

    /** 能鞣皮的树皮：目前只有桦树皮，留成标签方便以后加橡树皮。 */
    public static final TagKey<Item> TANNIN_BARK = TagKey.create(Registries.ITEM,
        new ResourceLocation("forgeborneodyssey", "tannin_bark"));

    public TanneryVatBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(STAGE, STAGE_EMPTY)
                .setValue(WATER, 0)
                .setValue(WOOD, CarpentryStumpBlock.Wood.OAK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, WATER, WOOD);
    }

    /** 放下槽子时按手里的制革槽物品定木种，槽帮木纹才会跟着换。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WOOD, woodOfItem(context.getItemInHand()));
    }

    /** 拆下来时换成对应木种的那件制革槽（掉落表给的是橡木那件，这里替换掉）。 */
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

    /** 创造模式中键取方块：拿回来的得是这一种木头的制革槽，不是默认橡木那件。 */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(itemFor(state.getValue(WOOD)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TanneryVatBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.TANNERY_VAT_BLOCK_ENTITY.get(), TanneryVatBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof TanneryVatBlockEntity vat)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        int stage = state.getValue(STAGE);

        // 1. 倒水：水桶 / 陶水罐一次满，皮水袋分次兑（创造模式不扣桶）
        if (isWaterSource(held)) {
            if (stage != STAGE_EMPTY) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.already_water"), true);
                return InteractionResult.CONSUME;
            }
            int poured = pourWater(player, hand, vat);
            if (poured <= 0) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.need_water"), true);
                return InteractionResult.CONSUME;
            }
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS,
                0.7F, 0.9F + level.random.nextFloat() * 0.2F);
            pouringEffect(level, pos);
            player.awardStat(Stats.ITEM_USED.get(held.getItem()));
            if (vat.water() >= WATER_NEEDED) {
                setStage(level, pos, state, STAGE_WATER);
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.filled"), true);
            } else {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.water_added",
                        poured, vat.water(), WATER_NEEDED, vat.waterNeeded()), true);
            }
            return InteractionResult.CONSUME;
        }

        // 2. 投树皮：清水槽里投四块，调成单宁液
        if (held.is(TANNIN_BARK)) {
            if (stage == STAGE_EMPTY || stage == STAGE_WATER) {
                if (stage == STAGE_EMPTY) {
                    reportWaterHeld(player, vat);
                    return InteractionResult.CONSUME;
                }
                if (player.isCreative() || held.getCount() >= TanneryVatBlockEntity.BARK_PER_BATH) {
                    if (!player.isCreative()) {
                        held.shrink(TanneryVatBlockEntity.BARK_PER_BATH);
                    }
                    vat.fillBath();
                    setStage(level, pos, state, STAGE_LIQUOR);
                    level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS,
                        0.8F, 0.85F + level.random.nextFloat() * 0.2F);
                    player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.tannery_vat.liquor",
                            TanneryVatBlockEntity.BARK_PER_BATH, TanneryVatBlockEntity.HIDES_PER_BATH),
                        true);
                } else {
                    // 四块才能调成一槽：不够就整批不动，免得玩家投了半槽白扔
                    player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.tannery_vat.need_bark",
                            TanneryVatBlockEntity.BARK_PER_BATH, held.getCount()),
                        true);
                }
                return InteractionResult.CONSUME;
            }
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.tannery_vat.already_liquor"), true);
            return InteractionResult.CONSUME;
        }

        // 3. 投干皮：一次一张，蹲着一次塞满（受同时在泡的上限与药液余量两头卡）；泡着也能续塞
        if (held.is(ModItems.DRIED_HIDE.get())) {
            if (stage == STAGE_EMPTY) {
                reportWaterHeld(player, vat);
                return InteractionResult.CONSUME;
            }
            if (stage == STAGE_WATER) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.need_liquor",
                        TanneryVatBlockEntity.BARK_PER_BATH), true);
                return InteractionResult.CONSUME;
            }
            if (vat.room() <= 0) {
                player.displayClientMessage(vat.hides() > 0
                    ? Component.translatable("message.forgeborneodyssey.tannery_vat.full",
                        TanneryVatBlockEntity.MAX_HIDES)
                    : Component.translatable("message.forgeborneodyssey.tannery_vat.spent"), true);
                return InteractionResult.CONSUME;
            }
            int want = player.isShiftKeyDown() ? (player.isCreative() ? vat.room() : held.getCount()) : 1;
            int put = vat.addHides(want);
            if (put <= 0) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.spent"), true);
                return InteractionResult.CONSUME;
            }
            if (!player.isCreative()) {
                held.shrink(put);
            }
            setStage(level, pos, state, STAGE_SOAKING);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_LEATHERWORKER, SoundSource.BLOCKS,
                0.7F, 0.85F + level.random.nextFloat() * 0.2F);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.tannery_vat.hides_in",
                    put, vat.hides(), TanneryVatBlockEntity.MAX_HIDES, vat.liquor()), true);
            return InteractionResult.CONSUME;
        }

        // 4. 空手：泡着就报进度或起皮，没泡就报池子还能泡几张
        if (held.isEmpty()) {
            if (stage == STAGE_SOAKING) {
                if (vat.isReady()) {
                    ItemStack out = vat.takeHides();
                    if (!out.isEmpty()) {
                        // 名字先取：Inventory#add 会把传进去的那栈清空
                        Component outName = out.getHoverName();
                        if (!player.getInventory().add(out)) {
                            player.drop(out, false);
                        }
                        setStage(level, pos, state, vat.bathSpent() ? STAGE_WATER : STAGE_LIQUOR);
                        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS,
                            0.7F, 0.9F + level.random.nextFloat() * 0.2F);
                        player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.tannery_vat.done", outName), true);
                        if (vat.bathSpent()) {
                            player.displayClientMessage(
                                Component.translatable("message.forgeborneodyssey.tannery_vat.spent"), true);
                        }
                    }
                } else {
                    player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.tannery_vat.progress",
                            vat.remainingSeconds()), true);
                }
                return InteractionResult.CONSUME;
            }
            if (player.isShiftKeyDown()) {
                vat.reportState(player);
                return InteractionResult.CONSUME;
            }
            if (stage == STAGE_LIQUOR) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.liquor_left",
                        vat.liquor(), TanneryVatBlockEntity.HIDES_PER_BATH), true);
                return InteractionResult.CONSUME;
            }
            if (stage == STAGE_WATER) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.tannery_vat.need_bark_hint",
                        TanneryVatBlockEntity.BARK_PER_BATH), true);
                return InteractionResult.CONSUME;
            }
            reportWaterHeld(player, vat);
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    /** 木头种类到制革槽物品的对应（方块只有一个，物品按木头分成十件）。 */
    public static Item itemFor(CarpentryStumpBlock.Wood wood) {
        return switch (wood) {
            case SPRUCE -> ModItems.TANNERY_VAT_SPRUCE_ITEM.get();
            case BIRCH -> ModItems.TANNERY_VAT_BIRCH_ITEM.get();
            case JUNGLE -> ModItems.TANNERY_VAT_JUNGLE_ITEM.get();
            case ACACIA -> ModItems.TANNERY_VAT_ACACIA_ITEM.get();
            case DARK_OAK -> ModItems.TANNERY_VAT_DARK_OAK_ITEM.get();
            case MANGROVE -> ModItems.TANNERY_VAT_MANGROVE_ITEM.get();
            case CHERRY -> ModItems.TANNERY_VAT_CHERRY_ITEM.get();
            case CRIMSON -> ModItems.TANNERY_VAT_CRIMSON_ITEM.get();
            case WARPED -> ModItems.TANNERY_VAT_WARPED_ITEM.get();
            case OAK -> ModItems.TANNERY_VAT_ITEM.get();
        };
    }

    /** 手里的制革槽物品对应哪种木头；不是制革槽物品就按木板名推，认不出退橡木。 */
    public static CarpentryStumpBlock.Wood woodOfItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return CarpentryStumpBlock.Wood.OAK;
        }
        Item item = stack.getItem();
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            if (itemFor(wood) == item) {
                return wood;
            }
        }
        return LoomBlock.woodOfPlanks(stack);
    }

    private static void setStage(Level level, BlockPos pos, BlockState state, int stage) {
        if (state.getValue(STAGE) != stage) {
            // 拿当前状态改：手上这份 state 是右键开头取的，中间注水已经把水位改过一回了，
            // 用它会把 water 改回 0，水明明倒进去了却看不见
            BlockState current = level.getBlockState(pos);
            if (!current.hasProperty(STAGE)) {
                current = state;
            }
            level.setBlock(pos, current.setValue(STAGE, stage), 3);
        }
    }

    /** 手上拿的是不是能给槽子注水的东西：水桶，或装着水的皮水袋 / 陶水罐；有多少算多少。 */
    public static boolean isWaterSource(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return true;
        }
        Optional<IFluidHandlerItem> handler = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
        if (handler.isEmpty()) {
            return false;
        }
        FluidStack simulated = handler.get().drain(new FluidStack(Fluids.WATER, WATER_NEEDED),
            IFluidHandler.FluidAction.SIMULATE);
        return !simulated.isEmpty() && simulated.getFluid().isSame(Fluids.WATER) && simulated.getAmount() > 0;
    }

    /**
     * 倒水：水桶换空桶，皮水袋 / 陶水罐扣水不扣容器。
     *
     * <p>一槽要 1000 毫桶：水桶、陶水罐（1000）一次注满；皮水袋只有 250，得倒四次。
     * 返回到底倒进去多少毫桶，0 表示这一下没倒进水（手上容器是空的）。
     */
    private static int pourWater(Player player, InteractionHand hand, TanneryVatBlockEntity vat) {
        ItemStack held = player.getItemInHand(hand);
        if (vat.waterNeeded() <= 0) {
            return 0;
        }
        if (held.is(Items.WATER_BUCKET)) {
            int poured = vat.addWater(vat.waterNeeded());
            if (!player.isCreative()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            return poured;
        }
        Optional<IFluidHandlerItem> optional = held.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
        if (optional.isEmpty()) {
            return 0;
        }
        IFluidHandlerItem handler = optional.get();
        FluidStack drained = handler.drain(new FluidStack(Fluids.WATER, vat.waterNeeded()),
            IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || !drained.getFluid().isSame(Fluids.WATER)) {
            return 0;
        }
        player.setItemInHand(hand, handler.getContainer());
        return vat.addWater(drained.getAmount());
    }

    /** 水没注满时给一句明白账：槽里有多少、还差多少，别只说一句「没水」。 */
    private static void reportWaterHeld(Player player, TanneryVatBlockEntity vat) {
        if (vat.water() > 0) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.tannery_vat.not_full",
                    vat.water(), WATER_NEEDED, vat.waterNeeded()), true);
        } else {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.tannery_vat.need_water"), true);
        }
    }

    private static void pouringEffect(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.sendParticles(ParticleTypes.SPLASH,
            pos.getX() + 0.5D, pos.getY() + 0.4D, pos.getZ() + 0.5D,
            16, 0.3D, 0.05D, 0.3D, 0.02D);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof TanneryVatBlockEntity vat) {
                vat.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
