package com.lwx.forgeborneodyssey.blocks;

import java.util.ArrayList;
import java.util.List;

import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.GrayCrucibleItem;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 夏代城外的竖炉：一头从炉口丢矿料和木炭，一头从鼓风口吹风，铜液积在炉缸里。
 * <p>
 * 跟 M2 的熔炼炉分工不同：熔炼炉是"一炉一埚"的精炼炉，要熔剂、要配锡、要撇渣；
 * 竖炉是作坊里连着火的那口大炉子：孔雀石一类氧化矿进缸就直接还原；
 * 焙砂是焙烧过的精矿，品位高但要更猛的火；生硫化矿进缸先造锍，出的是冰铜，
 * 得趁热压着皮囊往里吹风、把它吹透了才是铜。出了铜就拿坩埚从金门接走。
 * <p>
 * 温度不报数字：火色、烟、炉壁烫不烫手，玩家自己判断。
 */
public class XiaFurnaceBlockEntity extends BlockEntity implements GeoBlockEntity {

    /** 一勺浇勺能撇出几块渣。 */
    private static final int SLAG_PER_SKIM = 3;

    /** 炉口能丢进去几块木炭、几份料。 */
    public static final int MAX_CHARCOAL = 6;
    public static final int MAX_ORE = 6;

    /** 炉缸的容量就是坩埚的容量：一埚铜水正好接满。 */
    public static final int CAPACITY = GrayCrucibleItem.CAPACITY;

    private static final int NATURAL_TEMPERATURE = 20;
    private static final int MAX_TEMPERATURE = 1400;
    /** 一块木炭能烧多久：与全模组同一本账（FuelTimes）。 */
    private static final int CHARCOAL_TICKS = FuelTimes.CHARCOAL;
    /** 炉缸里的铜要化开、要流得动，得比熔点再高一点。 */
    public static final int SMELT_TEMPERATURE = 1120;
    /** 孔雀石一类氧化矿：不用焙烧，火到 1080 就能直接还原。 */
    private static final int SMELT_OXIDE = 1080;
    /** 生硫化矿：进炉不是还原，是先造锍，出来的是冰铜。 */
    private static final int SMELT_SULFIDE = 1250;
    /** 冰铜吹炼：得压着皮囊往缸里吹风，炉温还得再高一档。 */
    private static final int CONVERT_TEMPERATURE = 1300;
    /** 一份料在炉缸里跑完一整趟要多久（5 秒）。 */
    private static final int SMELT_TICKS = 100;
    /** 冰铜吹透一份要多久（8 秒）。 */
    private static final int CONVERT_TICKS = 160;

    private static final RawAnimation SMOKE = RawAnimation.begin().thenLoop("animation.xia_furnace.smoke");
    /** 压皮囊那一下：1.6 秒的压缩回弹，播完就停在原姿。 */
    private static final RawAnimation PUMP = RawAnimation.begin().thenPlay("animation.xia_furnace.bellows");

    /** 金门出铜：2 秒，三股铜液往下淌。 */
    private static final RawAnimation POUR = RawAnimation.begin().thenPlay("animation.xia_furnace.pour");
    /** 坩埚摆在金门口接铜时循环播放的那一股水。 */
    private static final RawAnimation POT_POUR = RawAnimation.begin().thenLoop("animation.xia_furnace.pour");
    /** 流槽排渣：1.8 秒，渣块顺沟往下滑。 */
    private static final RawAnimation SLAG = RawAnimation.begin().thenPlay("animation.xia_furnace.slag");
    /** 投料：1.4 秒，木炭/矿石从唇沿落到缸里。 */
    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlay("animation.xia_furnace.charge");
    /** 鼓风：0.6 秒，风口喷出一股气。 */
    private static final RawAnimation PUFF = RawAnimation.begin().thenPlay("animation.xia_furnace.puff");
    /** 压一次皮囊抬一档风，四十刻内炉温能多顶两百（约 1 秒起效、2 秒回落）。 */
    private static final int PUMP_TICKS = 40;
    private static final int PUMP_HEAT = 200;

    /** 皮囊回弹动画本身 1.6 秒 = 32 刻：这一段里再按不算数，一次一口气。 */
    private static final int PUMP_ANIM_TICKS = 32;

    /** 只要烧着就逐刻续满这个值，所以点着火就一直冒；熄火后再拿它当尾烟慢慢散。 */
    private static final int SMOKE_TICKS = 200;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    /** 炉缸里的铜液：只认铜，青铜/锡铅那套归熔炼炉。 */
    private final FluidTank molten = new FluidTank(CAPACITY);

    private int charcoalCount;
    /** 炉膛里的料：一份一栈，按品类决定进缸后走哪条路。 */
    private final List<ItemStack> charge = new ArrayList<>();
    /** 炉缸底沉着的冰铜：硫化矿造锍的产物，吹透了才是铜。 */
    private int matte;
    private int convertTicks;
    /** 浮在铜液面上的渣，撇一次出一把。 */
    private int slag;
    private int temperature = NATURAL_TEMPERATURE;
    /** 当前这块炭还剩多少刻。 */
    private int burnTicks;
    /** 炉内那几块燃料各自能烧多久——按最近推进来的那种算。 */
    private int fuelBurnTicks = CHARCOAL_TICKS;
    private int smeltTicks;
    // （陶吹管已缝进皮囊，不再单独记录 blowpipe 状态）
    private boolean lit;
    /** 建造动画还剩多少刻。 */
    private int buildTicks;

    /**
     * 建造动画的配音：每 6 刻一记砌砖声，每 18 刻抹一下泥。
     * 285 块砖不可能一块一声（太吵），按节奏铺一层就够了。
     */
    private void buildPhaseSounds(Level level, BlockPos pos) {
        int elapsed = BUILD_TICKS - buildTicks;
        if (elapsed <= 0) {
            return;
        }
        if (elapsed % 6 == 0) {
            // 越往上砌声音越亮一点，听着像手抬高了
            float pitch = 0.88F + 0.22F * (elapsed / (float) BUILD_TICKS)
                    + level.getRandom().nextFloat() * 0.08F;
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5F, pitch);
        }
        if (elapsed % 18 == 0) {
            level.playSound(null, pos, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.32F, 0.95F);
        }
    }

    /** 刚建好：启动一次建造动画。 */
    public void startBuild() {
        this.buildTicks = BUILD_TICKS;
        if (this.level != null && !this.level.isClientSide) {
            BlockState now = this.level.getBlockState(this.worldPosition);
            if (now.getBlock() instanceof XiaFurnaceBlock && !now.getValue(XiaFurnaceBlock.BUILDING)) {
                this.level.setBlock(this.worldPosition, now.setValue(XiaFurnaceBlock.BUILDING, true), 3);
            }
        }
        this.setChanged();
    }

    /** 烟还剩多少刻；归零后 SMOKING 落回 false，烟骨头直接不渲染。 */
    private int smokeTicks;
    /** 鼓风口上装了带管鼓风皮囊没有（跟 blockstate 同步）。 */
    private boolean bellows;
    /** 刚压过皮囊还剩多少刻有效风。 */
    private int pumpTicks;
    /** 皮囊刚装上还没试过风：头一压只是沿缝探漏，不顶炉温。 */
    private boolean bellowsTested;

    /** 金门口摆着的灰坩埚：摆上就开始接铜水，接满了再捧走。 */
    private boolean potPlaced;
    /** 坩埚里已经接了多少 mB 铜水。 */
    private int potFillMb;
    /** 坩埚接满了（或炉缸里已经没铜水了），等着玩家捧走。 */
    private boolean potFull;
    /** 每 tick 往埚里滴多少 mB：埚容量 1000，3 mB/tick ≈ 17 秒接满，大概每 3 秒才长一层。 */
    private static final int POUR_MB = 3;

    /** 刚建好那一会儿播一次的“一块块垒起来”：4.9 秒的动画 + 一点余量。 */
    private static final RawAnimation BUILD = RawAnimation.begin().thenPlay("animation.xia_furnace.build");
    private static final int BUILD_TICKS = 104;

    public XiaFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.XIA_FURNACE_BLOCK_ENTITY.get(), pos, state);
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 建造动画：刚建好时 BUILDING 为真，从第一帧开始播一次，播完回到静止姿势
        controllers.add(new AnimationController<>(this, "build", 0, state -> {
            if (this.getBlockState().getValue(XiaFurnaceBlock.BUILDING)) {
                return state.setAndContinue(BUILD);
            }
            return software.bernie.geckolib.core.object.PlayState.STOP;
        }));
        controllers.add(new AnimationController<>(this, "smoke", 0, state -> {
            // 炉子只在刚点着那会儿冒烟；冒完 SMOKING 回 false，烟骨头由渲染器直接跳过
            if (this.getBlockState().getValue(XiaFurnaceBlock.SMOKING)) {
                return state.setAndContinue(SMOKE);
            }
            return software.bernie.geckolib.core.object.PlayState.STOP;
        }));
        // 皮囊动画走「触发式」：服务端 triggerAnim 会发包给跟踪区块的客户端，
        // 客户端 BE 的 bellows/pumpTicks 字段不同步，靠它们判断永远播不出来。
        controllers.add(new AnimationController<>(this, "bellows", 0,
                state -> software.bernie.geckolib.core.object.PlayState.STOP)
                .triggerableAnim("pump", PUMP));
        // 点缀效果：火苗随 LIT 循环，其余四个都是「做一下动作就播一次」的一次性动画。
        // 它们的方块都藏在金门 / 风口 / 膛内的暗处，不播时看着就是小块阴影，所以不做同步门控。
        controllers.add(new AnimationController<>(this, "fx", 0,
                state -> software.bernie.geckolib.core.object.PlayState.STOP)
                .triggerableAnim("slag", SLAG)
                .triggerableAnim("charge", CHARGE)
                .triggerableAnim("puff", PUFF));
        // 金门口的坩埚：真在淌水时才循环播淌水动画（POURING 是同步的 blockstate，客户端也看得到）
        controllers.add(new AnimationController<>(this, "pot", 0, state -> {
            if (getBlockState().getValue(XiaFurnaceBlock.POURING)) {
                return state.setAndContinue(POT_POUR);
            }
            return software.bernie.geckolib.core.object.PlayState.STOP;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ---------------------------------------------------------------- 每刻

    public static void tick(Level level, BlockPos pos, BlockState state, XiaFurnaceBlockEntity furnace) {
        if (level.isClientSide) return;
        furnace.serverTick(level, pos, state);
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;

        // 皮囊四格都还在才继续风；缺一格就当没装（玩家敲掉单格、别的模组清理方块等）
        if (bellows) {
            Direction facing = state.getValue(XiaFurnaceBlock.FACING);
            boolean missing = false;
            for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
                if (!level.getBlockState(XiaFurnaceBellowsBlock.bellowsPos(pos, facing, part))
                        .is(ModBlocks.XIA_FURNACE_BELLOWS.get())) {
                    missing = true;
                    break;
                }
            }
            if (missing) {
                bellows = false;
                pumpTicks = 0;
                level.setBlock(pos, state.setValue(XiaFurnaceBlock.BELLOWS, false), 3);
                // 剩下的那几格一并清掉，免得存下一堆装了也不算数的隐形块（不掉物品）
                for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
                    BlockPos cell = XiaFurnaceBellowsBlock.bellowsPos(pos, facing, part);
                    if (level.getBlockState(cell).is(ModBlocks.XIA_FURNACE_BELLOWS.get())) {
                        level.removeBlock(cell, false);
                    }
                }
                changed = true;
            }
        }

        // 拆皮囊时只会把方块实体里的 bellows 清成 false（blockstate 留给这里收尾）：
        // 而上面的自愈分支又要求 bellows 为真才查格，两边一卡，state 就一直停在 true，
        // 模型上的皮囊几何（渲染器按 BELLOWS 属性决定画不画）就会一直开着。
        if (!bellows && state.getValue(XiaFurnaceBlock.BELLOWS)) {
            level.setBlock(pos, state.setValue(XiaFurnaceBlock.BELLOWS, false), 3);
            changed = true;
        }

        // 金门口的坩埚：摆着就一点点往里倒铜水，铜水面一格一格往上长
        if (potPlaced) {
            if (!state.getValue(XiaFurnaceBlock.POT)) {
                level.setBlock(pos, state.setValue(XiaFurnaceBlock.POT, true), 3);
            }
            boolean pouring = false;
            if (!potFull && !molten.isEmpty()) {
                FluidStack pour = molten.getFluid();
                if (temperature >= MoltenMetal.meltingPoint(pour)) {
                    int room = CAPACITY - potFillMb;
                    int amount = Math.min(Math.min(POUR_MB, pour.getAmount()), room);
                    if (amount > 0) {
                        potFillMb += amount;
                        molten.drain(amount, IFluidHandler.FluidAction.EXECUTE);
                        changed = true;
                        pouring = true;
                        if (potFillMb >= CAPACITY) {
                            potFull = true;
                        }
                    }
                }
            }
            BlockState nowState = level.getBlockState(pos);
            if (nowState.getValue(XiaFurnaceBlock.POURING) != pouring) {
                level.setBlock(pos, nowState.setValue(XiaFurnaceBlock.POURING, pouring), 3);
                changed = true;
            }
            // 铜水面：0..6 层，跟着 potFillMb 变
            int lvl = potLevel();
            if (state.getValue(XiaFurnaceBlock.POT_FILL) != lvl) {
                level.setBlock(pos, level.getBlockState(pos).setValue(XiaFurnaceBlock.POT_FILL, lvl), 3);
                changed = true;
            }
        } else if (state.getValue(XiaFurnaceBlock.POT)) {
            level.setBlock(pos, state.setValue(XiaFurnaceBlock.POT, false)
                    .setValue(XiaFurnaceBlock.POT_FILL, 0)
                    .setValue(XiaFurnaceBlock.POURING, false), 3);
        }

        if (pumpTicks > 0) {
            pumpTicks--;
            changed = true;
        }

        // 建造动画：刚建好那几秒为真，播完自己落回去
        if (buildTicks > 0) {
            buildPhaseSounds(level, pos);
            buildTicks--;
            if (buildTicks == 0) {
                BlockState now = level.getBlockState(pos);
                if (now.getValue(XiaFurnaceBlock.BUILDING)) {
                    level.setBlock(pos, now.setValue(XiaFurnaceBlock.BUILDING, false), 3);
                }
                // 收尾：最后一块坐实，比平时重一点、低一点
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.85F, 0.72F);
            }
            changed = true;
        }

        // 冒烟：只要烧着就一直冒下去，熄火后再追一小段收尾
        if (lit) {
            smokeTicks = SMOKE_TICKS;
        } else if (smokeTicks > 0) {
            smokeTicks--;
        }
        boolean wantSmoke = smokeTicks > 0;
        if (state.getValue(XiaFurnaceBlock.SMOKING) != wantSmoke) {
            level.setBlock(pos, state.setValue(XiaFurnaceBlock.SMOKING, wantSmoke), 3);
            changed = true;
        }

        if (lit) {
            // 一块炭烧完自动续下一块；断了炭，火就自己塌下去
            if (burnTicks > 0) {
                burnTicks--;
            } else if (charcoalCount > 0) {
                charcoalCount--;
                burnTicks = fuelBurnTicks;
                changed = true;
            } else {
                // 炭一断火就塌下去：不能等炉子凉到常温才熄，否则火苗和熔炼会多烧十几秒
                setLit(level, pos, state, false);
                tellNearby(level, pos, "message.forgeborneodyssey.xia_furnace.burned_out");
                // 这一 tick 剩下的升温/熔炼全部跳过，免得熄火了还多化一份矿
                setChanged();
                return;
            }

            int target = targetTemperature();
            if (temperature < target) {
                temperature = Math.min(target, temperature + 3);
                changed = true;
            } else if (temperature > target) {
                temperature = Math.max(target, temperature - 4);
                changed = true;
            }

            // 先化最难化的那种料：火到得了才化得动；化不动就轮到吹冰铜
            int cls = chargeClassAt(temperature);
            if (cls >= 0) {
                smeltTicks++;
                if (smeltTicks >= SMELT_TICKS) {
                    smeltTicks = 0;
                    if (smeltOne(level, pos, cls)) changed = true;
                }
            } else {
                smeltTicks = 0;
                if (convertTick(level, pos)) changed = true;
            }
        } else if (temperature > NATURAL_TEMPERATURE && level.getGameTime() % 10 == 0) {
            temperature = Math.max(NATURAL_TEMPERATURE,
                    temperature - Math.max(1, (temperature - NATURAL_TEMPERATURE) / 30));
            changed = true;
        }

        if (changed) setChanged();
    }

    /** 火能顶到的温度：木炭越多、风口吹得越勤，顶得越高。 */
    private int targetTemperature() {
        if (!lit) return NATURAL_TEMPERATURE;
        // 炭断了，火就不再往上顶，自己塌下去
        if (charcoalCount <= 0 && burnTicks <= 0) return NATURAL_TEMPERATURE;
        int target = 850 + charcoalCount * 30;
        // 皮囊自带陶管，装上皮囊就等于风口已经接通了风
        if (bellows) target += 80;
        // 压过皮囊的这两秒风最硬：多顶一档
        if (bellows && pumpTicks > 0) target += PUMP_HEAT;
        return Math.min(MAX_TEMPERATURE, target);
    }

    // ---------------------------------------------------------------- 交互

    public InteractionResult handleUse(Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level.isClientSide;

        // 1. 弓钻点火：交给弓钻自己蓄力（FireDrillItem.releaseUsing 里有本炉的分支），
        //    这里直接点着会把「按住 3 秒」的蓄力动作短路掉
        if (held.is(ModItems.FIRE_DRILL.get())) {
            return InteractionResult.PASS;
        }

        // 2. 带管鼓风皮囊：装到鼓风口上，然后在炉前铺开四格隐形皮囊
        if (held.is(ModItems.BELLOWS_BAG_TUBED.get())) {
            if (!bellows) {
                if (!client) installBellows(level, pos, state, player, held);
                return InteractionResult.sidedSuccess(client);
            }
            if (!client) say(player, "bellows_installed");
            return InteractionResult.sidedSuccess(client);
        }

        // 3. 陶吹管已经缝在皮囊上了，单独再插一根是多余的：只提醒一句，不吞东西
        if (held.is(ModItems.CERAMIC_BLOWPIPE.get())) {
            if (!client) say(player, "blowpipe_not_needed");
            return InteractionResult.sidedSuccess(client);
        }

        // 4. 塞木炭：烧着也能往里添，一块接一块地续
        if (held.is(Items.CHARCOAL)) {
            if (client) return InteractionResult.SUCCESS;
            if (!addCharcoal()) {
                say(player, "charcoal_full", MAX_CHARCOAL);
                return InteractionResult.sidedSuccess(false);
            }
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            say(player, "charcoal_added", charcoalCount, MAX_CHARCOAL);
            return InteractionResult.sidedSuccess(false);
        }

        // 5. 投料：孔雀石、焙砂、生硫化矿都收，竖炉本来就是连着加料的
        int oreCls = oreClass(held);
        if (oreCls >= 0) {
            if (client) return InteractionResult.SUCCESS;
            if (!addOre(held)) {
                say(player, "ore_full", MAX_ORE);
                return InteractionResult.sidedSuccess(false);
            }
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            say(player, oreCls == 0 ? "ore_oxide_added" : oreCls == 1 ? "ore_added" : "ore_sulfide_added",
                    charge.size(), MAX_ORE);
            return InteractionResult.sidedSuccess(false);
        }

        // 6. 灰坩埚堆到金门口：摆上就接，铜水一股一股淌进去，接满了再捧走
        if (held.is(ModItems.GRAY_CRUCIBLE.get())) {
            if (client) return InteractionResult.SUCCESS;
            if (potPlaced) {
                say(player, potFull ? "pot_waiting" : "pot_filling");
                return InteractionResult.sidedSuccess(false);
            }
            if (MoltenMetal.hasMolten(held)) {
                say(player, "crucible_dirty");
                return InteractionResult.sidedSuccess(false);
            }
            if (!player.isCreative()) held.shrink(1);
            placePot(level, pos);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6F, 1.1F);
            say(player, "pot_placed");
            return InteractionResult.sidedSuccess(false);
        }

        // 7. 陶浇勺撇渣：金门口把浮渣刮出来，一次一勺
        if (held.is(ModItems.CERAMIC_LADLE.get())) {
            if (client) return InteractionResult.SUCCESS;
            int taken = skimSlag();
            if (taken <= 0) {
                say(player, "no_slag");
                return InteractionResult.sidedSuccess(false);
            }
            ItemStack slagStack = new ItemStack(ModItems.COPPER_SLAG.get(), taken);
            if (!player.addItem(slagStack)) player.drop(slagStack, false);
            level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6F, 0.8F);
            say(player, "slag_taken", taken);
            return InteractionResult.sidedSuccess(false);
        }

        // 8. 空手：先看坩埚（接满就捧走），再报炉况；蹲下空手才退料
        if (held.isEmpty()) {
            if (client) return InteractionResult.SUCCESS;
            if (potPlaced) {
                if (potFull) {
                    ItemStack filled = potStackWithContents();
                    if (!player.addItem(filled)) player.drop(filled, false);
                    takePot(level, pos);
                    level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 0.7F, 1.1F);
                    say(player, "pot_taken", potFillMb / MoltenMetal.INGOT_MB);
                    return InteractionResult.sidedSuccess(false);
                }
                if (player.isShiftKeyDown()) {
                    // 蹲下空手：把埚连同里面的铜水一起收回来（没淌满也不能倒掉）
                    int mb = potFillMb;
                    ItemStack taken = potStackWithContents();
                    if (!player.addItem(taken)) player.drop(taken, false);
                    takePot(level, pos);
                    level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 0.6F, 1.0F);
                    if (mb > 0) say(player, "pot_taken", mb / MoltenMetal.INGOT_MB);
                    else say(player, "pot_back");
                    return InteractionResult.sidedSuccess(false);
                }
                // 不蹲下就只是报炉况（包括埚里接了多少），不会把埚抱走
                tellStatus(player);
                say(player, "pot_filling", potFillMb / MoltenMetal.INGOT_MB);
                return InteractionResult.sidedSuccess(false);
            }
            if (!lit && player.isShiftKeyDown() && (charcoalCount > 0 || !charge.isEmpty())) {
                for (ItemStack stack : removeAllCharge()) {
                    if (!player.addItem(stack)) player.drop(stack, false);
                }
                say(player, "charge_taken");
                return InteractionResult.sidedSuccess(false);
            }
            tellStatus(player);
            return InteractionResult.sidedSuccess(false);
        }

        return InteractionResult.PASS;
    }

    /** 给玩家发一条竖炉用的提示。 */
    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.xia_furnace." + key, args), true);
    }

    /** 报炉况：料、炭、缸里的铜，再加一句火色。 */
    private void tellStatus(Player player) {
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.xia_furnace.status",
                charge.size(), MAX_ORE, matte, charcoalCount, MAX_CHARCOAL, getMoltenIngots(),
                Component.translatable(heatKey())), false);
        if (!lit) {
            // 没点火也能看到手里装了多少，再提一句怎么收回来
            if (!charge.isEmpty() || charcoalCount > 0) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.xia_furnace.cold_hint"), false);
            }
            return;
        }
        // 缸里有冰铜却吹不动：得火更白 + 压着皮囊吹
        if (matte > 0 && temperature < CONVERT_TEMPERATURE) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.xia_furnace.need_blow_hot"), false);
            return;
        }
        // 有料却化不开：提醒去鼓风，别让玩家对着一炉红火干等
        if (!charge.isEmpty() && temperature < chargeGate()) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.xia_furnace.need_blow"), false);
        }
    }

    /** 炉里最难化的那种料要多少度。 */
    private int chargeGate() {
        int gate = Integer.MAX_VALUE;
        for (ItemStack stack : charge) {
            int cls = oreClass(stack);
            if (cls == 2) gate = Math.min(gate, SMELT_SULFIDE);
            else if (cls == 1) gate = Math.min(gate, SMELT_TEMPERATURE);
            else if (cls == 0) gate = Math.min(gate, SMELT_OXIDE);
        }
        return gate == Integer.MAX_VALUE ? SMELT_TEMPERATURE : gate;
    }

    /** 把皮囊装到鼓风口上：炉子换状态，前方 2×2 格变成隐形可交互的皮囊。 */
    private void installBellows(Level level, BlockPos pos, BlockState state, Player player, ItemStack held) {
        Direction facing = state.getValue(XiaFurnaceBlock.FACING);
        // 四格都得是空的（或可替换的），不然皮囊会嵌进墙里/上半截没地方
        for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
            BlockPos cell = XiaFurnaceBellowsBlock.bellowsPos(pos, facing, part);
            if (!level.getBlockState(cell).canBeReplaced()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.xia_furnace.bellows_blocked"), true);
                return;
            }
        }
        setBellows(true);
        // 新装的皮囊得先压一下试风
        bellowsTested = false;
        level.setBlock(pos, state.setValue(XiaFurnaceBlock.BELLOWS, true), 3);
        BlockState bellowsState = ModBlocks.XIA_FURNACE_BELLOWS.get().defaultBlockState()
                .setValue(XiaFurnaceBellowsBlock.FACING, facing);
        BlockPos bagPos = pos;
        for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
            BlockPos cell = XiaFurnaceBellowsBlock.bellowsPos(pos, facing, part);
            level.setBlock(cell, bellowsState.setValue(XiaFurnaceBellowsBlock.PART, part), 3);
            if (part == XiaFurnaceBellowsBlock.PART_COUNT - 1) {
                bagPos = cell;
            }
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        level.playSound(null, bagPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.9F, 0.85F);
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.xia_furnace.bellows_installed"), true);
    }

    /** 压一下皮囊：放一次压缩回弹，这四十刻里风比平时硬一档。 */
    public void pumpBellows(Level level, BlockPos pos, Player player) {
        if (!bellows) return;
        // 一次一口气：回弹动画还没放完就按不动，否则连点会把动画反复重置回第 0 帧
        if (isPumping()) return;
        // 新皮囊先试风：沿缝抹一圈湿泥、拿湿手探一探，漏不漏气这一下才知道。
        // 试过这一下才算真接上鼓风，之前怎么压都不顶温。
        if (!bellowsTested) {
            bellowsTested = true;
            setChanged();
            triggerAnim("bellows", "pump");
            triggerAnim("fx", "puff");
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.9F, 0.6F);
            if (level instanceof ServerLevel serverLevel) {
                Direction facing = level.getBlockState(pos).getValue(XiaFurnaceBlock.FACING);
                BlockPos bag = XiaFurnaceBellowsBlock.bellowsPos(pos, facing, 2);
                serverLevel.sendParticles(ParticleTypes.CLOUD,
                        bag.getX() + 0.5D, bag.getY() + 0.6D, bag.getZ() + 0.5D,
                        8, 0.3D, 0.2D, 0.3D, 0.01D);
            }
            say(player, "bellows_test");
            return;
        }
        pumpTicks = PUMP_TICKS;
        // 客户端看不到这个字段，动画必须靠 triggerAnim 的网络包发过去
        triggerAnim("bellows", "pump");
        // 风口那一股气单独一条
        triggerAnim("fx", "puff");
        setChanged();
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.9F, 0.8F);
        if (!lit) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.xia_furnace.not_lit"), true);
        }
    }

    /** 皮囊正在回弹（按下后的前 32 刻），这段时间里不吃新的按压。 */
    public boolean isPumping() {
        return pumpTicks > PUMP_TICKS - PUMP_ANIM_TICKS;
    }

    public boolean hasBellows() {
        return bellows;
    }

    // ---------------------------------------------------------------- 投料与出料

    /** 往炉膛里塞一块木炭；塞满了就返回 false。 */
    public boolean addCharcoal() {
        if (charcoalCount >= MAX_CHARCOAL) return false;
        charcoalCount++;
        // 投料动画：只有能从上面看得见的两次投料播，不然播不完就被下一块打断
        triggerAnim("fx", "charge");
        setChanged();
        return true;
    }

    /** 从炉口投下一份料（孔雀石 / 焙砂 / 生硫化矿都收）。 */
    public boolean addOre(ItemStack stack) {
        if (charge.size() >= MAX_ORE) return false;
        if (oreClass(stack) < 0) return false;
        charge.add(new ItemStack(stack.getItem(), 1));
        triggerAnim("fx", "charge");
        setChanged();
        return true;
    }

    /** 炉料的品类：0 = 氧化矿（孔雀石一类），1 = 铜焙砂，2 = 生硫化矿，-1 = 不收。 */
    private static int oreClass(ItemStack stack) {
        if (stack.is(ModItems.ROASTED_COPPER_CONCENTRATE.get())) return 1;
        if (RoastingPileBlockEntity.isAlreadyOxide(stack.getItem())) return 0;
        if (RoastingPileBlockEntity.isRoastableCopper(stack.getItem())) return 2;
        return -1;
    }

    /** 这个温度下炉里能化的是哪一类料；都化不动就返回 -1。 */
    private int chargeClassAt(int temp) {
        boolean oxide = false;
        boolean roasted = false;
        boolean sulfide = false;
        for (ItemStack stack : charge) {
            int cls = oreClass(stack);
            if (cls == 2) sulfide = true;
            else if (cls == 1) roasted = true;
            else if (cls == 0) oxide = true;
        }
        if (sulfide && temp >= SMELT_SULFIDE) return 2;
        if (roasted && temp >= SMELT_TEMPERATURE) return 1;
        if (oxide && temp >= SMELT_OXIDE) return 0;
        return -1;
    }

    /** 取走一份指定品类的料。 */
    private boolean takeChargeOfClass(int cls) {
        for (int i = 0; i < charge.size(); i++) {
            if (oreClass(charge.get(i)) == cls) {
                charge.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * 化一份料。氧化矿、焙砂都是直接出铜；生硫化矿不一样——
     * 它在缸里是造锍，出来的是冰铜，铜还得靠吹炼才能逼出来。
     */
    private boolean smeltOne(Level level, BlockPos pos, int cls) {
        if (!takeChargeOfClass(cls)) return false;
        if (cls == 2) {
            boolean first = matte == 0;
            matte++;
            // 造锍比还原吃渣：硫都进了渣里，渣量翻倍
            slag += 2;
            if (first) tellNearby(level, pos, "message.forgeborneodyssey.xia_furnace.matte_made");
            setChanged();
            return true;
        }
        int mb = MoltenMetal.INGOT_MB;
        FluidStack copper = MoltenMetal.molten(MoltenMetal.COPPER, "", mb);
        if (molten.fill(copper, IFluidHandler.FluidAction.EXECUTE) == mb) {
            slag++;
            setChanged();
            return true;
        }
        // 缸满了：把料退回去，别白白烧掉
        charge.add(new ItemStack(cls == 1
                ? ModItems.ROASTED_COPPER_CONCENTRATE.get()
                : ModItems.RAW_MALACHITE.get(), 1));
        tellNearby(level, pos, "message.forgeborneodyssey.xia_furnace.tank_full");
        return false;
    }

    /**
     * 吹炼：冰铜趁热压着皮囊往缸里吹风，把硫烧掉、铜才落到缸底。
     * 没压皮囊（不鼓风）就不动，这也是皮囊在竖炉上的第二个用处。
     */
    private boolean convertTick(Level level, BlockPos pos) {
        if (matte <= 0) {
            convertTicks = 0;
            return false;
        }
        // 吹炼要两样：火够白、风够硬（正压着皮囊）；缺一样就只是停着不走，
        // 已经吹进去的进度不丢——实际上就是“一下一下地把硫逼出来”
        if (temperature < CONVERT_TEMPERATURE || pumpTicks <= 0) return false;
        convertTicks++;
        if (convertTicks < CONVERT_TICKS) return false;
        convertTicks = 0;
        int mb = MoltenMetal.INGOT_MB;
        FluidStack copper = MoltenMetal.molten(MoltenMetal.COPPER, "", mb);
        if (molten.fill(copper, IFluidHandler.FluidAction.EXECUTE) == mb) {
            matte--;
            slag++;
            tellNearby(level, pos, "message.forgeborneodyssey.xia_furnace.blown");
            setChanged();
            return true;
        }
        tellNearby(level, pos, "message.forgeborneodyssey.xia_furnace.tank_full");
        return false;
    }

    /** 陶吹管已经缝在皮囊上了，不再作为独立物品插风口（方法保留只为兼容旧调用）。 */
    public boolean installBlowpipe() {
        return false;
    }

    /** 撇一勺浮渣，返回撇出几块（0 = 没渣）。 */
    public int skimSlag() {
        if (slag <= 0) return 0;
        int taken = Math.min(slag, SLAG_PER_SKIM);
        slag -= taken;
        triggerAnim("fx", "slag");
        setChanged();
        return taken;
    }

    /** 把灰坩埚摆到金门口，开始接铜水。 */
    private void placePot(Level level, BlockPos pos) {
        potPlaced = true;
        potFillMb = 0;
        potFull = false;
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, state
                .setValue(XiaFurnaceBlock.POT, true)
                .setValue(XiaFurnaceBlock.POT_FILL, 0), 3);
        // 金门口那两格隐形方块：让玩家能直接点坩埚（而不是只能点炉体）
        if (state.hasProperty(XiaFurnaceBlock.FACING)) {
            Direction facing = state.getValue(XiaFurnaceBlock.FACING);
            sweepStrayPotCells(level, pos);
            for (int part = 1; part <= XiaFurnacePotBlock.PART_COUNT; part++) {
                BlockPos potPos = XiaFurnacePotBlock.potPos(pos, facing, part);
                if (level.getBlockState(potPos).canBeReplaced()) {
                    level.setBlock(potPos, ModBlocks.XIA_FURNACE_POT.get().defaultBlockState()
                            .setValue(XiaFurnacePotBlock.FACING, facing)
                            .setValue(XiaFurnacePotBlock.PART, part), 3);
                }
            }
        }
        setChanged();
    }

    /** 把摆着的坩埚做成一个物品栈：里面有铜水就连铜水一起带走。 */
    private ItemStack potStackWithContents() {
        ItemStack pot = new ItemStack(ModItems.GRAY_CRUCIBLE.get());
        if (potFillMb > 0) {
            FluidStack metal = MoltenMetal.molten(MoltenMetal.COPPER, "", potFillMb);
            MoltenMetal.setMolten(pot, metal);
            MoltenMetal.setTemp(pot, Math.max(temperature, MoltenMetal.meltingPoint(metal) + 20));
            // 夏炉只炼铜（含锡料时金属会直接成青铜），成分整锅算铜：悬停要报配比
            MoltenMetal.setComposition(pot, potFillMb, 0, 0, 0);
        }
        return pot;
    }

    /** 把坩埚从金门口拿走（已接的铜水由调用者先取走）。 */
    private void takePot(Level level, BlockPos pos) {
        potPlaced = false;
        potFillMb = 0;
        potFull = false;
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, state
                .setValue(XiaFurnaceBlock.POT, false)
                .setValue(XiaFurnaceBlock.POT_FILL, 0), 3);
        removePotCell(level, pos, state);
        setChanged();
    }

    /** 把门口那两格隐形方块清掉（拆炉/收埚时都要）。 */
    private void removePotCell(Level level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(XiaFurnaceBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(XiaFurnaceBlock.FACING);
        for (int part = 1; part <= XiaFurnacePotBlock.PART_COUNT; part++) {
            BlockPos potPos = XiaFurnacePotBlock.potPos(pos, facing, part);
            if (level.getBlockState(potPos).is(ModBlocks.XIA_FURNACE_POT.get())) {
                level.setBlock(potPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // 老存档里可能还留着按旧坐标摆过的埚格子（换过公式就会变成飘在旁边的幽灵方块），
        // 一律在半径 4 格内扫一遍清掉，不然会出现“点了没反应、Jade 也看不到”的情况
        sweepStrayPotCells(level, pos);
    }

    /** 清掉主方块周围 4 格内所有坩埚隐形方块（含旧公式留下的）。 */
    private void sweepStrayPotCells(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 2, 4))) {
            if (level.getBlockState(p).is(ModBlocks.XIA_FURNACE_POT.get())) {
                level.setBlock(p.immutable(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** 埚里装到第几层（0..6），给客户端画铜水面用。 */
    private int potLevel() {
        if (potFillMb <= 0) return 0;
        int lvl = (int) Math.ceil(potFillMb * 6.0D / CAPACITY);
        return Math.max(0, Math.min(6, lvl));
    }

    public boolean hasMoltenMetal() {
        return !molten.isEmpty();
    }

    /**
     * 从金门接铜水进坩埚，返回接走几锟。
     * 铜凝在炉缸里（温度低于熔点）或埚已经满了，都接不出来。
     */
    public int pourInto(ItemStack crucible) {
        if (molten.isEmpty()) return 0;
        FluidStack fluid = molten.getFluid().copy();
        if (temperature < MoltenMetal.meltingPoint(fluid)) return 0;
        int room = GrayCrucibleItem.CAPACITY - MoltenMetal.getMolten(crucible).getAmount();
        if (room <= 0) return 0;
        int amount = Math.min(room, fluid.getAmount());
        FluidStack out = fluid.copy();
        out.setAmount(amount);
        MoltenMetal.setMolten(crucible, out);
        MoltenMetal.setTemp(crucible, Math.max(temperature, MoltenMetal.meltingPoint(out) + 20));
        // 炉里的铜水按铜计，接出去的这埚也报纯铜
        MoltenMetal.setComposition(crucible, amount, 0, 0, 0);
        molten.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return amount / MoltenMetal.INGOT_MB;
    }

    /** 空手把没烧的料收回来：放进去什么就还什么。 */
    public List<ItemStack> removeAllCharge() {
        List<ItemStack> out = new ArrayList<>();
        if (charcoalCount > 0) {
            out.add(new ItemStack(Items.CHARCOAL, charcoalCount));
            charcoalCount = 0;
        }
        out.addAll(charge);
        charge.clear();
        setChanged();
        return out;
    }

    public void setBellows(boolean bellows) {
        this.bellows = bellows;
        if (!bellows) {
            this.pumpTicks = 0;
            this.bellowsTested = false;
        }
        setChanged();
    }

    /** 火色：不报度数，只说话。 */
    public String heatKey() {
        if (temperature >= 1150) return "message.forgeborneodyssey.xia_furnace.heat_white";
        if (temperature >= 950) return "message.forgeborneodyssey.xia_furnace.heat_orange_yellow";
        if (temperature >= 700) return "message.forgeborneodyssey.xia_furnace.heat_orange_red";
        if (temperature >= 200) return "message.forgeborneodyssey.xia_furnace.heat_dull_red";
        return "message.forgeborneodyssey.xia_furnace.heat_cold";
    }

    // ---------------------------------------------------------------- 点火

    public boolean canLight() {
        return charcoalCount > 0 || burnTicks > 0;
    }

    public void light(Level level, BlockPos pos, BlockState state) {
        charcoalCount = Math.max(0, charcoalCount);
        if (charcoalCount > 0 && burnTicks <= 0) {
            charcoalCount--;
            burnTicks = CHARCOAL_TICKS;
        }
        temperature = Math.max(temperature, 600);
        setLit(level, pos, state, true);
        setChanged();
    }

    private void setLit(Level level, BlockPos pos, BlockState state, boolean value) {
        lit = value;
        BlockState updated = state.setValue(XiaFurnaceBlock.LIT, value);
        if (value) {
            // 点着火就一直冒：这里只把"烟还剩多久"续满，何时停由 serverTick 收
            smokeTicks = SMOKE_TICKS;
            updated = updated.setValue(XiaFurnaceBlock.SMOKING, true);
        } else {
            smeltTicks = 0;
            // 熄火不是一下子断烟，留一段尾烟再散
            if (smokeTicks <= 0) smokeTicks = SMOKE_TICKS;
        }
        // LIT 进 blockstate：光照和烟都靠它，改状态顺带把光照也刷了
        level.setBlock(pos, updated, 3);
    }

    // ---------------------------------------------------------------- 状态与掉落

    public int getCharcoalCount() {
        return charcoalCount;
    }

    public int getOreCount() {
        return charge.size();
    }

    /** 炉缸里还剩几份冰铜。 */
    public int getMatte() {
        return matte;
    }

    public int getMoltenIngots() {
        return molten.getFluidAmount() / MoltenMetal.INGOT_MB;
    }

    public int getSlag() {
        return slag;
    }

    public int getTemperature() {
        return temperature;
    }

    /** 陶吹管已经缝在皮囊上了，这里保留接口只为兼容旧调用：装上带管皮囊就等于有管。 */
    public boolean hasBlowpipe() {
        return bellows;
    }

    public boolean isLit() {
        return lit;
    }

    public FluidTank getTank() {
        return molten;
    }

    /**
     * Forge 1.20.1 在每个 BlockEntity 渲染前用视锥体测一次它自己的包围盒
     * （LevelRenderer 的 BE 循环里那一行 `frustum.isVisible(blockentity.getRenderBoundingBox())`），
     * 默认只有脚下那 1×1×1 格。模型有两格宽、两格半高，再加烟柱，看着炉身上半截时底下那格
     * 一离开视锥整座炉子就“消失”了 —— 所以把渲染包围盒放大到整个 2×2 占地 + 足够高的烟柱。
     */
    @Override
    public AABB getRenderBoundingBox() {
        BlockPos pos = this.worldPosition;
        // 皮囊躺在炉子外侧最多 2.7 格远，所以横向放宽到主方块前后各两格
        return new AABB(pos.getX() - 2.0D, pos.getY() - 0.5D, pos.getZ() - 2.0D,
                pos.getX() + 4.0D, pos.getY() + 10.0D, pos.getZ() + 4.0D);
    }

    /** 拆炉子的时候把没烧完的料、没接走的铜水都吐出来。 */
    public void dropContents(Level level, BlockPos pos) {
        if (charcoalCount > 0) spawn(level, pos, new ItemStack(Items.CHARCOAL, charcoalCount));
        for (ItemStack stack : charge) spawn(level, pos, stack);
        // 冰铜是半成品，拆炉时按生硫化矿还回去
        if (matte > 0) spawn(level, pos, new ItemStack(ModItems.CHALCOCITE_GRAIN.get(), matte));
        if (bellows) spawn(level, pos, new ItemStack(ModItems.BELLOWS_BAG_TUBED.get()));
        // 金门口还摆着坩埚：连着里面的铜水一并掉出来
        if (potPlaced) {
            ItemStack pot = new ItemStack(ModItems.GRAY_CRUCIBLE.get());
            if (potFillMb > 0) {
                FluidStack metal = MoltenMetal.molten(MoltenMetal.COPPER, "", potFillMb);
                MoltenMetal.setMolten(pot, metal);
                MoltenMetal.setTemp(pot, Math.max(temperature, MoltenMetal.meltingPoint(metal) + 20));
                MoltenMetal.setComposition(pot, potFillMb, 0, 0, 0);
            }
            spawn(level, pos, pot);
            potPlaced = false;
            potFillMb = 0;
            potFull = false;
        }
        if (slag > 0) spawn(level, pos, new ItemStack(ModItems.COPPER_SLAG.get(), slag));
        charcoalCount = 0;
        charge.clear();
        matte = 0;
        slag = 0;
        bellows = false;
        molten.setFluid(FluidStack.EMPTY);
        setChanged();
    }

    private static void spawn(Level level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack);
        level.addFreshEntity(entity);
    }

    private static void tellNearby(Level level, BlockPos pos, String key) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        for (Player player : serverLevel.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 64.0)) {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    // ---------------------------------------------------------------- 存档

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Charcoal", charcoalCount);
        ListTag chargeTag = new ListTag();
        for (ItemStack stack : charge) chargeTag.add(stack.save(new CompoundTag()));
        tag.put("Charge", chargeTag);
        tag.putInt("Matte", matte);
        tag.putInt("Slag", slag);
        tag.putInt("Temperature", temperature);
        tag.putInt("BurnTicks", burnTicks);
        tag.putBoolean("Bellows", bellows);
        tag.putBoolean("BellowsTested", bellowsTested);
        tag.putBoolean("Lit", lit);
        tag.putBoolean("Pot", potPlaced);
        tag.putBoolean("PotFull", potFull);
        tag.putInt("PotFill", potFillMb);
        tag.put("Molten", molten.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        charcoalCount = tag.getInt("Charcoal");
        charge.clear();
        ListTag chargeTag = tag.getList("Charge", Tag.TAG_COMPOUND);
        for (int i = 0; i < chargeTag.size(); i++) {
            charge.add(ItemStack.of(chargeTag.getCompound(i)));
        }
        // 旧存档只有笼统的 Ore 计数：一律当焙砂读进来
        if (charge.isEmpty() && tag.contains("Ore")) {
            int old = tag.getInt("Ore");
            if (old > 0) charge.add(new ItemStack(ModItems.ROASTED_COPPER_CONCENTRATE.get(), old));
        }
        matte = tag.getInt("Matte");
        slag = tag.getInt("Slag");
        temperature = tag.getInt("Temperature");
        burnTicks = tag.getInt("BurnTicks");
        bellows = tag.getBoolean("Bellows");
        bellowsTested = tag.getBoolean("BellowsTested");
        lit = tag.getBoolean("Lit");
        potPlaced = tag.getBoolean("Pot");
        potFull = tag.getBoolean("PotFull");
        potFillMb = tag.getInt("PotFill");
        molten.readFromNBT(tag.getCompound("Molten"));
    }
}
