package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.util.ActionBarGate;
import com.lwx.forgeborneodyssey.util.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.Containers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.world.phys.BlockHitResult;
import javax.annotation.Nullable;

import java.util.List;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.RenderShape;

public class FirePitBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty HAS_FUEL = BlockStateProperties.HAS_BOTTLE_0;
    
    // 火塘的自定义形状 - 根据更新后的模型调整碰撞箱
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 5.5D, 16.0D);
    // 架进火塘的陶鬲（坐进塘底，三足踩在塘底石板上）的轮廓；没有陶鬲时仍只报坑沿高度
    protected static final VoxelShape LI_IN_PIT_SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 14.6D, 14.0D);
    protected static final VoxelShape SHAPE_WITH_LI = net.minecraft.world.phys.shapes.Shapes.or(SHAPE, LI_IN_PIT_SHAPE);

    public FirePitBlock() {
        super(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK)
            .strength(2.0f, 6.0f)
            .sound(SoundType.STONE)
            .lightLevel((state) -> state.getValue(LIT) ? 15 : 0)
            .noOcclusion() // 禁止面剔除（里面是空坑，要能透光）
            .pushReaction(PushReaction.DESTROY));
        // 不再 noCollission()：没有碰撞箱时玩家直接穿过坑体，踩不到坑沿、也挡不住东西。
        // 碰撞箱就用 getShape 那 5.5/16 高的坑沿（Block#getCollisionShape 默认读 getShape）。
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(LIT, Boolean.valueOf(false))
            .setValue(FACING, Direction.NORTH)
            .setValue(HAS_FUEL, Boolean.valueOf(false)));
    }

    /**
     * 站到坑上就烧：玩家的脚底（minY）落在火塘这一格里，`Entity#checkInsideBlocks` 就会调到这里，
     * 所以站着不动也会持续烧——原版营火就是这么干活的。
     * hurt 自带 10 tick 无敌帧，实际约每 0.5 秒 1 点伤害，不会一秒糊死一个人。
     */
    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(LIT) && entity instanceof LivingEntity living && !living.fireImmune()) {
            living.hurt(level.damageSources().inFire(), 1.0F);
            living.setSecondsOnFire(3);
        }
        super.entityInside(state, level, pos, entity);
    }

    /**
     * 寻路把燃着的火塘归成火焰一类（DAMAGE_FIRE，原版对它的惩罚权重是 16）：村民等怕火的生物会绕开坑沿走，
     * 不再为了抄近道从火上直接踩过去被烧。熄灭后返回原版结果，火塘没火时照常可以经过。
     */
    @Override
    @Nullable
    public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return state.getValue(LIT) ? BlockPathTypes.DAMAGE_FIRE : super.getBlockPathType(state, level, pos, mob);
    }

    @Override
    public void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        BlockPos blockpos = hit.getBlockPos();
        if (!level.isClientSide && projectile.isOnFire() && projectile.mayInteract(level, blockpos) && !state.getValue(LIT)) {
            level.setBlock(blockpos, state.setValue(LIT, Boolean.valueOf(true)), 11);
        }
    }

    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
            .setValue(LIT, Boolean.valueOf(false))
            .setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof FirePitBlockEntity pit && pit.hasLi()) {
            return SHAPE_WITH_LI;
        }
        return SHAPE;
    }

    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof FirePitBlockEntity pit && pit.hasLi()) {
            return SHAPE_WITH_LI;
        }
        return SHAPE;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT)) {
            if (random.nextInt(10) == 0) {
                level.playLocalSound((double)pos.getX() + 0.5D, (double)pos.getY() + 0.5D, (double)pos.getZ() + 0.5D, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + random.nextFloat(), random.nextFloat() * 0.7F + 0.6F, false);
            }

            if (random.nextInt(5) == 0) {
                for(int i = 0; i < random.nextInt(1) + 1; ++i) {
                    level.addParticle(ParticleTypes.LAVA, (double)pos.getX() + 0.5D, (double)pos.getY() + 0.5D, (double)pos.getZ() + 0.5D, (double)(random.nextFloat() / 2.0F), 5.0E-5D, (double)(random.nextFloat() / 2.0F));
                }
            }

            // 火焰粒子效果
            for (int i = 0; i < 3; ++i) {
                double offsetX = random.nextDouble() * 0.6D + 0.2D;
                double offsetZ = random.nextDouble() * 0.6D + 0.2D;
                
                level.addParticle(
                    ParticleTypes.SMOKE,
                    pos.getX() + offsetX,
                    pos.getY() + 1.0D,
                    pos.getZ() + offsetZ,
                    0.0D,
                    0.05D,
                    0.0D
                );
                
                level.addParticle(
                    ParticleTypes.SMALL_FLAME,
                    pos.getX() + offsetX,
                    pos.getY() + 1.0D,
                    pos.getZ() + offsetZ,
                    0.0D,
                    0.01D,
                    0.0D
                );
            }
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, FACING, HAS_FUEL);
    }

    // EntityBlock 接口实现

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FirePitBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type == ModBlocks.FIRE_PIT_BLOCK_ENTITY.get()) {
            return (BlockEntityTicker<T>) (lvl, pos, st, blockEntity) -> ((FirePitBlockEntity) blockEntity).updateProcessing();
        }
        return null;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** 手上这件东西是「潜行右键才生效」的火塘动作：浇水灭炭，或铁锹拍灭。 */
    public static boolean caresAboutSneakUse(ItemStack stack) {
        return FluidHelper.isWaterContainer(stack)
                || stack.canPerformAction(net.minecraftforge.common.ToolActions.SHOVEL_FLATTEN);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack heldItem = player.getItemInHand(hand);

        // 陶鬲架进火塘：先处理陶鬲相关交互（架鬲 / 放生食 / 空手取），其余照常走下面的逻辑
        if (level.getBlockEntity(pos) instanceof FirePitBlockEntity pit) {
            InteractionResult liResult = handleLiInteraction(level, pos, player, hand, heldItem, pit);
            if (liResult != null) {
                return liResult;
            }
        }
        
        // 处理熄灭火塘（已点燃状态）
        if (state.getValue(LIT)) {
            if (FluidHelper.isWaterContainer(heldItem) && player.isShiftKeyDown()) {
                if (!level.isClientSide) {
                    // 水浇法制炭：向燃烧木质燃料的火塘洒水，概率产出炭块
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof FirePitBlockEntity firePitBE && firePitBE.hasFuel()) {
                        ItemStack fuelStack = firePitBE.getFuelItem();
                        if (!fuelStack.isEmpty()
                                && FirePitBlockEntity.isCharcoalSource(fuelStack)) {
                            int fuelTime = firePitBE.getFuelTime();
                            int potential = fuelTime / 75;
                            int produced = 0;
                            for (int i = 0; i < potential; i++) {
                                if (level.random.nextFloat() < 0.30f) {
                                    produced++;
                                }
                            }
                            if (produced > 0) {
                                Containers.dropItemStack(level,
                                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                        new ItemStack(ModItems.CHARCOAL_CLUMP.get(), produced));
                                ActionBarGate.notify(player, Component.translatable(
                                        "message.forgeborneodyssey.firepit.water_quench", produced));
                            }
                        }
                        firePitBE.clearFuel();
                        // 水浇透了的村落火塘不再是长明火种，重新点着后按普通火塘烧柴
                        firePitBE.setVillageHearth(false);
                    }

                    level.playSound(player, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    BlockState newState = state.setValue(LIT, Boolean.valueOf(false))
                            .setValue(HAS_FUEL, Boolean.valueOf(false));
                    level.setBlock(pos, newState, 11);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    level.gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE, pos);
                    FluidHelper.drainWaterAndReturnContainer(heldItem, player, hand);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // 用铲子右键熄灭
            else if (heldItem.canPerformAction(net.minecraftforge.common.ToolActions.SHOVEL_FLATTEN) && player.isShiftKeyDown()) {
                if (!level.isClientSide) {
                    level.playSound(player, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    BlockState newState = state.setValue(LIT, Boolean.valueOf(false));
                    level.setBlock(pos, newState, 11);
                    level.sendBlockUpdated(pos, state, newState, 3);
                    level.gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE, pos);
                    // 铲子耐久度消耗
                    heldItem.hurtAndBreak(1, player, (p) -> {
                        p.broadcastBreakEvent(hand);
                    });
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        
        // 处理燃料添加逻辑
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof FirePitBlockEntity firePitBE) {
            // 检查是否为燃料物品
            int burnTime = FirePitBlockEntity.getBurnTime(heldItem);
            if (burnTime > 0 && !heldItem.isEmpty()) {
                // 灶膛塞满就整份拒收：不扣物品、不放添柴音效，只报一句「还剩多少 / 上限多少」
                if (!level.isClientSide && !firePitBE.canAddFuel(burnTime)) {
                    ActionBarGate.notify(player, Component.translatable(
                            "message.forgeborneodyssey.firepit.fuel_full",
                            firePitBE.getFuelTime() / 20, FirePitBlockEntity.MAX_FUEL_TIME / 20));
                    return InteractionResult.FAIL;
                }
                if (!level.isClientSide) {
                    // 添加燃料到方块实体
                    firePitBE.addFuel(heldItem, burnTime);
                    
                    // 播放添加燃料的音效 - 使用物品放置声音
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, 
                        SoundSource.BLOCKS, 0.5f, 1.0f);
                    
                    // 消耗燃料物品
                    if (!player.isCreative()) {
                        heldItem.shrink(1);
                    }
                    
                    // 设置方块状态为有燃料（如果已点燃则保持点燃状态）
                    BlockState newState = state.setValue(HAS_FUEL, Boolean.valueOf(true));
                    level.setBlock(pos, newState, 11);
                    
                    // 通知客户端同步更新
                    level.sendBlockUpdated(pos, state, newState, 3);
                    
                    ActionBarGate.notify(player, Component.translatable(
                            "message.forgeborneodyssey.firepit.add_fuel",
                            firePitBE.getFuelTime() / 20, FirePitBlockEntity.MAX_FUEL_TIME / 20));
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            
            // 如果不是客户端，处理物品放置逻辑
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }

            // 检查是否有燃料，只有有燃料时才能放置物品
            boolean hasFuel = state.getValue(HAS_FUEL);
            
            // 如果手中没有物品且火塘为空，尝试徒手放入（会被烫伤）
            if (heldItem.isEmpty() && firePitBE.getStoredItem().isEmpty()) {
                // 蹲下空手：把塘里攒着的金银碎料倒出来
                if (player.isShiftKeyDown()
                        && (firePitBE.goldGramG() > 0 || firePitBE.silverGramG() > 0)) {
                    List<ItemStack> dregs = firePitBE.takePreciousStacks();
                    for (ItemStack dreg : dregs) {
                        if (!player.getInventory().add(dreg)) {
                            player.drop(dreg, false);
                        }
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 1.2f);
                    level.sendBlockUpdated(pos, state, state, 3);
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.precious_taken", dregs.size()));
                    return InteractionResult.CONSUME;
                }
                if (!hasFuel) {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.no_fuel_cannot_place"));
                    return InteractionResult.FAIL;
                }
                
                boolean isLit = state.getValue(LIT);
                
                if (isLit) {
                    player.hurt(level.damageSources().inFire(), 1.0F);
                    player.setSecondsOnFire(3);
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.place_item_hot"));
                } else {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.cannot_place_by_hand"));
                }
                return InteractionResult.FAIL;
            }
            // 如果手中有物品且火塘为空，尝试放置物品
            else if (!heldItem.isEmpty() && firePitBE.getStoredItem().isEmpty()) {
                // 空状态不能放置物品，只能填充燃料
                if (!hasFuel) {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.no_fuel_cannot_place"));
                    return InteractionResult.FAIL;
                }
                
                // 木钳不能用于放置物品到火塘
                if (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(heldItem)) {
                    return InteractionResult.PASS;
                }
                
                // 弓钻需要蓄力，不在这里处理
                if (heldItem.getItem() == com.lwx.forgeborneodyssey.core.registration.ModItems.FIRE_DRILL.get()) {
                    return InteractionResult.PASS;
                }

                // 金银碎片：不进熔炼炉，丢进塘里按克攒着，攒够一块坯料就化。
                // 碎渣太小，不占塘里那个位置、不磨钳子，也不用探手进去——所以放在烫伤判定之前。
                if (FirePitBlockEntity.isPreciousFragment(heldItem)) {
                    boolean isGold = heldItem.is(ModItems.GOLD_FRAGMENT.get());
                    if (!firePitBE.addPreciousFragment(heldItem)) {
                        ActionBarGate.notify(player,
                                Component.translatable("message.forgeborneodyssey.firepit.precious_full"));
                        return InteractionResult.FAIL;
                    }
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.SAND_PLACE,
                            SoundSource.BLOCKS, 0.4f, 1.5f);
                    if (!player.isCreative()) {
                        heldItem.shrink(1);
                    }
                    int grams = isGold ? firePitBE.goldGramG() : firePitBE.silverGramG();
                    ActionBarGate.notify(player, Component.translatable(
                            isGold ? "message.forgeborneodyssey.firepit.precious_gold"
                                   : "message.forgeborneodyssey.firepit.precious_silver",
                            grams, FirePitBlockEntity.PRECIOUS_BILLET_G));
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.blockEntityChanged(pos);
                    return InteractionResult.CONSUME;
                }
                
                // 检查玩家是否持有木钳（主手或副手）- 用于消耗耐久
                ItemStack mainHandItem = player.getMainHandItem();
                ItemStack offHandItem = player.getOffhandItem();
                boolean hasTongsInMainHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(mainHandItem);
                boolean hasTongsInOffHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(offHandItem);
                boolean hasTongs = hasTongsInMainHand || hasTongsInOffHand;
                
                // 检查火塘是否正在燃烧
                boolean isLit = state.getValue(LIT);
                
                // 点燃状态下放置物品，如果没有木钳会被烫伤
                if (isLit && !hasTongs) {
                    player.hurt(level.damageSources().inFire(), 1.0F);
                    player.setSecondsOnFire(3);
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.place_item_hot"));
                }
                
                if (firePitBE.canPlaceItem(heldItem)) {
                    ItemStack placedItem = heldItem.copy();
                    placedItem.setCount(1);
                    firePitBE.setStoredItem(placedItem);

                    // 播放放置物品的音效 - 使用物品放置声音
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, 
                        SoundSource.BLOCKS, 0.6f, 1.0f);
                    if (!player.isCreative()) {
                        heldItem.shrink(1);
                    }
                    
                    // 如果有木钳，消耗耐久度并设置使用状态
                    if (hasTongs) {
                        ItemStack tongsStack = hasTongsInMainHand ? mainHandItem : offHandItem;
                        InteractionHand tongsHand = hasTongsInMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                        tongsStack.hurtAndBreak(1, player, (p) -> {
                            p.broadcastBreakEvent(tongsHand);
                        });
                        // 设置木钳使用状态，贴图变化 1 秒
                        com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem tongsItem = 
                            (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem) tongsStack.getItem();
                        tongsItem.setUsing(tongsStack, true);
                    }

                    // 通知客户端更新方块实体
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.blockEntityChanged(pos);

                    // 空手被烫时上面已经报了「太烫」，这里不再补一句「已放好」——
                    // 同一条 actionbar 一秒内收两条，玩家只会看见后一条，等于把警告吃掉。
                    if (!isLit || hasTongs) {
                        ActionBarGate.notify(player,
                                Component.translatable("message.forgeborneodyssey.firepit.place_item"));
                    }
                    return InteractionResult.CONSUME;
                } else {
                    // 物品不符合放置条件
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.invalid_item"));
                    return InteractionResult.FAIL;
                }
            }
            // 如果火塘有物品且手中为空，取出物品
            else if (heldItem.isEmpty() && !firePitBE.getStoredItem().isEmpty()) {
                // 检查火塘是否正在燃烧
                boolean isLit = state.getValue(LIT);
                
                // 检查玩家是否持有木钳（主手或副手）
                ItemStack mainHandItem = player.getMainHandItem();
                ItemStack offHandItem = player.getOffhandItem();
                boolean hasTongsInMainHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(mainHandItem);
                boolean hasTongsInOffHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(offHandItem);
                boolean hasTongs = hasTongsInMainHand || hasTongsInOffHand;
                
                // 检查是否是软化铜
                ItemStack storedItem = firePitBE.getStoredItem();
                boolean isSoftCopper = storedItem.getItem() == com.lwx.forgeborneodyssey.core.registration.ModItems.SOFT_COPPER_BILLET.get();
                
                // 如果有木钳，不会烫伤，直接取出物品到背包
                if (hasTongs) {
                    // 将物品放入玩家背包
                    ItemStack itemToGive = firePitBE.getStoredItem().copy();
                    player.getInventory().placeItemBackInInventory(itemToGive);
                    firePitBE.setStoredItem(ItemStack.EMPTY);
                    
                    // 消耗木钳耐久度并设置使用状态
                    ItemStack tongsStack = hasTongsInMainHand ? mainHandItem : offHandItem;
                    InteractionHand tongsHand = hasTongsInMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    tongsStack.hurtAndBreak(1, player, (p) -> {
                        p.broadcastBreakEvent(tongsHand);
                    });
                    
                    // 设置木钳使用状态，贴图变化 1 秒
                    com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem tongsItem = 
                        (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem) tongsStack.getItem();
                    tongsItem.setUsing(tongsStack, true);
                    
                    // 播放取出物品的音效 - 使用物品移除声音
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM, 
                        SoundSource.BLOCKS, 0.6f, 1.0f);
                    
                    // 通知客户端更新
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.blockEntityChanged(pos);
                    
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.take_item"));
                    return InteractionResult.CONSUME;
                }
                
                // 没有木钳，会烫伤
                if (isLit) {
                    // 烫伤玩家：造成 2 点伤害并让玩家着火 5 秒（100 tick）
                    player.hurt(level.damageSources().inFire(), 2.0F);
                    player.setSecondsOnFire(5);
                    // 显示提示消息
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.take_item_hot"));
                }
                
                ItemStack itemToGive = firePitBE.getStoredItem().copy();
                player.setItemInHand(hand, itemToGive);
                firePitBE.setStoredItem(ItemStack.EMPTY);

                // 播放取出物品的音效 - 使用物品移除声音
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM, 
                    SoundSource.BLOCKS, 0.6f, 1.0f);

                // 通知客户端更新
                level.sendBlockUpdated(pos, state, state, 3);
                level.blockEntityChanged(pos);

                if (!isLit) {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.take_item"));
                }
                return InteractionResult.CONSUME;
            }
            // 如果手中有物品但火塘已满，交换物品
            else if (!heldItem.isEmpty() && !firePitBE.getStoredItem().isEmpty()) {
                // 空状态不能交换物品
                if (!hasFuel) {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.no_fuel_cannot_place"));
                    return InteractionResult.FAIL;
                }
                
                // 弓钻需要蓄力，不在这里处理
                if (heldItem.getItem() == com.lwx.forgeborneodyssey.core.registration.ModItems.FIRE_DRILL.get()) {
                    return InteractionResult.PASS;
                }
                
                // 检查玩家是否持有木钳（主手或副手）- 用于消耗耐久
                ItemStack mainHandItem = player.getMainHandItem();
                ItemStack offHandItem = player.getOffhandItem();
                boolean hasTongsInMainHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(mainHandItem);
                boolean hasTongsInOffHand = com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(offHandItem);
                boolean hasTongs = hasTongsInMainHand || hasTongsInOffHand;

                // 如果主手持有木钳，执行取出物品逻辑（与空手+木钳相同）
                if (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(heldItem)) {
                    ItemStack itemToGive = firePitBE.getStoredItem().copy();
                    player.getInventory().placeItemBackInInventory(itemToGive);
                    firePitBE.setStoredItem(ItemStack.EMPTY);

                    ItemStack tongsStack = heldItem;
                    InteractionHand tongsHand = hand;
                    tongsStack.hurtAndBreak(1, player, (p) -> {
                        p.broadcastBreakEvent(tongsHand);
                    });
                    com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem tongsItem =
                        (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem) tongsStack.getItem();
                    tongsItem.setUsing(tongsStack, true);

                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM,
                        SoundSource.BLOCKS, 0.6f, 1.0f);
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.blockEntityChanged(pos);

                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.take_item"));
                    return InteractionResult.CONSUME;
                }

                // 检查火塘是否正在燃烧
                boolean isLit = state.getValue(LIT);
                
                // 点燃状态下交换物品，如果没有木钳会被烫伤
                if (isLit && !hasTongs) {
                    player.hurt(level.damageSources().inFire(), 1.0F);
                    player.setSecondsOnFire(3);
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.firepit.place_item_hot"));
                }
                
                if (firePitBE.canPlaceItem(heldItem)) {
                    ItemStack temp = firePitBE.getStoredItem();
                    ItemStack newItem = heldItem.copy();
                    newItem.setCount(1);

                    firePitBE.setStoredItem(newItem);

                    if (!player.isCreative()) {
                        heldItem.shrink(1);
                    }
                    
                    // 如果有木钳，消耗耐久度并设置使用状态
                    if (hasTongs) {
                        ItemStack tongsStack = hasTongsInMainHand ? mainHandItem : offHandItem;
                        InteractionHand tongsHand = hasTongsInMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                        tongsStack.hurtAndBreak(1, player, (p) -> {
                            p.broadcastBreakEvent(tongsHand);
                        });
                        // 设置木钳使用状态，贴图变化 1 秒
                        com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem tongsItem = 
                            (com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem) tongsStack.getItem();
                        tongsItem.setUsing(tongsStack, true);
                    }
                    
                    player.getInventory().placeItemBackInInventory(temp);

                    // 播放交换物品的音效 - 使用物品移除和放置声音
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM, 
                        SoundSource.BLOCKS, 0.5f, 1.0f);
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, 
                        SoundSource.BLOCKS, 0.5f, 1.1f);

                    // 通知客户端更新
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.blockEntityChanged(pos);

                    // 同上：空手换物已经报了烫伤警告，就别再盖一句「已交换」。
                    if (!isLit || hasTongs) {
                        ActionBarGate.notify(player,
                                Component.translatable("message.forgeborneodyssey.firepit.swap_item"));
                    }
                    return InteractionResult.CONSUME;
                }
            }
        }
        
        return InteractionResult.PASS;
    }

    /**
     * 陶鬲与火塘的交互：
     * 拿着陶鬲右键 -> 架进火塘；架着陶鬲时拿能煮的生食右键 -> 放进鬲里；
     * 空手右键 -> 取出一份;潜行空手右键 -> 先取空内容，内容空了再把陶鬲取下收走。
     * 与该交互无关时返回 null，让调用方继续走普通火塘逻辑。
     */
    @Nullable
    private static InteractionResult handleLiInteraction(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack heldItem, FirePitBlockEntity pit) {
        boolean holdsLi = heldItem.getItem() instanceof net.minecraft.world.item.BlockItem bi
                && bi.getBlock() instanceof PotteryVesselBlock vessel && vessel.getKind() == PotteryVesselBlock.VesselKind.LI;

        // 1) 手里拿着陶鬲
        if (holdsLi) {
            if (pit.hasLi()) {
                if (!level.isClientSide) {
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.firepit.li_already"));
                }
                return InteractionResult.FAIL;
            }
            if (!pit.getStoredItem().isEmpty()) {
                if (!level.isClientSide) {
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.firepit.li_busy"));
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                pit.attachLi();
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6F, 1.05F);
                if (!player.getAbilities().instabuild) {
                    heldItem.shrink(1);
                    player.setItemInHand(hand, heldItem);
                }
                ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.firepit.li_set"));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 下面只处理「火塘里已经架着陶鬲」的情况
        if (!pit.hasLi()) {
            return null;
        }

        // 2) 手里拿着能煮的东西 -> 放进陶鬲
        boolean canCook = com.lwx.forgeborneodyssey.core.FoodCookingRecipes.canBeCooked(heldItem)
                && !com.lwx.forgeborneodyssey.core.FoodCookingRecipes.getCookedResult(heldItem).isEmpty();
        if (canCook) {
            if (!pit.liHasRoomFor(heldItem)) {
                if (!level.isClientSide) {
                    boolean full = ItemStack.isSameItemSameTags(pit.getLiContents(), heldItem);
                    ActionBarGate.notify(player, Component.translatable(full
                            ? "message.forgeborneodyssey.firepit.li_contents_full"
                            : "message.forgeborneodyssey.firepit.li_occupied",
                            pit.getLiContents().getCount(), pit.getLiContents().getMaxStackSize()));
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                pit.liInsertOne(heldItem);
                if (!player.getAbilities().instabuild) {
                    heldItem.shrink(1);
                    player.setItemInHand(hand, heldItem);
                }
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3) 空手：潜行全取（内容空则连同陶鬲一起收走），否则取一份
        if (heldItem.isEmpty()) {
            if (player.isShiftKeyDown()) {
                if (!level.isClientSide) {
                    ItemStack inLi = pit.getLiContents();
                    if (!inLi.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(inLi.copy());
                        pit.liTakeAll();
                        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
                    } else {
                        if (!player.isCreative()) {
                            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.POTTERY_LI.get()));
                        }
                        pit.detachLi();
                        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.55F, 1.1F);
                    }
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            ItemStack inLi = pit.getLiContents();
            if (!inLi.isEmpty()) {
                if (!level.isClientSide) {
                    ItemStack one = pit.liTakeOne();
                    player.getInventory().placeItemBackInInventory(one);
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return null; // 陶鬲空着又没潜行：交给下面的普通火塘逻辑
        }

        return null;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof FirePitBlockEntity firePitBE) {
                // 掉落存储的物品
                if (!firePitBE.getStoredItem().isEmpty()) {
                    net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), firePitBE.getStoredItem());
                }
                // 塘里攒着的金银碎料也得倒出来
                for (ItemStack dreg : firePitBE.takePreciousStacks()) {
                    net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), dreg);
                }
                // 架在塘里的陶鬲和里面的食物也要掉出来，别跟着火塘一起没了
                if (firePitBE.hasLi()) {
                    net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            new ItemStack(ModItems.POTTERY_LI.get()));
                    if (!firePitBE.getLiContents().isEmpty()) {
                        net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                firePitBE.getLiContents().copy());
                    }
                }
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}