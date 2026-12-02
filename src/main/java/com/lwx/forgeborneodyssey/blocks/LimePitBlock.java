package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

import java.util.Optional;

/**
 * 浸灰池：石砌的一口浅坑。倒水、撒生石灰、把刮净的生皮泡进去，
 * 泡够一阵毛根就松了，捞出来是「浸灰皮」，再上晾晒架阴干。
 * <p>
 * stage 0 干池 → 1 清水 → 2 石灰水 → 3 水里泡着皮；石灰水里加砂则到 4（灰浆池），等着拌骨料。
 */
public class LimePitBlock extends BaseEntityBlock {

    public static final int STAGE_DRY = 0;
    public static final int STAGE_WATER = 1;
    public static final int STAGE_LIME = 2;
    public static final int STAGE_SOAKING = 3;
    /** 石灰水里掺了砂，成了一池灰浆，等着拌骨料砌活。 */
    public static final int STAGE_MORTAR = 4;

    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);

    /** 一池得倒满一整罐水，半池石灰水泡不动皮。 */
    public static final int WATER_NEEDED = 1000;

    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 6.0D, 16.0D);

    public LimePitBlock() {
        super(Properties.of()
                .mapColor(MapColor.STONE)
                .strength(1.2F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .isViewBlocking((s, l, p) -> false));
        registerDefaultState(stateDefinition.any().setValue(STAGE, STAGE_DRY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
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
        return new LimePitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.LIME_PIT_BLOCK_ENTITY.get(), LimePitBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof LimePitBlockEntity pit)) return InteractionResult.PASS;

        ItemStack held = player.getItemInHand(hand);
        int stage = state.getValue(STAGE);

        if (stage == STAGE_LIME || stage == STAGE_MORTAR) {
            InteractionResult mortared = useMortar(level, pos, state, player, held, pit, stage);
            if (mortared != null) {
                return mortared;
            }
        }

        switch (stage) {
            case STAGE_DRY -> {
                int poured = pourWater(player, hand, pit);
                if (poured > 0) {
                    playSound(level, pos, SoundEvents.BUCKET_EMPTY, 0.8F, 1.0F);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.SPLASH,
                                pos.getX() + 0.5D, pos.getY() + 0.4D, pos.getZ() + 0.5D,
                                14, 0.3D, 0.05D, 0.3D, 0.02D);
                    }
                    if (pit.water() >= WATER_NEEDED) {
                        setStage(level, pos, state, STAGE_WATER);
                        say(player, "filled");
                    } else {
                        say(player, "water_added", poured, pit.water(), WATER_NEEDED, pit.waterNeeded());
                    }
                    return InteractionResult.CONSUME;
                }
                reportWaterHeld(player, pit);
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_WATER -> {
                // 蹲下拿生石灰右键：舀一瓢水浇上去，当场消解成熟石灰（水掉一份）
                if (held.is(ModItems.QUICKLIME.get()) && player.isShiftKeyDown()) {
                    if (pit.water() < TanneryVatBlock.WATER_PER_LEVEL) {
                        say(player, "water_only");
                        return InteractionResult.sidedSuccess(false);
                    }
                    pit.addWater(-TanneryVatBlock.WATER_PER_LEVEL);
                    if (!player.isCreative()) held.shrink(1);
                    give(player, level, pos, new ItemStack(ModItems.SLAKED_LIME.get()));
                    playSound(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.8F);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CLOUD,
                                pos.getX() + 0.5D, pos.getY() + 0.45D, pos.getZ() + 0.5D,
                                10, 0.3D, 0.1D, 0.3D, 0.02D);
                    }
                    say(player, "slaked_lime");
                    return InteractionResult.CONSUME;
                }
                if (held.is(ModItems.QUICKLIME.get())) {
                    if (!player.isCreative()) held.shrink(1);
                    setStage(level, pos, state, STAGE_LIME);
                    playSound(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.7F);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CLOUD,
                                pos.getX() + 0.5D, pos.getY() + 0.45D, pos.getZ() + 0.5D,
                                10, 0.3D, 0.1D, 0.3D, 0.02D);
                    }
                    say(player, "lime_added");
                    return InteractionResult.CONSUME;
                }
                if (held.is(ModItems.SCRAPED_HIDE.get())) {
                    say(player, "need_lime");
                    return InteractionResult.sidedSuccess(false);
                }
                say(player, "water_only");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_LIME -> {
                if (held.is(ModItems.SCRAPED_HIDE.get())) {
                    if (!player.isCreative()) held.shrink(1);
                    pit.startSoak();
                    setStage(level, pos, state, STAGE_SOAKING);
                    playSound(level, pos, SoundEvents.BUCKET_EMPTY, 0.7F, 0.8F);
                    say(player, "hide_in");
                    return InteractionResult.CONSUME;
                }
                if (held.is(ModItems.RAWHIDE.get())) {
                    say(player, "need_scrape");
                    return InteractionResult.sidedSuccess(false);
                }
                if (isRubble(held)) {
                    say(player, "mortar_first");
                    return InteractionResult.sidedSuccess(false);
                }
                say(player, "lime_ready");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_SOAKING -> {
                if (!held.isEmpty()) {
                    say(player, "soaking_hands_full");
                    return InteractionResult.sidedSuccess(false);
                }
                if (!pit.isReady()) {
                    int left = (LimePitBlockEntity.SOAK_TICKS - pit.soakTicks()) / 20;
                    say(player, "soaking", Math.max(1, left));
                    return InteractionResult.sidedSuccess(false);
                }
                if (!player.isCreative()) give(player, level, pos, new ItemStack(ModItems.LIMED_HIDE.get()));
                pit.clearSoak();
                // 石灰水留着，还能接着泡下一张
                setStage(level, pos, state, STAGE_LIME);
                playSound(level, pos, SoundEvents.ARMOR_EQUIP_LEATHER, 0.8F, 0.9F);
                say(player, "hide_out");
                return InteractionResult.CONSUME;
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
    }

    /**
     * 灰池的拌浆与砌筑。
     *
     * <p>石灰水里掺砂就成灰浆，一份熟石灰配一份砂，池子记份数；灰浆再拌骨料才成料石。
     * 石灰本身不晚，仰韶大地湾那种料石地面就是烧石灰掺石子拍出来的，所以这里只做
     * 「浆 + 骨料 → 拍实的料石」，砌砖砌石砖那种用了砂浆的砌法留给后世，不在这儿做。</p>
     *
     * @return null 表示这一手不该由这里接（照旧往下走泡皮那几条分支）
     */
    /**
     * 碎石类：挖石头掉的那些「XX碎片」，注册名都以 _rubble 收尾。
     * 石灰岩碎片另有去处（糊成石灰岩），这里也认它。
     */
    private static boolean isRubble(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.getNamespace().equals("forgeborneodyssey") && id.getPath().endsWith("_rubble");
    }
    private static InteractionResult useMortar(Level level, BlockPos pos, BlockState state, Player player,
                                               ItemStack held, LimePitBlockEntity pit, int stage) {
        // 掺砂：石灰水变灰浆 / 灰浆再加一份
        if (held.is(ModItems.SAND_CHUNK.get())) {
            if (stage == STAGE_LIME && pit.mortar() <= 0) {
                if (!player.isCreative()) held.shrink(1);
                pit.addMortar(1);
                setStage(level, pos, state, STAGE_MORTAR);
                playSound(level, pos, SoundEvents.SAND_PLACE, 0.7F, 0.8F);
                say(player, "mortar_start", pit.mortar(), LimePitBlockEntity.MAX_MORTAR);
                return InteractionResult.CONSUME;
            }
            if (pit.addMortar(1) > 0) {
                if (!player.isCreative()) held.shrink(1);
                playSound(level, pos, SoundEvents.SAND_PLACE, 0.6F, 0.9F);
                say(player, "mortar_add", pit.mortar(), LimePitBlockEntity.MAX_MORTAR);
                return InteractionResult.CONSUME;
            }
            say(player, "mortar_full", LimePitBlockEntity.MAX_MORTAR);
            return InteractionResult.sidedSuccess(false);
        }

        if (stage != STAGE_MORTAR) {
            return null;
        }

        // 骨料砌料石：一份浆拌一批骨料
        if (isRubble(held) && held.getCount() >= 4) {
            if (pit.mortar() < 1) {
                say(player, "mortar_empty");
                return InteractionResult.sidedSuccess(false);
            }
            pit.addMortar(-1);
            if (!player.isCreative()) held.shrink(4);
            give(player, level, pos, new ItemStack(ModBlocks.LIME_CONCRETE.get(), 8));
            playSound(level, pos, SoundEvents.STONE_PLACE, 0.8F, 0.9F);
            say(player, "cast_concrete", pit.mortar());
            return InteractionResult.CONSUME;
        }
        if (held.is(ModItems.LIMESTONE_RUBBLE.get()) && held.getCount() >= 9) {
            if (pit.mortar() < 2) {
                say(player, "mortar_need_two", pit.mortar());
                return InteractionResult.sidedSuccess(false);
            }
            pit.addMortar(-2);
            if (!player.isCreative()) held.shrink(9);
            Item limestoneBlock = net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getValue(new net.minecraft.resources.ResourceLocation("forgeborneodyssey", "geo_limestone"));
            if (limestoneBlock != null) {
                give(player, level, pos, new ItemStack(limestoneBlock, 1));
            }
            playSound(level, pos, SoundEvents.STONE_PLACE, 0.8F, 0.8F);
            say(player, "cast_limestone", pit.mortar());
            return InteractionResult.CONSUME;
        }

        if (held.isEmpty()) {
            say(player, "mortar_left", pit.mortar(), LimePitBlockEntity.MAX_MORTAR);
            return InteractionResult.sidedSuccess(false);
        }

        if (isRubble(held)) {
            say(player, "cast_need_four");
            return InteractionResult.sidedSuccess(false);
        }
        say(player, "mortar_wrong");
        return InteractionResult.sidedSuccess(false);
    }
    /**
     * 往池里倒水：水桶、陶水罐（1000）一次注满；皮水袋只有 250，得倒四次。
     *
     * <p>返回到底倒进去多少毫桶，0 表示这一下没倒进水（手上容器是空的）。
     */
    private static int pourWater(Player player, InteractionHand hand, LimePitBlockEntity pit) {
        if (pit.waterNeeded() <= 0) return 0;

        ItemStack held = player.getItemInHand(hand);

        if (held.is(Items.WATER_BUCKET)) {
            int poured = pit.addWater(pit.waterNeeded());
            if (!player.isCreative()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            return poured;
        }

        Optional<IFluidHandlerItem> optional = held.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
        if (optional.isEmpty()) return 0;

        IFluidHandlerItem handler = optional.get();
        FluidStack drained = handler.drain(new FluidStack(Fluids.WATER, pit.waterNeeded()),
                IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || !drained.getFluid().isSame(Fluids.WATER)) return 0;

        player.setItemInHand(hand, handler.getContainer());
        return pit.addWater(drained.getAmount());
    }

    /** 水不够一池时给一句明白账：池里有多少、还差多少，别只说一句「池子是干的」。 */
    private static void reportWaterHeld(Player player, LimePitBlockEntity pit) {
        if (pit.water() > 0) {
            say(player, "not_full", pit.water(), WATER_NEEDED, pit.waterNeeded());
        } else {
            say(player, "dry");
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        // 泡着的皮不能因为池子被炸/被顶掉就消失
        if (!state.is(newState.getBlock()) && state.getValue(STAGE) == STAGE_SOAKING) {
            BlockEntity entity = level.getBlockEntity(pos);
            // 泡够了的给浸灰皮，没泡够的把净皮还回去
            boolean ready = entity instanceof LimePitBlockEntity pit && pit.isReady();
            Block.popResource(level, pos, new ItemStack(ready
                    ? ModItems.LIMED_HIDE.get()
                    : ModItems.SCRAPED_HIDE.get()));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** 泡过灰水再晾干的皮，要比直接晒干的生皮多一道记号，绷皮架认这个。 */
    public static final String LIME_SOAKED_TAG = "LimeSoaked";

    public static boolean isDriedFromLime(ItemStack stack) {
        return stack.is(ModItems.DRIED_HIDE.get())
                && stack.getTag() != null
                && stack.getTag().getBoolean(LIME_SOAKED_TAG);
    }

    public static ItemStack driedFromLime() {
        ItemStack stack = new ItemStack(ModItems.DRIED_HIDE.get());
        stack.getOrCreateTag().putBoolean(LIME_SOAKED_TAG, true);
        return stack;
    }

    /** 浸灰皮晾出来的干皮打上记号；生皮直接晒的干皮不打，两条路障分开。 */
    public static void markDriedFromLime(ItemStack stack) {
        if (stack.is(ModItems.DRIED_HIDE.get())) {
            stack.getOrCreateTag().putBoolean(LIME_SOAKED_TAG, true);
        }
    }

    private static void setStage(Level level, BlockPos pos, BlockState state, int stage) {
        level.setBlock(pos, state.setValue(STAGE, stage), 3);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) entity.setChanged();
    }

    private static void playSound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound,
                                  float volume, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private static void give(Player player, Level level, BlockPos pos, ItemStack stack) {
        if (!player.addItem(stack)) {
            Block.popResource(level, pos, stack);
        }
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.lime_pit." + key, args), true);
    }
}
