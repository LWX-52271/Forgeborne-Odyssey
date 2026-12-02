package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 熔炼炉（M2）：把焙砂炼成粗铜。
 * <p>
 * 操作顺序是「放焙砂 → 放木炭 → 放熔剂 → 放坩埚 → 弓钻点火 → 反复鼓风 → 取料」。
 * 温度不显示数字，只看火色、听声音、读"炉壁烫不烫手"的文学描述。
 */
public class SmeltingFurnaceBlock extends BaseEntityBlock {

    /** 竖筒炉身：宽 1.9~14.1/16，高 12.1/16；鼓风皮囊在 +X 侧伸到方块边缘。 */
    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE =
            net.minecraft.world.phys.shapes.Shapes.box(1.9D / 16.0D, 0.0D, 1.9D / 16.0D,
                    1.0D, 12.1D / 16.0D, 14.1D / 16.0D);

    /** 炉口朝向：放置时对着玩家，鼓风口在它的右手边。 */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);
    /** 炉口里有没有放坩埚（只影响外观：放上去看得见）。 */
    public static final BooleanProperty CRUCIBLE = BooleanProperty.create("crucible");
    /*
     * 炉内的料量（焙砂 / 木炭 / 熔剂 / 铜粒 / 冰铜）不再进 blockstate。
     * 之前五个 IntegerProperty 乘上朝向、火、坩埚、皮囊、建造，一共 17.28 万种组合，
     * Block.<init> 里建 StateDefinition 时要把它们全展开，手机上直接卡死在启动。
     * 现在料量只走 BlockEntity 同步（getUpdateTag / getUpdatePacket），渲染器从 BE 读。
     */
    /** 陶风管后面接没接鼓风皮囊：真正把火吹过 1100 ℃ 的就是它。皮囊自带木管，直接插风口。 */
    public static final BooleanProperty BELLOWS = BooleanProperty.create("bellows");
    /** 刚用营造图垒起来的那两秒多为真：客户端据此播一次「泥条一层层垒起」。 */
    public static final BooleanProperty BUILDING = BooleanProperty.create("building");

    public SmeltingFurnaceBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(LIT, false)
                .setValue(HEAT, 0)
                .setValue(CRUCIBLE, false)
                .setValue(BELLOWS, false)
                .setValue(BUILDING, false)
                .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, HEAT, CRUCIBLE, BELLOWS, BUILDING, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 手工摆下去的（创造栏/命令）也垒一次：跟营造图建出来的一致。 */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace) {
            furnace.startBuild();
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // 炉体走 GeckoLib：几何体在做方块实体渲染器里画，方块模型只占位
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    /** 选择框/碰撞箱贴合炉体（14/16 高，比整块矮一截）。 */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level,
                                                               BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }

    // 碰撞箱按整块算：整块方块的高度，站在炉顶不会陷进炉口
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(BlockState state, BlockGetter level,
                                                                       BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return net.minecraft.world.phys.shapes.Shapes.block();
    }

    /**
     * 遮挡形状同样只到 14/16：这样贴着墙/地面摆的时候，邻接方块的面不会被剔除，
     * 炉子边上就不会露出一圈"缺口"。
     */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getOcclusionShape(BlockState state, BlockGetter level,
                                                                        BlockPos pos) {
        return SHAPE;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }


    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(LIT) ? Math.min(15, 12 + state.getValue(HEAT)) : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmeltingFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.SMELTING_FURNACE_BLOCK_ENTITY.get(), SmeltingFurnaceBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        boolean lit = state.getValue(LIT);

        // 1. 潜行空手：只给文学化的温度描述；炉子过热时把警告并进同一句。
        //    actionbar 只有一条，分两次发只会后一条顶掉前一条——温度就白查了。
        //    必须排在取产物前面：炉里还压着渣的时候，玩家潜行点炉子要的是看火色，不是把渣抓走。
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (!level.isClientSide) {
                MutableComponent report = Component.translatable(describeTemperature(furnace.getTemperature()));
                // 炉口也把锅里那一汪交代清楚：叫什么、多少、什么配比、多干净
                if (furnace.hasMolten()) {
                    report = report.append(" ").append(Component.translatable(
                            "message.forgeborneodyssey.smelting.furnace_pot",
                            Component.translatable(com.lwx.forgeborneodyssey.items.MoltenMetal.nameKey(
                                    furnace.getMoltenFluid(), furnace.getMoltenComposition())),
                            furnace.getMoltenFluid().getAmount(),
                            com.lwx.forgeborneodyssey.quality.AlloyMix.ratioText(furnace.getMoltenComposition()),
                            furnace.getMoltenPurity()));
                } else if (furnace.hasCharge()) {
                    report = report.append(" ").append(Component.translatable(
                            "message.forgeborneodyssey.smelting.furnace_charge", massText(furnace.chargeMassG())));
                }
                if (lit && furnace.isOverheating()) {
                    report = report.append(" ")
                            .append(Component.translatable("message.forgeborneodyssey.smelting.overheat_warning"));
                }
                ActionBarGate.notify(player, report);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. 取产物：渣、溅出来的铜粒、裂埚的炉瘤。炉子还烫着就不能空手抓，得拿木夹钳。
        // 但埚里已经化开金属时，右键一律先指向端埚（不然产物一挡，金属就白白凉在埚里）。
        if (furnace.hasProducts() && !furnace.hasMolten()
                && (held.isEmpty() || WoodenTongsItem.isTongs(held))) {
            boolean hot = lit || furnace.getTemperature() >= 100;
            if (hot && !WoodenTongsItem.isTongs(held)) {
                if (!level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.smelting.products_too_hot"), true);
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                for (ItemStack out : furnace.takeProducts()) {
                    if (!player.addItem(out)) {
                        player.drop(out, false);
                    }
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.1F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2b. 青枝拘铜水：枝里的碳把铜水吸的氧吃掉，浇出来才不出针眼
        if (held.is(ModItems.FLEXIBLE_BRANCH.get())) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            int polled = furnace.pollMolten(level, pos);
            if (polled != 0) {
                String key = polled == 1
                        ? "message.forgeborneodyssey.smelting.poll_no_metal"
                        : polled == 2
                        ? "message.forgeborneodyssey.smelting.poll_cold"
                        : "message.forgeborneodyssey.smelting.poll_clean";
                player.displayClientMessage(Component.translatable(key), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.7F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CLOUD,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        12, 0.2, 0.25, 0.2, 0.01);
            }
            return InteractionResult.sidedSuccess(false);
        }

        // 2c. 铲子压火：摊开炭床、压一层土，火就停了。料与炉温都留着，回头添炭还能接着烧
        if (held.is(ItemTags.SHOVELS) && lit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            furnace.douseWithShovel();
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 0.6F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CLOUD,
                        pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                        14, 0.28, 0.15, 0.28, 0.02);
            }
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.smelting.doused"), true);
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            return InteractionResult.sidedSuccess(false);
        }

        // 3. 放焙砂
        if (held.is(ModItems.RAW_TETRAHEDRITE.get()) || held.is(ModItems.TETRAHEDRITE_GRAIN.get())) {
            // 黝铜矿是硫化矿，直接下锅只会冒二氧化硫、什么也炼不出来：先去焙烧堆烧成铜焙砂
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.roast_first"), true);
            }
            return InteractionResult.FAIL;
        }
        // 3a. 生硫化矿：不必焙烧，带着硫直接下锅造锍——两火法的第一火
        if (furnace.isSulphideOre(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.addSulphide(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (furnace.isCopperConcentrate(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.addConcentrate()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3b. 锡料：锡石是氧化物，不用焙烧；精矿/粗砂/原矿碎块、粗锡锭（按两单位）都能直接还原
        if (furnace.isTinOre(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.addTin(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4. 铅料：方铅矿焙砂熔点低直接还原；粗铅锭回炉按一份铅算
        if (furnace.isLeadConcentrate(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.lead_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addLead()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3c. 铜锭直接回炉：要配合金时把炼好的铜丢进坩埚，省一道还原
        if (furnace.isCopperMetal(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.metal_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addCopperIngot()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3e. 青铜件回炉：只当碎铜料，十块出七块，里面的锡铅砷一并烧进渣里
        if (furnace.isBronzeScrap(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.metal_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addScrap(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.smelting.scrap_added"), true);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3f. 铜碎片：碎料不单开一炉，攒够一百二十克才折一份铜料
        if (held.is(ModItems.COPPER_FRAGMENT.get())) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 碎料也得进坩埚：铺在炉底只会被炭灰盖住、聚不起来
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.prill_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addFragment(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            player.displayClientMessage(Component.translatable(
                    "message.forgeborneodyssey.smelting.fragment_added",
                    furnace.fragmentGramG(),
                    SmeltingFurnaceBlockEntity.FRAGMENT_PART_G,
                    furnace.fragmentParts()), true);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.5F, 1.6F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3d. 砷矿：历史上最早的"青铜"其实是砷铜，含砷矿直接下锅
        if (furnace.isArsenicOre(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.metal_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addArsenic(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4b. 铜粒：得先有坩埚，捞出来的铜粒要重新化开才聚得成块
        if (held.is(ModItems.COPPER_PRILL.get())) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.prill_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addPrill()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_prill"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4c. 冰铜：焙烧矿还原熔出来的那一坨，放进埚里再猛吹一道才成铜
        if (held.is(ModItems.COPPER_MATTE.get())) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.hasCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.matte_no_crucible"), true);
                return InteractionResult.FAIL;
            }
            if (!furnace.addMatte()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_matte"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 5. 放木炭：火着着也能往里添，烧完一块自动接下一块
        if (held.is(net.minecraft.world.item.Items.CHARCOAL)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!furnace.addCharcoal()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_fuel"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 6. 放熔剂（石灰或砂）
        if (furnace.isFlux(held)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.addFlux(!held.is(net.minecraft.world.item.Items.SAND))) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.full_flux"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            tellCharge(player, held, furnace.chargeMassG(), SmeltingFurnaceBlockEntity.CHARGE_CAPACITY_G);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 7. 放坩埚
        if (held.is(ModItems.GRAY_CRUCIBLE.get())) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 火着着也能往里添料：真炉子就是一锹一锹加的，不必先压火
            if (!furnace.addCrucible()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.has_crucible"), true);
                return InteractionResult.FAIL;
            }
            // 端着凉住的金属回来重化：液体倒回埚里，温度也跟着带进去
            if (com.lwx.forgeborneodyssey.items.MoltenMetal.hasMolten(held)
                    && !furnace.absorbMolten(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.molten_tank_full"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
            level.setBlock(pos, state.setValue(CRUCIBLE, true), 3);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 7a. 撇渣：手持陶制浇勺在炉口撇一下，把浮渣刮出来
        if (held.is(ModItems.CERAMIC_LADLE.get()) && furnace.hasMolten()) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!furnace.skimSlag()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.no_slag"), true);
                return InteractionResult.FAIL;
            }
            give(player, new ItemStack(ModItems.COPPER_SLAG.get()));
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.smelting.skimmed",
                            furnace.getMoltenSlag()), true);
            level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.5F, 1.6F);
            return InteractionResult.sidedSuccess(false);
        }

        // 7d. 空手压一下皮囊：这才是真火候，一口气压出十秒的风。
        //     必须排在 7b（端坩埚）前面：烧着的时候空手点炉子，玩家想的是鼓风，
        //     而不是被一句「烫手，拿钳子夹」挡回来。
        if (held.isEmpty() && !player.isShiftKeyDown() && state.getValue(BELLOWS)
                && lit && !furnace.hasProducts()) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            furnace.pumpBellows(player);
            return InteractionResult.sidedSuccess(false);
        }

        // 7b. 端出坩埚：炉子烧着的时候里外都是烫的——短柄木钳夹得出但会燎手，空手直接拿不住
        if (furnace.hasCrucible() && (!furnace.hasProducts() || furnace.hasMolten())
                && (WoodenTongsItem.isTongs(held) || held.isEmpty())) {
            boolean hot = lit || furnace.getTemperature() >= 100;
            boolean longTongs = held.getItem() instanceof com.lwx.forgeborneodyssey.items.tools.LongWoodenTongsItem;
            // 埚里有金属：只能长柄木夹钳，短柄的够不着、空手更别想
            if (furnace.hasMolten() && !longTongs) {
                if (level.isClientSide) return InteractionResult.SUCCESS;
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.molten_needs_long_tongs"), true);
                return InteractionResult.FAIL;
            }
            if (hot && !longTongs) {
                if (level.isClientSide) return InteractionResult.SUCCESS;
                if (!WoodenTongsItem.isTongs(held)) {
                    // 空手拿坩埚：烫得握不住，得先找一把长柄木夹钳
                    player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.smelting.crucible_too_hot"), true);
                    return InteractionResult.FAIL;
                }
                // 短柄木钳能夹，但手背离炉口太近
                player.hurt(player.damageSources().hotFloor(), 2.0F);
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.tongs_too_short"), true);
            }
            if (level.isClientSide) return InteractionResult.SUCCESS;
            // 先把带金属的埚取出来，再拆埚（拆埚会把炉里的温度与状态洗掉）
            boolean hadMolten = furnace.hasMolten();
            boolean hadLayer = hadMolten || furnace.getMatteCount() > 0;
            int ingotsInPot = furnace.moltenIngots();
            FluidStack metalInPot = hadMolten ? furnace.getMoltenFluid().copy() : FluidStack.EMPTY;
            ItemStack outCrucible = furnace.takeMoltenCrucible();
            int[] spilled;
            if (hadLayer) {
                // 热埚里只有铜水、冰铜与渣：只把埚摘下来，炉膛里没化开的料、铜粒与粗铜锭一概留在炉里
                furnace.detachCrucible();
                spilled = new int[]{0, 0};
            } else {
                spilled = furnace.removeCrucible();
            }
            if (spilled == null) return InteractionResult.FAIL;
            // 埚和里面的料必须还给玩家：创造模式也一样，否则端一次埚就凭空消失，
            // 人手里只剩物品栏里那只空埚（金属自然也没有，悬停也不出熔融行）
            give(player, outCrucible);
            for (int i = 0; i < spilled[0]; i++) {
                give(player, new ItemStack(ModItems.ROASTED_COPPER_CONCENTRATE.get()));
            }
            // 熔剂是跟着坩埚一起端出来的，别把它留在炉膛里
            if (spilled[1] > 0) {
                Item fluxItem = furnace.isFluxLime()
                        ? ModItems.QUICKLIME.get()
                        : net.minecraft.world.item.Items.SAND;
                give(player, new ItemStack(fluxItem, spilled[1]));
            }
            // 端了什么东西出来要报准：埚里有没有金属，玩家的全部后续操作都看这一句
            Component report;
            if (hadMolten) {
                report = Component.translatable("message.forgeborneodyssey.smelting.took_crucible_molten",
                        ingotsInPot,
                        Component.translatable("item.forgeborneodyssey.molten_metal." + MoltenMetal.metalOf(metalInPot)));
            } else if (spilled[0] + spilled[1] > 0) {
                report = Component.translatable("message.forgeborneodyssey.smelting.took_crucible_ore");
            } else {
                report = Component.translatable("message.forgeborneodyssey.smelting.took_crucible");
            }
            player.displayClientMessage(report, true);
            if ((hadMolten || hadLayer) && furnace.hasCharge()) {
                // 只端走了埚：炉里的料还在，别让玩家以为一并丢进了背包
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.crucible_left_charge"), false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 7c. 鼓风皮囊：自带木管，直接拿它点风口就接上了，不用先插陶风管
        if (held.is(ModItems.BELLOWS_BAG_TUBED.get())) {
            if (state.getValue(BELLOWS)) {
                if (!level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.smelting.bellows_present"), true);
                }
                return InteractionResult.FAIL;
            }
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!player.isCreative()) held.shrink(1);
            level.setBlock(pos, state.setValue(BELLOWS, true), 3);
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.9F, 0.9F);
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.smelting.bellows_set"), true);
            return InteractionResult.sidedSuccess(false);
        }

        // 8a. 手持吹管：把交互让回给吹管本身，玩家会摆出吹气的动作、听见气声，
        //     吹管自己每 tick 沿着视线把风灌进鼓风口（pumpBlow 续 30 秒的风）
        if ((held.is(ModItems.CERAMIC_BLOWPIPE.get())
                || player.getOffhandItem().is(ModItems.CERAMIC_BLOWPIPE.get()))) {
            // 吹管还在冷却：什么都别做，交给吹管自己判冷却（它只会静静 fail，不出声）
            if (player.getCooldowns().isOnCooldown(ModItems.CERAMIC_BLOWPIPE.get())) {
                return InteractionResult.PASS;
            }
            if (!lit) {
                if (!level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.smelting.need_fire"), false);
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                // 兜底：就算物品自己的使用流程没接上，风也照样灌进去
                furnace.pumpBlow(player);
            }
            return InteractionResult.PASS;
        }

        // 8b. 空手且身上根本没有吹管、也没接皮囊：光靠嘴吹不热炉子
        if (lit && held.isEmpty() && !hasBlowpipe(player) && !state.getValue(BELLOWS)) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.need_pipe"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 9. 空手：没点火时先把没烧过的料倒出来（反悔），否则提示还缺什么
        if (held.isEmpty()) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!lit && furnace.hasCharge()) {
                List<ItemStack> spilled = furnace.removeAllCharge();
                if (!player.isCreative()) {
                    // 放进什么还什么：颗粒还是颗粒、粗砂还是粗砂，一样不折
                    for (ItemStack stack : spilled) {
                        give(player, stack.copy());
                    }
                }
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.took_charge"), true);
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
                return InteractionResult.sidedSuccess(false);
            }
            if (!lit && !furnace.canLight()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.smelting.need_charge"), true);
            }
            return InteractionResult.sidedSuccess(false);
        }

        return InteractionResult.PASS;
    }

    /** 温度感受：只说体感，不报度数。 */
    private static String describeTemperature(int temperature) {
        if (temperature >= 1150) return "message.forgeborneodyssey.smelting.feel_white";
        if (temperature >= 950) return "message.forgeborneodyssey.smelting.feel_orange";
        if (temperature >= 700) return "message.forgeborneodyssey.smelting.feel_red";
        if (temperature >= 400) return "message.forgeborneodyssey.smelting.feel_warm";
        return "message.forgeborneodyssey.smelting.feel_cool";
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        int heat = state.getValue(HEAT);
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        // 炉口在朝向上，火光与火星都从那一面冒出来
        double mouthX = facing.getStepX() * 0.34D;
        double mouthZ = facing.getStepZ() * 0.34D;

        boolean blowing = false;
        if (level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace) {
            blowing = level.getGameTime() - furnace.getLastBlowTick() < 14L;
        }

        // 烟：温度越高越浓，鼓风时被吹得更高更乱
        int smokeCount = 1 + heat;
        for (int i = 0; i < smokeCount; i++) {
            double sx = x + (random.nextDouble() - 0.5) * 0.4;
            double sz = z + (random.nextDouble() - 0.5) * 0.4;
            double sy = y + 1.0 + random.nextDouble() * (0.4 + heat * 0.35);
            level.addParticle(heat >= 2 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    sx, sy, sz,
                    blowing ? (random.nextDouble() - 0.5) * 0.06 : 0.0,
                    0.04 + heat * 0.012 + (blowing ? 0.05 : 0.0),
                    blowing ? (random.nextDouble() - 0.5) * 0.06 : 0.0);
        }

        // 炉口里跳动的火
        if (random.nextFloat() < 0.25F + heat * 0.15F) {
            level.addParticle(heat >= 2 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                    x + mouthX + (random.nextDouble() - 0.5) * 0.28,
                    y + 0.55 + random.nextDouble() * (0.3 + heat * 0.12),
                    z + mouthZ + (random.nextDouble() - 0.5) * 0.1,
                    0.0, 0.012 + heat * 0.008, 0.0);
        }

        // 鼓风的一瞬间：炉口喷火星
        if (blowing) {
            for (int i = 0; i < 3; i++) {
                level.addParticle(ParticleTypes.LAVA,
                        x + (random.nextDouble() - 0.5) * 0.3, y + 0.9 + random.nextDouble() * 0.4,
                        z + (random.nextDouble() - 0.5) * 0.3,
                        (random.nextDouble() - 0.5) * 0.05, 0.12 + random.nextDouble() * 0.08,
                        (random.nextDouble() - 0.5) * 0.05);
            }
            level.addParticle(ParticleTypes.SMALL_FLAME,
                    x + mouthX * 1.2D + (random.nextDouble() - 0.5) * 0.2, y + 0.5,
                    z + mouthZ * 1.2D,
                    0.0, 0.02, 0.03);
        }

        // 温度到顶：炉沿附近的热浪
        if (heat >= 3) {
            level.addParticle(ParticleTypes.LAVA, x, y + 1.05, z, 0.0, 0.0, 0.0);
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SMOKE,
                        x + (random.nextDouble() - 0.5) * 0.9, y + 1.2,
                        z + (random.nextDouble() - 0.5) * 0.9, 0.0, 0.01, 0.0);
            }
        }

        // 声音：柴火的噼啪，温度越高越密
        if (random.nextInt(90) < 6 + heat * 7) {
            level.playLocalSound(x, y, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS,
                    0.25F + heat * 0.12F, 0.7F + random.nextFloat() * 0.5F, false);
        }
        if (heat >= 2 && random.nextInt(120) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS,
                    0.35F + heat * 0.1F, 0.55F + random.nextFloat() * 0.15F, false);
        }
    }

    /** 站在烧透的炉子边上会被热浪燎到。 */
    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.Entity entity) {
        if (!state.getValue(LIT) || state.getValue(HEAT) < 3) return;
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) return;
        if (level.getGameTime() % 20 != 0) return;
        living.hurt(level.damageSources().inFire(), 1.0F);
        living.setSecondsOnFire(2);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace) {
                furnace.dropContents();
            }
            // 风口上接的皮囊是装上去的零件，拆炉要还给玩家
            if (state.hasProperty(BELLOWS) && state.getValue(BELLOWS)) {
                Block.popResource(level, pos, new ItemStack(ModItems.BELLOWS_BAG_TUBED.get()));
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** 塞给玩家，装不下就掉在脚边。 */
    private static void give(Player player, ItemStack stack) {
        if (!player.addItem(stack)) {
            player.drop(stack, false);
        }
    }

    /** 放完就报一句"现在多重"：一炉料按重量算，不按件数。 */
    private static void tellCharge(Player player, ItemStack stack, int massG, int capG) {
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.smelting.charge_mass",
                stack.getHoverName(), massText(massG), massText(capG)), true);
    }

    /** 克数说成人话：不到一公斤报克，过了一公斤报到 0.1 公斤。 */
    private static String massText(int grams) {
        if (grams < 1000) return grams + " g";
        return String.format(java.util.Locale.ROOT, "%.1f kg", grams / 1000.0F);
    }

    /** 身上（含副手）有没有吹管——用来判断要不要提示"嘴吹不动"。 */
    private static boolean hasBlowpipe(Player player) {
        if (player.getMainHandItem().is(ModItems.CERAMIC_BLOWPIPE.get())
                || player.getOffhandItem().is(ModItems.CERAMIC_BLOWPIPE.get())) {
            return true;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CERAMIC_BLOWPIPE.get())) return true;
        }
        return false;
    }

    /** 弓钻点火入口（由 FireDrillItem 调用）。 */
    public static void ignite(Level level, BlockPos pos, BlockState state, Player player) {
        if (!(level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace)) return;
        if (state.getValue(LIT)) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.smelting.already_lit"), true);
            return;
        }
        if (!furnace.canLight()) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.smelting.need_charge"), true);
            return;
        }
        furnace.light();
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
                level.random.nextFloat() * 0.4F + 0.8F);
        // 点火就把账报清楚：几份料、几块炭、火候大概多久，玩家心里有个数
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.smelting.light_status",
                furnace.chargeBatches(), furnace.getCharcoalCount(), furnace.holdSeconds()), false);
        if (furnace.isAlreadyHot()) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.smelting.hot_furnace"), false);
        }
    }
}
