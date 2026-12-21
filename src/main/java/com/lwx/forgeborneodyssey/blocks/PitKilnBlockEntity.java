package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.items.HotItemState;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public class PitKilnBlockEntity extends BlockEntity {

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    };

    private final LazyOptional<IItemHandler> inventoryHandler = LazyOptional.of(() -> inventory);

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public float temperature = 20.0F;
    public float peakTemperature = 20.0F;
    public int oxygenAccumulator = 0;
    public int fuelStack = 0;
    public int fuelBurnTicks = 0;
    public boolean ignited = false;
    public int highTempTicks = 0;
    public ItemStack fuelItem = ItemStack.EMPTY;

    public static final float MAX_TEMPERATURE = 900.0F;
    public static final float BLOWPIPE_MAX_TEMPERATURE = 1200.0F;
    public static final float ROOM_TEMPERATURE = 20.0F;
    public static final int OXYGEN_MIN = -100;
    public static final int OXYGEN_MAX = 100;
    public static final int MAX_FUEL_STACK = 24;

    public int blowBoostTicks = 0;

    /** 窑门洞里那块生坯被火烤了多少 tick（塞着且在烧/保温阶段才累加） */
    public int doorBrickTicks = 0;

    /** 门里的生坯烤够这么多 tick 就烧成耐火砖 */
    public static final int DOOR_BRICK_FIRE_TICKS = 400;

    private static final Set<Block> EARTH_BLOCKS = Set.of(
            Blocks.DIRT,
            Blocks.GRASS_BLOCK,
            Blocks.COARSE_DIRT,
            Blocks.ROOTED_DIRT,
            Blocks.PODZOL,
            Blocks.MYCELIUM,
            Blocks.MUD,
            Blocks.PACKED_MUD,
            Blocks.MUDDY_MANGROVE_ROOTS
    );

    public static int getInsulationCount(Level level, BlockPos pos, Direction facing) {
        int count = 0;
        if (isEarthBlock(level.getBlockState(pos.below()))) count++;
        if (isEarthBlock(level.getBlockState(pos.relative(facing.getOpposite())))) count++;
        if (isEarthBlock(level.getBlockState(pos.relative(facing.getClockWise())))) count++;
        if (isEarthBlock(level.getBlockState(pos.relative(facing.getCounterClockWise())))) count++;
        return count;
    }

    public static float getInsulationFactor(int count) {
        return switch (count) {
            case 4 -> 1.0F;
            case 3 -> 0.75F;
            case 2 -> 0.50F;
            case 1 -> 0.30F;
            default -> 0.15F;
        };
    }

    public static float getInsulatedMaxTemp(int count) {
        return switch (count) {
            case 4 -> 900.0F;
            case 3 -> 750.0F;
            case 2 -> 600.0F;
            case 1 -> 410.0F;
            default -> 260.0F;
        };
    }

    private static boolean isEarthBlock(BlockState state) {
        return EARTH_BLOCKS.contains(state.getBlock());
    }

    private static boolean isFireMouthOpen(Level level, BlockPos pos, Direction facing) {
        BlockState fmState = level.getBlockState(pos.relative(facing));
        return fmState.is(ModBlocks.FIRE_MOUTH.get()) && fmState.getValue(FireMouthBlock.OPEN);
    }

    @Nullable
    public static PitKilnBlockEntity findKilnBehindFireMouth(Level level, BlockPos fireMouthPos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos candidatePos = fireMouthPos.relative(dir);
            BlockState candidateState = level.getBlockState(candidatePos);
            if (candidateState.is(ModBlocks.PIT_KILN.get())) {
                Direction kilnFacing = candidateState.getValue(PitKilnBlock.FACING);
                if (dir == kilnFacing.getOpposite()) {
                    if (level.getBlockEntity(candidatePos) instanceof PitKilnBlockEntity k) {
                        return k;
                    }
                }
            }
        }
        return null;
    }

    public static float getOxygenDelta(PitKilnBlock.VentState vent, boolean fireMouthOpen) {
        float delta = 0;
        if (fireMouthOpen) {
            delta += 1;
        } else {
            delta -= 1;
        }
        switch (vent) {
            case OPEN -> delta += 1;
            case HALF -> delta += 0.5F;
            case CLOSED -> delta -= 2;
        }
        return delta;
    }

    public PitKilnBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PIT_KILN_BLOCK_ENTITY.get(), pos, state);
    }

    public int getGreenwareCount() {
        int count = 0;
        for (int i = 0; i < 4; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) count++;
        }
        return count;
    }

    public int getEmptySlot() {
        for (int i = 0; i < 4; i++) {
            if (inventory.getStackInSlot(i).isEmpty()) return i;
        }
        return -1;
    }

    public int getLastFilledSlot() {
        for (int i = 3; i >= 0; i--) {
            if (!inventory.getStackInSlot(i).isEmpty()) return i;
        }
        return -1;
    }

    public boolean isGreenware(ItemStack stack) {
        return stack.is(ModItems.GREENWARE_CRUCIBLE.get()) ||
                stack.is(ModItems.GREENWARE_BRICK.get()) ||
                stack.is(ModItems.GREENWARE_BLOWPIPE.get()) ||
                stack.is(ModItems.GREENWARE_STORAGE_POT.get()) ||
                stack.is(ModItems.GREENWARE_WATER_JUG.get()) ||
                stack.is(ModItems.GREENWARE_SPINNING_WHORL.get()) ||
                stack.is(ModItems.GREENWARE_SLING_BULLET.get()) ||
                stack.is(ModItems.GREENWARE_LADLE.get()) ||
                stack.is(ModItems.GREENWARE_INGOT_MOLD.get()) ||
                stack.is(ModItems.GREENWARE_LI.get()) ||
                stack.is(ModItems.GREENWARE_DOU.get()) ||
                stack.is(ModItems.GREENWARE_BASIN.get());
    }

    public boolean isKilnLoadable(ItemStack stack) {
        return isGreenware(stack) || stack.is(ModItems.JOINED_MOLD.get()) || stack.is(ModItems.LIMESTONE_RUBBLE.get())
                || stack.is(ModItems.YELLOW_OCHRE.get())
                || stack.is(ModItems.RED_OCHRE.get())
                || stack.is(ModItems.MOLD_MASTER.get())
                || stack.is(ModItems.MOLD_BLANK.get());
    }

    public ItemStack getResultForSlot(ItemStack greenware, RandomSource random) {
        int oxy = oxygenAccumulator;
        float temp = peakTemperature;

        boolean isDried = greenware.hasTag() && greenware.getTag().getBoolean("Dried");

        if (greenware.is(ModItems.GREENWARE_CRUCIBLE.get())) {
            if (oxy < -30 && temp > 900) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack result = new ItemStack(ModItems.GRAY_CRUCIBLE.get());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.JOINED_MOLD.get())) {
            // 合范进窑不是要烧成别的东西，是把范烧热：出窑 850 ℃，挂炉口正好浇
            ItemStack hot = greenware.copy();
            hot.setCount(1);
            if (level != null) {
                // 预热只要把范烘到三四百摄氏度，不用烧到窑温：史实里温和 200、常见 200~300、较高 400~500
                BronzeCasting.setMoldHeat(hot, 400.0F, level.getGameTime());
            }
            return hot;
        }

        if (greenware.is(ModItems.MOLD_BLANK.get())) {
            // 外范生坯进窑烧成陶范：同样氧化气氛、850 ℃ 以上。没晾干直接炸
            if (oxy > 30 && temp > 850) {
                if (!isDried) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack fired = new ItemStack(ModItems.FIRED_MOLD.get());
                transferOchreColor(greenware, fired);
                transferMoldForm(greenware, fired);
                return fired;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.MOLD_MASTER.get())) {
            // 母模进窑是烧陶模：氧化气氛、850 ℃ 以上。没晒干就入窑，泥里的水一沸就炸开
            if (oxy > 30 && temp > 850) {
                if (!isDried) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack master = greenware.copy();
                master.setCount(1);
                BronzeCasting.markFired(master);
                transferOchreColor(greenware, master);
                return master;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_BRICK.get())) {
            if (temp > 1000 && highTempTicks > 300) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 4);
                }
                ItemStack result = new ItemStack(ModItems.FIRED_BRICK.get(), 2);
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 4);
        }

        if (greenware.is(ModItems.GREENWARE_BLOWPIPE.get())) {
            // 第一根吹管就是在这里烧出来的：门槛必须能在 900℃ 内达成，否则玩家人卡在“没吹管→到不了 950℃→烧不出吹管”
            if (oxy < -50 && temp > 880) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
                }
                ItemStack result = new ItemStack(ModItems.CERAMIC_BLOWPIPE.get());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
        }

        if (greenware.is(ModItems.GREENWARE_STORAGE_POT.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack pot = new ItemStack(ModItems.STORAGE_POT.get());
                CompoundTag colorTag;
                if (greenware.hasTag() && greenware.getTag().contains("OchreColor")) {
                    colorTag = new CompoundTag();
                    colorTag.putInt("Color", greenware.getTag().getInt("OchreColor"));
                } else {
                    colorTag = createColorTag(random);
                }
                pot.addTagElement("BlockEntityTag", colorTag);
                return pot;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_WATER_JUG.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack result = new ItemStack(ModItems.CERAMIC_WATER_JUG.get());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_SPINNING_WHORL.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
                }
                ItemStack result = new ItemStack(ModItems.CERAMIC_SPINNING_WHORL.get());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
        }

        if (greenware.is(ModItems.GREENWARE_SLING_BULLET.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
                }
                ItemStack result = new ItemStack(ModItems.CERAMIC_SLING_BULLET.get(), greenware.getCount());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
        }

        if (greenware.is(ModItems.GREENWARE_LADLE.get())) {
            // 浇勺壁厚、肚子薄，跟陶罐一路：600℃ 就能烧成
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                ItemStack result = new ItemStack(ModItems.CERAMIC_LADLE.get());
                transferOchreColor(greenware, result);
                return result;
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_INGOT_MOLD.get())) {
            // 锭模就是一块厚陶板，只要烧透就能装铜水：600℃ 够
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                return new ItemStack(ModItems.CERAMIC_INGOT_MOLD.get());
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_LI.get())) {
            // 陶鬲三只袋足壁厚，得烧到 700℃ 才成器
            if (temp > 700) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 3);
                }
                return new ItemStack(ModItems.POTTERY_LI.get());
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 3);
        }

        if (greenware.is(ModItems.GREENWARE_DOU.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
                }
                return new ItemStack(ModItems.POTTERY_DOU.get());
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2);
        }

        if (greenware.is(ModItems.GREENWARE_BASIN.get())) {
            if (temp > 600) {
                if (!isDried && random.nextFloat() > 0.15F) {
                    return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 3);
                }
                return new ItemStack(ModItems.POTTERY_BASIN.get());
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 3);
        }

        if (greenware.is(ModItems.LIMESTONE_RUBBLE.get())) {
            if (temp > 900) {
                return new ItemStack(ModItems.QUICKLIME.get(), greenware.getCount());
            }
            return new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 1);
        }

        if (greenware.is(ModItems.YELLOW_OCHRE.get())) {
            if (temp > 500) {
                return new ItemStack(ModItems.RED_OCHRE.get(), greenware.getCount());
            }
            return greenware.copy();
        }

        if (greenware.is(ModItems.RED_OCHRE.get())) {
            if (temp > 800 && oxy < -30) {
                return new ItemStack(ModItems.BLACK_OCHRE.get(), greenware.getCount());
            } else if (temp > 700) {
                return new ItemStack(ModItems.DARK_RED_OCHRE.get(), greenware.getCount());
            }
            return greenware.copy();
        }

        return ItemStack.EMPTY;
    }

    private static final int[] POTTERY_COLORS = {
        0xC4875D, 0xA0522D, 0xCD5C5C, 0x8B4513,
        0xD2B48C, 0xBC8F8F, 0xCC7722, 0xE8C07A,
        0xDA8A67, 0xB5651D, 0xC19A6B, 0x9B6B4F
    };

    private static CompoundTag createColorTag(RandomSource random) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Color", POTTERY_COLORS[random.nextInt(POTTERY_COLORS.length)]);
        return tag;
    }

    private static void transferOchreColor(ItemStack greenware, ItemStack result) {
        if (greenware.hasTag() && greenware.getTag().contains("OchreColor")) {
            result.getOrCreateTag().putInt("OchreColor", greenware.getTag().getInt("OchreColor"));
        }
    }

    /** 芯上纹好的器形要跟着烧过去：生坯烧成陶芯，器形不能丢。 */
    private static void transferMoldForm(ItemStack greenware, ItemStack result) {
        String form = BronzeCasting.formOf(greenware);
        if (form != null) {
            BronzeCasting.markForm(result, form);
        }
        // 范片还得带着块号和榫卯走，不然出窑两片长得一样、分不出哪半
        int part = BronzeCasting.partOf(greenware);
        if (part >= 0) {
            BronzeCasting.markPart(result, part);
        }
        if (BronzeCasting.isFitted(greenware)) {
            BronzeCasting.markFitted(result);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PitKilnBlockEntity entity) {
        if (level.isClientSide) return;

        int stage = state.getValue(PitKilnBlock.STAGE);
        PitKilnBlock.VentState vent = state.getValue(PitKilnBlock.VENT);
        boolean hasGrate = state.getValue(PitKilnBlock.HAS_GRATE);

        // 窑况不再自动刷屏：玩家潜行右键窑顶/窑盖时才发一行（见 showStatus）

        // 窑门洞空着 = 漏气：窑温掉得快、氧气回升（所以取完件得把砖塞回去）
        BlockState aboveState = level.getBlockState(pos.above());
        boolean doorOpen = aboveState.is(ModBlocks.KILN_LID.get())
                && aboveState.getValue(KilnLidBlock.BRICK) == 0;
        boolean brickIn = aboveState.is(ModBlocks.KILN_LID.get())
                && aboveState.getValue(KilnLidBlock.BRICK) == 1;

        // 门里塞的耐火砖生坯跟着一起烧：窑在升温/高温/冷却（都还热着）时累加，烤够就成成品
        if (brickIn && stage >= 2 && stage <= 3) {
            if (entity.doorBrickTicks < DOOR_BRICK_FIRE_TICKS) {
                entity.doorBrickTicks++;
                if (entity.doorBrickTicks == DOOR_BRICK_FIRE_TICKS) {
                    entity.setChanged();
                    notifyNearby(level, pos, "message.forgeborneodyssey.kiln.brick_fired");
                }
            }
        } else if (!brickIn && entity.doorBrickTicks != 0) {
            entity.doorBrickTicks = 0;   // 砖被拿走了，重新塞进来的又是新的一块
            entity.setChanged();
        }
        // 窑门敞着也能烧：完全不降温，但升温慢一半；没点火时敞着门才算漏热
        if (doorOpen && (stage == 2 || stage == 3)) {
            entity.oxygenAccumulator = (int) Mth.clamp(entity.oxygenAccumulator + 1, OXYGEN_MIN, OXYGEN_MAX);
            if (!entity.ignited) {
                entity.coolDown(2.0F);
            }
        }

        // ========== Stage 2: 升温中（点火后，温度 < 100 时） ==========
        if (stage == 2 && entity.ignited) {
            if (entity.fuelStack > 0) {
                entity.fuelBurnTicks--;
                if (entity.fuelBurnTicks <= 0) {
                    entity.fuelStack--;
                    if (entity.fuelStack <= 0) {
                        entity.fuelItem = ItemStack.EMPTY;
                        notifyNearby(level, pos, "message.forgeborneodyssey.pit_kiln.fuel_out");
                    }
                    entity.fuelBurnTicks = FuelTimes.KILN_UNIT;
                }

                // 吹管助推衰减
                if (entity.blowBoostTicks > 0) {
                    entity.blowBoostTicks--;
                }

                // 每10tick升温
                if (level.getGameTime() % 10 == 0) {
                    Direction facing = state.getValue(PitKilnBlock.FACING);
                    int insulation = getInsulationCount(level, pos, facing);
                    float insulationFactor = getInsulationFactor(insulation);
                    float effectiveMaxTemp = getInsulatedMaxTemp(insulation);

                    // 吹管助推：火门开启 + 吹管活跃 → 升温速度提升50%
                    boolean fmOpen = isFireMouthOpen(level, pos, facing);
                    float blowpipeBonus = (entity.blowBoostTicks > 0 && fmOpen) ? 1.5F : 1.0F;

                    float efficiency = hasGrate ? 1.0F : 0.3F;
                    float ventBonus = (vent == PitKilnBlock.VentState.CLOSED) ? 1.2F : 0.8F;
                    // 窑门开着：热气从门洞跑掉一半，升温速度减半（但还是能烧到目标温度）
                    float doorPenalty = doorOpen ? 0.5F : 1.0F;
                    float addedTemp = 1.0F * efficiency * ventBonus * insulationFactor * blowpipeBonus * doorPenalty;
                    entity.temperature = Math.min(entity.temperature + addedTemp, effectiveMaxTemp);
                    if (entity.temperature > entity.peakTemperature) {
                        entity.peakTemperature = entity.temperature;
                    }
                }

                // 黑烟粒子（Stage 2 特征），每5tick生成一次
                if (level.getGameTime() % 5 == 0) {
                    spawnSmokeParticles(level, pos, state);
                    spawnFlameParticles(level, pos, vent);
                }

                if (level.getGameTime() % 40 == 0) {
                    level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.3F, 0.8F + level.getRandom().nextFloat() * 0.4F);
                }

                // 氧气累计
                if (level.getGameTime() % 10 == 0) {
                    Direction facing = state.getValue(PitKilnBlock.FACING);
                    boolean fmOpen = isFireMouthOpen(level, pos, facing);
                    float oxyDelta = getOxygenDelta(vent, fmOpen);
                    entity.oxygenAccumulator = (int) Mth.clamp(entity.oxygenAccumulator + oxyDelta, OXYGEN_MIN, OXYGEN_MAX);
                }

                // 温度超过100℃ → 进入 Stage 3
                if (entity.temperature > 100) {
                    level.setBlock(pos, state.setValue(PitKilnBlock.STAGE, 3), 3);
                }
            } else {
                // 燃料耗尽：缓慢降温，火焰熄灭
                entity.coolDown(0.3F);
                if (entity.temperature <= ROOM_TEMPERATURE + 1) {
                    entity.ignited = false;
                }
            }
            entity.setChanged();
            return;
        }
        // ========== Stage 3: 高温/还原期 ==========
        if (stage == 3) {
            if (level.isRainingAt(pos.above(2))) {
                explodeKiln(level, pos, entity);
                return;
            }

            // 吹管助推衰减
            if (entity.blowBoostTicks > 0) {
                entity.blowBoostTicks--;
            }

            // 消耗燃料
            if (entity.fuelStack > 0) {
                entity.fuelBurnTicks--;
                if (entity.fuelBurnTicks <= 0) {
                    entity.fuelStack--;
                    if (entity.fuelStack <= 0) {
                        entity.fuelItem = ItemStack.EMPTY;
                        notifyNearby(level, pos, "message.forgeborneodyssey.pit_kiln.fuel_out");
                    }
                    entity.fuelBurnTicks = FuelTimes.KILN_UNIT;

                    // 30%几率产生灰烬
                    if (level.getRandom().nextFloat() < 0.3F) {
                        spawnAshParticles(level, pos, state);
                    }
                }

                // 每10tick向窑坑发送热脉冲
                if (level.getGameTime() % 10 == 0) {
                    Direction facing = state.getValue(PitKilnBlock.FACING);
                    int insulation = getInsulationCount(level, pos, facing);
                    float insulationFactor = getInsulationFactor(insulation);
                    float effectiveMaxTemp = getInsulatedMaxTemp(insulation);

                    // 吹管助推：火门开启 + 吹管活跃 → 温度上限提升至1200，升温速度提升50%
                    boolean fmOpen = isFireMouthOpen(level, pos, facing);
                    float currentMaxTemp = effectiveMaxTemp;
                    float blowpipeBonus = 1.0F;
                    if (entity.blowBoostTicks > 0 && fmOpen) {
                        currentMaxTemp = BLOWPIPE_MAX_TEMPERATURE;
                        blowpipeBonus = 1.5F;
                    }

                    float efficiency = hasGrate ? 1.0F : 0.3F;
                    float ventBonus = (vent == PitKilnBlock.VentState.CLOSED) ? 1.2F : 0.8F;
                    float doorPenalty = doorOpen ? 0.5F : 1.0F;
                    float addedTemp = 1.0F * efficiency * ventBonus * insulationFactor * blowpipeBonus * doorPenalty;

                    if (entity.temperature < currentMaxTemp) {
                        entity.temperature = Math.min(entity.temperature + addedTemp, currentMaxTemp);
                    } else if (entity.temperature > currentMaxTemp) {
                        entity.temperature = Math.max(currentMaxTemp, entity.temperature - 0.5F);
                    }
                    if (entity.temperature > entity.peakTemperature) {
                        entity.peakTemperature = entity.temperature;
                    }

                    // 氧气累计
                    float oxyDelta = getOxygenDelta(vent, fmOpen);
                    entity.oxygenAccumulator = (int) Mth.clamp(entity.oxygenAccumulator + oxyDelta, OXYGEN_MIN, OXYGEN_MAX);

                    // 高温计时
                    if (entity.temperature > 900) {
                        entity.highTempTicks++;
                    }

                    // 粒子效果
                    if (entity.temperature > 100) {
                        spawnFlameParticles(level, pos, vent);
                        if (vent != PitKilnBlock.VentState.CLOSED) {
                            spawnSmokeParticles(level, pos, state);
                        }
                        // 吹管助推时额外火焰粒子
                        if (entity.blowBoostTicks > 0 && fmOpen) {
                            spawnBlowpipeBoostParticles(level, pos, facing);
                        }
                    }

                    if (level.getGameTime() % 40 == 0 && entity.temperature > 100) {
                        level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.3F, 0.8F + level.getRandom().nextFloat() * 0.4F);
                    }
                }
            } else {
                // 无燃料：降温
                entity.coolDown(0.5F);
            }

            // 没有冷却阶段：火灭、凉下后仍留在 stage 3，由玩家开窑门夹出；窑里取空且火灭后就地复位成空窑
            if (entity.fuelStack <= 0 && entity.temperature < 50 && entity.getGreenwareCount() <= 0) {
                entity.resetForReload(level, pos, state);
            }

            entity.setChanged();
            return;
        }
    }

    public void coolDown(float factor) {
        temperature = Math.max(ROOM_TEMPERATURE, temperature - (0.5F * factor));
    }

    /** 门里那块生坯烤透了没有（烤透 = 拿出来是成品耐火砖） */
    public boolean isDoorBrickFired() {
        return doorBrickTicks >= DOOR_BRICK_FIRE_TICKS;
    }

    /** 砖被拿走/换新的一块：烘烤进度清零 */
    public void resetDoorBrick() {
        if (doorBrickTicks != 0) {
            doorBrickTicks = 0;
            setChanged();
        }
    }

    /** 直接塞的是一块已经烧好的耐火砖：不必再烤，取回就是成品 */
    public void markDoorBrickFired() {
        if (doorBrickTicks != DOOR_BRICK_FIRE_TICKS) {
            doorBrickTicks = DOOR_BRICK_FIRE_TICKS;
            setChanged();
        }
    }

    /**
     * 单件结算：按当前峰值温度与气氛出成品，并带上品质与器形。
     * 窑内白冷却与开窑门夹出都走这一个入口，保证两种出窑方式结果一致。
     */
    public ItemStack fireOne(ItemStack greenware, RandomSource random) {
        ItemStack result = getResultForSlot(greenware, random);
        if (!result.isEmpty() && !result.is(ModItems.KILN_WASTE_SHARD.get())) {
            if (QualityHelper.hasWeight(greenware)) {
                QualityHelper.inheritWithLoss(result, greenware, 0.05f);
            } else {
                QualityHelper.ensurePhysicalWeight(result);
            }
        }
        return result;
    }

    /**
     * 开窑门夹出一件：当场结算成成品，并标上“烫手”（背包里 30 秒自然凉）。
     * 取的是指定槽位，所以玩家能按窑门里看到的位置挑哪件先出。
     */
    public ItemStack takeOutFiredOne(int slot, RandomSource random) {
        if (slot < 0 || slot >= 4) return ItemStack.EMPTY;
        ItemStack greenware = getInventory().getStackInSlot(slot);
        if (greenware.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = fireOne(greenware, random);
        getInventory().setStackInSlot(slot, ItemStack.EMPTY);
        if (level != null) {
            HotItemState.markHot(result, level.getGameTime(), HotItemState.DEFAULT_SECONDS);
        }
        setChanged();
        return result;
    }

    /**
     * 一整窑取完：把窑就地复位成空窑（不再变成灰烬堆）。
     * 窑箅留着、窑盖拆下来退给玩家、温度/气氛/峰值全部归零，可以直接再装下一窑。
     */
    private void resetForReload(Level level, BlockPos pos, BlockState state) {
        // 灰从火门那侧倒出来（没有火门时才落回窑口）
        Direction facing = state.getValue(PitKilnBlock.FACING);
        BlockPos mouthPos = pos.relative(facing);
        BlockPos ashPos = level.getBlockState(mouthPos).is(ModBlocks.FIRE_MOUTH.get()) ? mouthPos : pos;
        ItemStack ash = new ItemStack(ModItems.PLANT_ASH.get(), 2 + level.getRandom().nextInt(3));
        Containers.dropItemStack(level, ashPos.getX() + 0.5, ashPos.getY() + 0.2, ashPos.getZ() + 0.5, ash);

        BlockState lidState = level.getBlockState(pos.above());
        if (lidState.is(ModBlocks.KILN_LID.get())) {
            if (lidState.getValue(KilnLidBlock.BRICK) == 1) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        new ItemStack(ModItems.FIRED_BRICK.get()));
            }
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    new ItemStack(ModItems.KILN_LID_ITEM.get()));
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        }

        // 复位可燃状态与环境参数，窑体本身保留（窑箅还在就回到 STAGE 1，否则回 STAGE 0）
        fuelStack = 0;
        fuelBurnTicks = 0;
        fuelItem = ItemStack.EMPTY;
        ignited = false;
        temperature = ROOM_TEMPERATURE;
        peakTemperature = 0.0F;
        highTempTicks = 0;
        oxygenAccumulator = 0;
        blowBoostTicks = 0;
        doorBrickTicks = 0;
        setChanged();

        int baseStage = state.getValue(PitKilnBlock.HAS_GRATE) ? 1 : 0;
        level.setBlock(pos, state.setValue(PitKilnBlock.STAGE, baseStage), 3);
        level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** 潜行右键时给单个玩家发一行窑况（actionbar），替代原来每秒自动刷屏 */
    public static void showStatus(Level level, BlockPos pos, BlockState state,
                                  PitKilnBlockEntity entity, Player player) {
        int stage = state.getValue(PitKilnBlock.STAGE);
        Direction facing = state.getValue(PitKilnBlock.FACING);
        float maxTemp = getInsulatedMaxTemp(getInsulationCount(level, pos, facing));

        // 窑门砖拿走了：窑况换成窑内四格清单（前左/前右/后左/后右，对应点击窑顶的四个象限）
        BlockState above = level.getBlockState(pos.above());
        boolean doorOpen = above.is(ModBlocks.KILN_LID.get()) && above.getValue(KilnLidBlock.BRICK) == 0;
        if (doorOpen) {
            Component slots = Component.translatable("message.forgeborneodyssey.pit_kiln.hud_slots",
                    slotName(entity.getInventory().getStackInSlot(0)),
                    slotName(entity.getInventory().getStackInSlot(1)),
                    slotName(entity.getInventory().getStackInSlot(2)),
                    slotName(entity.getInventory().getStackInSlot(3)));
            ActionBarGate.notify(player, slots);
            return;
        }

        Component msg = switch (stage) {
            case 1 -> Component.translatable("message.forgeborneodyssey.pit_kiln.hud_loaded",
                    entity.getGreenwareCount());
            case 2 -> entity.ignited
                    ? Component.translatable("message.forgeborneodyssey.pit_kiln.hud_heating",
                            Math.round(entity.temperature), Math.round(maxTemp),
                            entity.fuelStack, MAX_FUEL_STACK, entity.oxygenAccumulator)
                    : Component.translatable("message.forgeborneodyssey.pit_kiln.hud_sealed",
                            entity.fuelStack, MAX_FUEL_STACK);
            case 3 -> Component.translatable("message.forgeborneodyssey.pit_kiln.hud_hightemp",
                    Math.round(entity.temperature), Math.round(maxTemp),
                    entity.fuelStack, MAX_FUEL_STACK, entity.highTempTicks / 20);
            default -> null;
        };
        if (msg == null) return;
        ActionBarGate.notify(player, msg);
    }

    /** 窑内格子名字：空槽给一个短横，免得整行太长 */
    private static Component slotName(ItemStack stack) {
        return stack.isEmpty()
                ? Component.literal("·").withStyle(ChatFormatting.DARK_GRAY)
                : stack.getHoverName();
    }

    /** 一次性提醒：只报一句，不刷屏 */
    private static void notifyNearby(Level level, BlockPos pos, String key) {
        Component msg = Component.translatable(key);
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(8.0D))) {
            ActionBarGate.notify(player, msg);
        }
    }

    static void explodeKiln(Level level, BlockPos pos, PitKilnBlockEntity entity) {
        for (int i = 0; i < 4; i++) {
            entity.getInventory().setStackInSlot(i, ItemStack.EMPTY);
        }
        level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
        if (level.getBlockState(pos.above()).is(ModBlocks.KILN_LID.get())) {
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        }
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.5F, Level.ExplosionInteraction.NONE);
        ItemStack waste = new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2 + level.getRandom().nextInt(3));
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, waste);
    }

    private static void spawnFlameParticles(Level level, BlockPos pos, PitKilnBlock.VentState vent) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        double bx = pos.getX() + 0.5;
        double by = pos.getY() + 0.15;
        double bz = pos.getZ() + 0.5;

        if (vent == PitKilnBlock.VentState.CLOSED) {
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    bx, by, bz, 4, 0.12, 0.05, 0.12, 0.04);
        } else {
            serverLevel.sendParticles(ParticleTypes.FLAME,
                    bx, by, bz, 4, 0.12, 0.05, 0.12, 0.04);
        }
    }

    private static void spawnBlowpipeBoostParticles(Level level, BlockPos pos, Direction facing) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        // 火门位置喷射大量火焰
        BlockPos fmPos = pos.relative(facing);
        double fmX = fmPos.getX() + 0.5;
        double fmY = fmPos.getY() + 0.5;
        double fmZ = fmPos.getZ() + 0.5;

        // 向火门前方喷射火焰粒子
        double dx = facing.getStepX() * 0.4;
        double dz = facing.getStepZ() * 0.4;

        serverLevel.sendParticles(ParticleTypes.FLAME,
                fmX, fmY, fmZ, 8, 0.25, 0.15, 0.25, 0.08);
        serverLevel.sendParticles(ParticleTypes.FLAME,
                fmX + dx, fmY + 0.1, fmZ + dz, 5, 0.15, 0.1, 0.15, 0.12);

        // 窑内火焰翻腾
        double bx = pos.getX() + 0.5;
        double by = pos.getY() + 0.2;
        double bz = pos.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.FLAME,
                bx, by, bz, 6, 0.2, 0.1, 0.2, 0.06);
        serverLevel.sendParticles(ParticleTypes.SMOKE,
                bx, by + 0.3, bz, 3, 0.15, 0.05, 0.15, 0.02);
    }

    private static void spawnSteamParticles(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.2;
        double z = pos.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.CLOUD,
                x, y, z, 1, 0.3, 0.1, 0.3, 0.02);
    }

    private static void spawnSmokeParticles(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Direction facing = state.getValue(PitKilnBlock.FACING);
        PitKilnBlock.VentState vent = state.getValue(PitKilnBlock.VENT);

        // 火门打开时从火门出烟
        if (isFireMouthOpen(level, pos, facing)) {
            BlockPos fireMouthPos = pos.relative(facing);
            double fmX = fireMouthPos.getX() + 0.5;
            double fmY = fireMouthPos.getY() + 0.6;
            double fmZ = fireMouthPos.getZ() + 0.5;
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    fmX, fmY, fmZ, 3, 0.15, 0.05, 0.15, 0.03);
        }

        // 通风口未关闭时从顶部出烟
        if (vent != PitKilnBlock.VentState.CLOSED) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.3;
            double cz = pos.getZ() + 0.5;
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    cx, cy, cz, 3, 0.2, 0.05, 0.2, 0.03);
        }
    }

    private static void spawnAshParticles(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Direction facing = state.getValue(PitKilnBlock.FACING);
        PitKilnBlock.VentState vent = state.getValue(PitKilnBlock.VENT);

        // 火门打开时从火门飘出灰烬
        if (isFireMouthOpen(level, pos, facing)) {
            BlockPos fireMouthPos = pos.relative(facing);
            double fmX = fireMouthPos.getX() + 0.5;
            double fmY = fireMouthPos.getY() + 0.5;
            double fmZ = fireMouthPos.getZ() + 0.5;
            serverLevel.sendParticles(ParticleTypes.WHITE_ASH,
                    fmX, fmY, fmZ, 2, 0.15, 0.05, 0.15, 0.01);
        }

        // 通风口未关闭时从顶部飘出灰烬
        if (vent != PitKilnBlock.VentState.CLOSED) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.2;
            double cz = pos.getZ() + 0.5;
            serverLevel.sendParticles(ParticleTypes.WHITE_ASH,
                    cx, cy, cz, 2, 0.2, 0.05, 0.2, 0.01);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putFloat("Temperature", temperature);
        tag.putFloat("PeakTemperature", peakTemperature);
        tag.putInt("OxygenAccum", oxygenAccumulator);
        tag.putInt("FuelStack", fuelStack);
        tag.putInt("FuelBurnTicks", fuelBurnTicks);
        tag.putBoolean("Ignited", ignited);
        tag.putInt("HighTempTicks", highTempTicks);
        tag.putInt("BlowBoostTicks", blowBoostTicks);
        tag.putInt("DoorBrickTicks", doorBrickTicks);
        if (!fuelItem.isEmpty()) {
            tag.put("FuelItem", fuelItem.save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        temperature = tag.getFloat("Temperature");
        peakTemperature = tag.getFloat("PeakTemperature");
        oxygenAccumulator = tag.getInt("OxygenAccum");
        fuelStack = tag.getInt("FuelStack");
        fuelBurnTicks = tag.getInt("FuelBurnTicks");
        ignited = tag.getBoolean("Ignited");
        highTempTicks = tag.getInt("HighTempTicks");
        blowBoostTicks = tag.getInt("BlowBoostTicks");
        doorBrickTicks = tag.getInt("DoorBrickTicks");
        if (tag.contains("FuelItem")) {
            fuelItem = ItemStack.of(tag.getCompound("FuelItem"));
        } else {
            fuelItem = ItemStack.EMPTY;
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        inventoryHandler.invalidate();
    }
}