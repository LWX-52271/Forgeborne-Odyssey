package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FoodCookingRecipes;
import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.metalbillets.AbstractMetalBilletItem;
import com.lwx.forgeborneodyssey.items.softmetalbillets.AbstractSoftMetalBilletItem;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirePitBlockEntity extends BlockEntity {

    /**
     * 灶膛容量：能存的总燃烧时间上限 = 4 份煤/木炭（6400 刻 = 320 秒）。
     * 火塘只是地上一个浅坑，塞不下整组燃料；顺带堵住「一次倒一组煤能烧一个多小时」，
     * 以及洒水制炭按 fuelTime/75 折炭块那个口子。要放宽/收紧就改这一个数。
     */
    public static final int MAX_FUEL_TIME = 6400;

    /**
     * 贵金属碎料：一块坯料按 90 克算，攒够一块就在塘里化开。
     * 金和银不进熔炼炉——那炉子只有铜、锡、铅三条流道，贵金属只能在自己塘里回炉。
     */
    public static final int PRECIOUS_BILLET_G = 90;

    /** 化开一块贵金属坯料要烧多久（240 刻 = 12 秒）。 */
    public static final int PRECIOUS_MELT_TICKS = 240;

    /** 一口塘最多先攒两块坯料的量，免得把整背包碎渣都塞进去。 */
    public static final int PRECIOUS_CAP_G = 180;

    private ItemStack storedItem = ItemStack.EMPTY;
    private ItemStack fuelItem = ItemStack.EMPTY;  // 当前燃料物品
    private int fuelTime = 0;  // 当前燃料剩余时间（tick）
    private int maxFuelTime = 0;  // 最大燃料时间
    /** 村落火塘：生成时就点着的长明火种，不耗柴、不会自己熄灭（玩家浇水/铲子仍能灭掉）。 */
    private boolean villageHearth = false;
    
    // 烧制相关数据
    private int smeltingTime = 0;  // 当前烧制时间（tick）
    private int maxSmeltingTime = 200;  // 最大烧制时间（tick，默认 10 秒）
    private boolean isSmelting = false;  // 是否正在烧制
    private ItemStack smeltResult = ItemStack.EMPTY;  // 这一炉的产物（坯料软化或原版烧炼结果）
    
    // 烹饪相关数据
    private int cookingTime = 0;   // 当前烹饪时间（tick）
    private int maxCookingTime = 200; // 最大烹饪时间（tick）
    private boolean isCooking = false; // 是否正在烹饪

    // 贵金属碎料：金银碎片不进熔炼炉，攒在塘里按克重化成坯料
    private int goldGramG = 0;
    private int silverGramG = 0;
    private int preciousMeltTicks = 0;   // 正在化开的进度（刻）
    private int preciousMetal = 0;       // 0 没有，1 金，2 银

    // 架进火塘里的陶鬲：存在火塘方块实体里，三足直接踩在塘底炭灰上（不再浮在上方一格）
    private boolean hasLi = false;
    private ItemStack liContents = ItemStack.EMPTY;
    private int liCookTime = 0;
    private int liCookTotal = 0;
    
    // 金属坯料到软化坯料的映射关系
    private static final Map<Class<? extends AbstractMetalBilletItem>, Item> SMELTING_MAP = new HashMap<>() {{
        put(com.lwx.forgeborneodyssey.items.metalbillets.CopperBilletItem.class, ModItems.SOFT_COPPER_BILLET.get());
    }};

    public FirePitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FIRE_PIT_BLOCK_ENTITY.get(), pos, state);
    }
    
    // 燃料相关方法
    
    public boolean hasFuel() {
        return fuelTime > 0;
    }
    
    public int getFuelTime() {
        return fuelTime;
    }
    
    public int getMaxFuelTime() {
        return maxFuelTime;
    }
    
    public float getFuelProgress() {
        return maxFuelTime > 0 ? (float) fuelTime / maxFuelTime : 0.0f;
    }
    
    /**
     * 添一份燃料。返回 false 表示这一份塞不进灶膛（会超出 {@link #MAX_FUEL_TIME}），调用方不该扣玩家物品。
     * 燃料按总燃烧时间累计，不同类型的燃料混着添也只加时间。
     */
    public boolean addFuel(ItemStack fuelStack, int burnTime) {
        if (burnTime <= 0 || fuelTime + burnTime > MAX_FUEL_TIME) {
            return false;
        }
        // 如果是第一次添加燃料，保存燃料物品
        if (fuelItem.isEmpty()) {
            fuelItem = fuelStack.copy();
            fuelItem.setCount(1);
        }
        // 不同类型的燃料也可以混合添加，只累加燃烧时间
        
        fuelTime += burnTime;
        maxFuelTime = MAX_FUEL_TIME;  // 有了上限，进度条读的就是「这个坑还满不满」
        setChanged();
        return true;
    }

    /** 这一份燃料塞不塞得进去：容不下就整份拒收，不做「烧一半」的折算。 */
    public boolean canAddFuel(int burnTime) {
        return burnTime > 0 && fuelTime + burnTime <= MAX_FUEL_TIME;
    }

    /** 灶膛里还能装多少刻的火。 */
    public int getFuelRoom() {
        return Math.max(0, MAX_FUEL_TIME - fuelTime);
    }
    
    public void consumeFuel() {
        if (fuelTime > 0 && !fuelItem.isEmpty()) {
            fuelTime--;
            if (fuelTime <= 0) {
                // 消耗一个燃料物品
                fuelItem.shrink(1);
                if (fuelItem.isEmpty()) {
                    maxFuelTime = 0;
                }
            }
            setChanged();
        }
    }
    
    public ItemStack getFuelItem() {
        return fuelItem;
    }
    
    public void clearFuel() {
        fuelItem = ItemStack.EMPTY;
        fuelTime = 0;
        maxFuelTime = 0;
        setChanged();
    }

    public boolean isVillageHearth() {
        return villageHearth;
    }

    /** 标成村落火塘并填满干柴。只在世界生成 / 调试指令里调用。 */
    public void setVillageHearth(boolean hearth) {
        villageHearth = hearth;
        if (hearth) {
            refillHearthFuel();
        }
        setChanged();
    }

    /** 火种保底燃料：满膛干柴（fuelTime=MAX_FUEL_TIME），供客户端进度条与洒水制炭判定读取。 */
    public void refillHearthFuel() {
        ItemStack wood = new ItemStack(com.lwx.forgeborneodyssey.core.registration.ModItems.FIREWOOD.get());
        fuelItem = wood;
        fuelItem.setCount(1);
        fuelTime = MAX_FUEL_TIME;
        maxFuelTime = MAX_FUEL_TIME;
        setChanged();
    }
    
    /**
     * 获取物品的燃烧时间
     */
    public static int getBurnTime(ItemStack itemStack) {
        if (itemStack.isEmpty()) return 0;

        // 火的账只有一张：FuelTimes 表里有的东西，坑里和炉子里烧得一样久。
        int known = FuelTimes.of(itemStack);
        if (known > 0) return known;

        // 木制品等其余燃料统一使用原版熔炉燃烧时间。
        // 单个物品比灶膛还耐烧时（岩浆桶 20000 刻）按满膛计，否则「灶膛塞满」会在一口空坑上报出来。
        return Math.min(ForgeHooks.getBurnTime(itemStack, null), MAX_FUEL_TIME);
    }

    /**
     * 洒水制炭只认木质燃料：木、板、树枝、木棍。
     * 树叶、干草、脂、麻绳在坑里烧得着，但浇不出炭——否则一把草茎也能「烧成炭」太荒唐。
     */
    public static boolean isCharcoalSource(ItemStack itemStack) {
        if (itemStack.isEmpty()) return false;
        return itemStack.is(ModItems.FLEXIBLE_BRANCH.get())
                || itemStack.is(Items.STICK)
                || itemStack.is(ItemTags.LOGS)
                || itemStack.is(ItemTags.PLANKS);
    }
    
    // 烧制相关的方法
    
    public int getSmeltingTime() {
        return smeltingTime;
    }
    
    public int getMaxSmeltingTime() {
        return maxSmeltingTime;
    }
    
    public boolean isSmelting() {
        return isSmelting;
    }
    
    public float getSmeltingProgress() {
        return maxSmeltingTime > 0 ? (float) smeltingTime / maxSmeltingTime : 0.0f;
    }
    
    // 烹饪相关的方法
    
    public int getCookingTime() {
        return cookingTime;
    }
    
    public int getMaxCookingTime() {
        return maxCookingTime;
    }
    
    public boolean isCooking() {
        return isCooking;
    }
    
    public float getCookingProgress() {
        return maxCookingTime > 0 ? (float) cookingTime / maxCookingTime : 0.0f;
    }
    
    public void startSmelting() {
        if (!storedItem.isEmpty() && canPlaceItem(storedItem) && !isSmelting) {
            isSmelting = true;
            smeltingTime = 0;
            
            // 播放开始烧制的音效 - 使用火焰声音
            if (level != null && !level.isClientSide) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, 
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 1.0f);
            }
            
            setChanged();
        }
    }
    
    public void startCooking() {
        if (!storedItem.isEmpty() && canPlaceItem(storedItem) && FoodCookingRecipes.canBeCooked(storedItem) && !isCooking) {
            isCooking = true;
            cookingTime = 0;
            maxCookingTime = FoodCookingRecipes.getCookingTime(storedItem);
            
            // 播放开始烹饪的音效 - 使用营火声音
            if (level != null && !level.isClientSide) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.CAMPFIRE_CRACKLE, 
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.3f, 1.2f);
            }
            
            setChanged();
        }
    }
    
    public void stopSmelting() {
        isSmelting = false;
        smeltingTime = 0;
        setChanged();
    }
    
    public void stopCooking() {
        isCooking = false;
        cookingTime = 0;
        setChanged();
    }

    /** 金银碎片：一片按它自己的实际克重攒着，攒够一块坯料（90 克）再化。 */
    public static boolean isPreciousFragment(ItemStack stack) {
        return stack.is(ModItems.GOLD_FRAGMENT.get()) || stack.is(ModItems.SILVER_FRAGMENT.get());
    }

    /** 一片碎金银的实际克数：石砧上掉下来的按 NBT 记重，没记重的按四克算。 */
    public static int preciousMassG(ItemStack stack) {
        double grams = QualityHelper.getWeightGrams(stack);
        if (grams >= 1.0D) return (int) Math.round(grams);
        return 4;
    }

    /** 往塘里丢一片碎金银。攒满两块坯料的量就不再收。 */
    public boolean addPreciousFragment(ItemStack stack) {
        int mass = preciousMassG(stack);
        if (stack.is(ModItems.GOLD_FRAGMENT.get())) {
            if (goldGramG + mass > PRECIOUS_CAP_G) return false;
            goldGramG += mass;
        } else if (stack.is(ModItems.SILVER_FRAGMENT.get())) {
            if (silverGramG + mass > PRECIOUS_CAP_G) return false;
            silverGramG += mass;
        } else {
            return false;
        }
        setChanged();
        return true;
    }

    public int goldGramG() {
        return goldGramG;
    }

    public int silverGramG() {
        return silverGramG;
    }

    public int preciousMeltTicks() {
        return preciousMeltTicks;
    }

    /** 0 = 塘里没有在化的，1 = 金，2 = 银。 */
    public int preciousMetal() {
        return preciousMetal;
    }

    /** 塘里还没化的碎料原样倒回去（一片最多四十五克，跟石砧上掉下来的一片差不多）。 */
    public List<ItemStack> takePreciousStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        stacks.addAll(cutPrecious(ModItems.GOLD_FRAGMENT.get(), goldGramG));
        stacks.addAll(cutPrecious(ModItems.SILVER_FRAGMENT.get(), silverGramG));
        goldGramG = 0;
        silverGramG = 0;
        preciousMeltTicks = 0;
        preciousMetal = 0;
        setChanged();
        return stacks;
    }

    private static List<ItemStack> cutPrecious(Item fragment, int grams) {
        List<ItemStack> stacks = new ArrayList<>();
        int left = grams;
        while (left > 0) {
            int part = Math.min(45, left);
            if (left - part > 0 && left - part < 4) part = left;
            ItemStack piece = new ItemStack(fragment);
            QualityHelper.setWeightGrams(piece, part);
            stacks.add(piece);
            left -= part;
        }
        return stacks;
    }
    
    public void updateProcessing() {
        if (level == null) return;
        
        BlockState state = getBlockState();
        boolean isLit = state.hasProperty(FirePitBlock.LIT) && state.getValue(FirePitBlock.LIT);
        boolean hasFuel = hasFuel();
        
        // 如果正在燃烧，消耗燃料
        if (isLit) {
            if (villageHearth) {
                // 村落火塘是长明火种：不烧柴，燃料槽常满，也不会自己熄灭
                if (fuelTime < MAX_FUEL_TIME || fuelItem.isEmpty()) {
                    refillHearthFuel();
                }
            } else if (hasFuel) {
                // 在消耗燃料前保存燃料类型用于灰烬掉落
                Item fuelType = !fuelItem.isEmpty() ? fuelItem.getItem() : null;
                
                consumeFuel();
                
                // 燃料耗尽后熄灭火焰并重置 HAS_FUEL 状态
                if (!hasFuel()) {
                    level.setBlock(worldPosition, state.setValue(FirePitBlock.LIT, Boolean.valueOf(false)).setValue(FirePitBlock.HAS_FUEL, Boolean.valueOf(false)), 11);
                    
                    // 使火塘中的物品掉落
                    if (!storedItem.isEmpty()) {
                        net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), storedItem);
                        storedItem = ItemStack.EMPTY;
                        setChanged();
                    }
                    
                    // 根据燃料类型掉落灰烬
                    if (fuelType != null) {
                        int ashCount = getAshDropAmount(fuelType);
                        if (ashCount > 0) {
                            net.minecraft.world.Containers.dropItemStack(
                                level, 
                                worldPosition.getX(), 
                                worldPosition.getY(), 
                                worldPosition.getZ(), 
                                new ItemStack(com.lwx.forgeborneodyssey.core.registration.ModItems.ASH.get(), ashCount)
                            );
                        }
                    }
                    
                    isLit = false;
                }
            } else {
                // 没有燃料但被点燃了（异常情况），立即熄灭
                level.setBlock(worldPosition, state.setValue(FirePitBlock.LIT, Boolean.valueOf(false)), 11);
                isLit = false;
            }
        }
        
        // 合范预热：火塘只管把它烤热，不烧成、不耗料。史实里浇注前就是这么把范烘到热透的。
        if (isLit && !storedItem.isEmpty() && storedItem.is(com.lwx.forgeborneodyssey.core.registration.ModItems.JOINED_MOLD.get())) {
            float heat = com.lwx.forgeborneodyssey.items.BronzeCasting.getMoldHeat(storedItem, level.getGameTime());
            if (heat < PREHEAT_TARGET) {
                com.lwx.forgeborneodyssey.items.BronzeCasting.setMoldHeat(storedItem,
                        Math.min(PREHEAT_TARGET, heat + PREHEAT_RATE), level.getGameTime());
                setChanged();
                // 每 2 秒报一次：现在多少度、体感如何、离 400 ℃ 还差几秒。
                // 不报的话玩家只能盯着一个不会变的方块看，不知道到底烤上没有。
                // 刚够 250 ℃ 那一 tick 只报「够热了」，不再叠一条周期状态行——
                // 两条进的是同一条 actionbar，叠进去只会后一条盖掉前一条。
                if (heat < MOLD_READY && heat + PREHEAT_RATE >= MOLD_READY) {
                    reportPreheat(Math.min(PREHEAT_TARGET, heat + PREHEAT_RATE), true);
                    level.playSound(null, worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6F, 1.15F);
                } else if (level.getGameTime() % 40 == 0) {
                    reportPreheat(heat, false);
                }
                // 范周围的火星：不看文字也知道它在烤火塘
                if (level.getGameTime() % 10 == 0) {
                    level.addParticle(ParticleTypes.FLAME,
                            worldPosition.getX() + 0.2D + level.getRandom().nextDouble() * 0.6D,
                            worldPosition.getY() + 0.85D,
                            worldPosition.getZ() + 0.2D + level.getRandom().nextDouble() * 0.6D,
                            0.0D, 0.02D, 0.0D);
                }
            }
        }

        // 检查是否可以开始烧制（金属坯料软化，或者任何原版烧炼配方）
        if (isLit && !storedItem.isEmpty() && !isSmelting && !isCooking
                && !FoodCookingRecipes.canBeCooked(storedItem)) {
            if (storedItem.getItem() instanceof AbstractMetalBilletItem) {
                startSmelting();
            } else {
                ItemStack firePitResult = findFirePitResult(storedItem);
                if (!firePitResult.isEmpty()) {
                    smeltResult = firePitResult;
                    startSmelting();
                }
            }
        }
        
        // 检查是否可以开始烹饪（食物）
        if (isLit && !storedItem.isEmpty() && FoodCookingRecipes.canBeCooked(storedItem) && !isCooking) {
            startCooking();
        }
        
        // 如果火塘熄灭了，停止所有处理
        if (!isLit) {
            if (isSmelting) stopSmelting();
            if (isCooking) stopCooking();
        }

        // 贵金属碎料攒够了就化：一块坯料 90 克，塘里得空着（化出来的坯料还要人拿钳子夹走）
        if (isLit && storedItem.isEmpty() && !isSmelting && !isCooking) {
            int metal = goldGramG >= PRECIOUS_BILLET_G ? 1 : (silverGramG >= PRECIOUS_BILLET_G ? 2 : 0);
            if (metal == 0) {
                preciousMeltTicks = 0;
                preciousMetal = 0;
            } else {
                if (preciousMetal != metal) {
                    preciousMetal = metal;
                    preciousMeltTicks = 0;
                }
                preciousMeltTicks++;
                if (!level.isClientSide && preciousMeltTicks % 40 == 0) {
                    level.playSound(null, worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.45F, 1.3F);
                }
                if (preciousMeltTicks >= PRECIOUS_MELT_TICKS) {
                    if (metal == 1) goldGramG -= PRECIOUS_BILLET_G;
                    else silverGramG -= PRECIOUS_BILLET_G;
                    ItemStack billet = new ItemStack(metal == 1 ? ModItems.GOLD_BILLET.get() : ModItems.SILVER_BILLET.get());
                    QualityHelper.setWeightGrams(billet, PRECIOUS_BILLET_G);
                    setStoredItem(billet);
                    preciousMeltTicks = 0;
                    preciousMetal = 0;
                    if (!level.isClientSide) {
                        level.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.15F);
                    }
                }
            }
        }
        
        // 更新烧制进度
        if (isSmelting && isLit) {
            smeltingTime++;
            
            // 检查是否烧制完成
            if (smeltingTime >= maxSmeltingTime) {
                finishSmelting();
            }
        }
        
        // 更新烹饪进度
        if (isCooking && isLit) {
            cookingTime++;
            
            // 检查是否烹饪完成
            if (cookingTime >= maxCookingTime) {
                finishCooking();
            }
        }
        
        // 架在塘里的陶鬲：用同一套烹饪表把里面的生食煮熟（火一停进度就停住，不倒退）
        tickLi(isLit);

        if (isSmelting || isCooking) {
            setChanged();
        }
    }

    // ===== 架进火塘的陶鬲 =====

    /** 火塘里是否架着一口陶鬲。 */
    public boolean hasLi() {
        return hasLi;
    }

    /** 陶鬲里正盛着的东西（生食 / 熟食）。 */
    public ItemStack getLiContents() {
        return liContents;
    }

    public void attachLi() {
        hasLi = true;
        liContents = ItemStack.EMPTY;
        liCookTime = 0;
        liCookTotal = 0;
        setChanged();
        sync();
    }

    /** 取下陶鬲（内容物需由调用方先取空）。 */
    public void detachLi() {
        hasLi = false;
        liContents = ItemStack.EMPTY;
        liCookTime = 0;
        liCookTotal = 0;
        setChanged();
        sync();
    }

    /** 陶鬲还能不能再塞一份这种食物：只收同一种，按该物品的堆叠上限封顶。 */
    public boolean liHasRoomFor(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (liContents.isEmpty()) return true;
        return ItemStack.isSameItemSameTags(liContents, stack) && liContents.getCount() < liContents.getMaxStackSize();
    }

    public boolean liInsertOne(ItemStack from) {
        if (!liHasRoomFor(from)) return false;
        if (liContents.isEmpty()) {
            liContents = from.copy();
            liContents.setCount(1);
            liCookTime = 0;
            liCookTotal = 0;
        } else {
            liContents.grow(1);
        }
        setChanged();
        sync();
        return true;
    }

    public ItemStack liTakeOne() {
        if (liContents.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = liContents.copy();
        out.setCount(1);
        liContents.shrink(1);
        if (liContents.isEmpty()) {
            liContents = ItemStack.EMPTY;
            liCookTime = 0;
            liCookTotal = 0;
        }
        setChanged();
        sync();
        return out;
    }

    public ItemStack liTakeAll() {
        ItemStack out = liContents;
        liContents = ItemStack.EMPTY;
        liCookTime = 0;
        liCookTotal = 0;
        setChanged();
        sync();
        return out;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void tickLi(boolean lit) {
        if (!hasLi || liContents.isEmpty()) return;
        if (!lit || !FoodCookingRecipes.canBeCooked(liContents)) return;
        if (liCookTotal <= 0) {
            liCookTotal = FoodCookingRecipes.getCookingTime(liContents);
            if (liCookTotal > 0) {
                level.playSound(null, worldPosition, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F, 1.2F);
            }
        }
        liCookTime++;
        if (liCookTime >= liCookTotal) {
            ItemStack cooked = FoodCookingRecipes.getCookedResult(liContents);
            if (!cooked.isEmpty()) {
                cooked = cooked.copy();
                cooked.setCount(liContents.getCount()); // 整份同种生食一起熟，件数不能丢
                liContents = cooked;
                liCookTime = 0;
                liCookTotal = 0;
                setChanged();
                sync();
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.4F);
            } else {
                liCookTime = 0;
                liCookTotal = 0;
            }
        }
    }
    
    private void finishSmelting() {
        if (storedItem.getItem() instanceof AbstractMetalBilletItem metalBillet) {
            Item softBilletItem = SMELTING_MAP.get(metalBillet.getClass());
            smeltResult = softBilletItem == null ? ItemStack.EMPTY : new ItemStack(softBilletItem, storedItem.getCount());
            if (softBilletItem != null) {
                ItemStack softBillet = new ItemStack(softBilletItem, storedItem.getCount());
                
                // 复制原金属坯料的质量标签到软化坯料
                if (metalBillet instanceof com.lwx.forgeborneodyssey.items.metalbillets.AbstractMetalBilletItem) {
                    com.lwx.forgeborneodyssey.items.metalbillets.AbstractMetalBilletItem.Quality quality = 
                        ((com.lwx.forgeborneodyssey.items.metalbillets.AbstractMetalBilletItem) metalBillet).getQuality(storedItem);
                    
                    // 为软化坯料设置相同的质量
                    if (softBilletItem instanceof com.lwx.forgeborneodyssey.items.softmetalbillets.AbstractSoftMetalBilletItem) {
                        com.lwx.forgeborneodyssey.items.softmetalbillets.AbstractSoftMetalBilletItem softBilletItemInstance = 
                            (com.lwx.forgeborneodyssey.items.softmetalbillets.AbstractSoftMetalBilletItem) softBilletItem;
                        softBilletItemInstance.setQuality(softBillet, quality);
                    }
                }

                QualityHelper.inheritQuality(softBillet, storedItem);

                setStoredItem(softBillet);
                
                // 停止烧制
                stopSmelting();
                
                // 播放完成音效 - 使用铁砧使用音效
                if (level != null && !level.isClientSide) {
                    level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.SMITHING_TABLE_USE, 
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.2f);
                }
            }
            smeltResult = ItemStack.EMPTY;
            return;
        }

        // 原版烧炼配方（黏土、砂、原木等）：火塘本身就是最早的炉子
        if (!smeltResult.isEmpty()) {
            ItemStack out = smeltResult.copy();
            out.setCount(storedItem.getCount());
            QualityHelper.inheritQuality(out, storedItem);
            setStoredItem(out);
            stopSmelting();
            if (level != null && !level.isClientSide) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.CAMPFIRE_CRACKLE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.0f);
            }
        }
        smeltResult = ItemStack.EMPTY;
    }

    /**
     * 查这一件物品在火塘里能烧成什么：先看是不是原版烧炼配方。
     * 这样熔炉能做的事火塘都能做，玩家不必再造熔炉。
     */
    /**
     * 火塘在露天的明火上真正能做的转化。
     * 现在只登记"确实只要一堆明火就能成"的东西；烧陶、烧砖、烧石灰、烧炭、化矿石、
     * 烧玻璃都不在这里——那些要竖穴窑、木炭窑、焙烧堆或熔炼炉，后期再补生产途径。
     */
    private static final Map<Item, Item> FIRE_PIT_DIRECT = new HashMap<>();

    public ItemStack findFirePitResult(ItemStack input) {
        if (input.isEmpty()) return ItemStack.EMPTY;
        Item out = FIRE_PIT_DIRECT.get(input.getItem());
        return out == null ? ItemStack.EMPTY : new ItemStack(out, input.getCount());
    }
    
    private void finishCooking() {
        ItemStack cookedItem = FoodCookingRecipes.getCookedResult(storedItem);
        if (!cookedItem.isEmpty()) {
            QualityHelper.inheritQuality(cookedItem, storedItem);
            setStoredItem(cookedItem);
            
            // 停止烹饪
            stopCooking();
            
            // 播放烹饪完成音效 - 使用营火噼啪声
            if (level != null && !level.isClientSide) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.CAMPFIRE_CRACKLE, 
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.0f);
            }
        }
    }
    
    /**
     * 根据燃料类型获取灰烬掉落数量
     */
    private int getAshDropAmount(Item fuelItem) {
        // 煤炭/木炭：掉落 2-3 个灰烬
        if (fuelItem == Items.COAL || fuelItem == Items.CHARCOAL) {
            return level.random.nextInt(2) + 2;
        }
        // 烈焰棒：掉落 1-2 个灰烬
        if (fuelItem == Items.BLAZE_ROD) {
            return level.random.nextInt(2) + 1;
        }
        // 木头/木板等木制燃料：掉落 1-2 个灰烬
        if (ForgeHooks.getBurnTime(new ItemStack(fuelItem), null) > 0) {
            return level.random.nextInt(2) + 1;
        }
        // 其他燃料：保底掉落 1 个灰烬
        return 1;
    }

    public ItemStack getStoredItem() {
        return storedItem;
    }

    public void setStoredItem(ItemStack stack) {
        if (!stack.isEmpty()) {
            QualityHelper.ensurePhysicalWeight(stack);
        }
        this.storedItem = stack;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** 合范预热到多少度停手、每刻升多少。温和 200、常见 200~300、较高的到 400~500。 */
    public static final float PREHEAT_TARGET = 400.0F;
    public static final float PREHEAT_RATE = 10.0F;
    /** 够 250 ℃ 就能浇：史实里温和预热约 200、常见 200~300、较高 400~500。 */
    public static final float MOLD_READY = 250.0F;

    /**
     * 报一句范的现状：既给数字（还差几秒到目标），也给体感——古匠就是靠靠近时的热辐射判断的，
     * 所以「靠上去手背发烫」这句比温度计好用。
     * ready=true 是刚够 250 ℃ 那一刻的一声；之后 250~400 区间改说「已够浇」，
     * 不再说「还差 N 秒到 400」——否则同一句提示里前一半说够了、后一半说还没到，自相矛盾。
     * 另外：周期状态行只借道、不占道，玩家刚被别的一次性提示压住时（ActionBarGate）就不往外发。
     */
    private void reportPreheat(float heat, boolean ready) {
        if (level == null) return;
        int now = Math.round(heat);
        Component msg;
        if (ready) {
            msg = Component.translatable("message.forgeborneodyssey.fire_pit.mold_ready", now);
        } else {
            int left = Math.max(0, (int) Math.ceil((PREHEAT_TARGET - heat) / (PREHEAT_RATE * 20.0F)));
            String key = heat >= MOLD_READY
                    ? "message.forgeborneodyssey.fire_pit.mold_pourable"
                    : "message.forgeborneodyssey.fire_pit.mold_heating";
            // 参数顺序必须和 lang 里一致：温度、体感、还差几秒
            msg = Component.translatable(key, now, Component.translatable(feelKey(heat)), left);
        }
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(worldPosition).inflate(8.0D))) {
            if (ActionBarGate.isMuted(player)) continue;
            player.displayClientMessage(msg, true);
        }
    }

    /** 体感分档：凉 / 温热 / 发烫能浇 / 烫得站不住。 */
    private static String feelKey(float heat) {
        if (heat < 100.0F) return "message.forgeborneodyssey.fire_pit.feel.cold";
        if (heat < MOLD_READY) return "message.forgeborneodyssey.fire_pit.feel.warm";
        if (heat < 330.0F) return "message.forgeborneodyssey.fire_pit.feel.hot";
        return "message.forgeborneodyssey.fire_pit.feel.scalding";
    }

    public boolean canPlaceItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        
        // 检查是否为金属坯料（包括普通和软化坯料）
        if (stack.getItem() instanceof AbstractMetalBilletItem || stack.getItem() instanceof AbstractSoftMetalBilletItem) {
            // 排除金胚料和银胚料
            if (stack.is(ModItems.GOLD_BILLET.get()) || stack.is(ModItems.SILVER_BILLET.get())) {
                return false;
            }
            return true;
        }
        
        // 合范也能放上来——不是烧，是预热
        if (stack.is(com.lwx.forgeborneodyssey.core.registration.ModItems.JOINED_MOLD.get())) return true;

        // 检查是否为食物；面团本身不可生吃，但能烙成饼，所以也收
        if (stack.getItem().isEdible() || FoodCookingRecipes.canBeCooked(stack)) return true;

        // 明火就能做的少数转化（目前表是空的，留给后期）
        return !findFirePitResult(stack).isEmpty();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!storedItem.isEmpty()) {
            tag.put("Item", storedItem.save(new CompoundTag()));
        }
        // 保存燃料状态
        if (!fuelItem.isEmpty()) {
            tag.put("FuelItem", fuelItem.save(new CompoundTag()));
        }
        tag.putInt("FuelTime", fuelTime);
        tag.putInt("MaxFuelTime", maxFuelTime);
        tag.putBoolean("VillageHearth", villageHearth);
        // 保存烹饪状态
        tag.putInt("CookingTime", cookingTime);
        tag.putInt("MaxCookingTime", maxCookingTime);
        tag.putBoolean("IsCooking", isCooking);
        // 保存烧制状态
        tag.putInt("SmeltingTime", smeltingTime);
        tag.putBoolean("IsSmelting", isSmelting);
        // 保存塘里攒着的贵金属碎料
        tag.putInt("GoldG", goldGramG);
        tag.putInt("SilverG", silverGramG);
        tag.putInt("PreciousMeltTicks", preciousMeltTicks);
        tag.putInt("PreciousMetal", preciousMetal);
        // 架在塘里的陶鬲（含内容物与烹饪进度）
        tag.putBoolean("HasLi", hasLi);
        if (!liContents.isEmpty()) {
            tag.put("LiContents", liContents.save(new CompoundTag()));
        }
        tag.putInt("LiCookTime", liCookTime);
        tag.putInt("LiCookTotal", liCookTotal);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        storedItem = tag.contains("Item") ? ItemStack.of(tag.getCompound("Item")) : ItemStack.EMPTY;
        // 加载燃料状态
        fuelItem = tag.contains("FuelItem") ? ItemStack.of(tag.getCompound("FuelItem")) : ItemStack.EMPTY;
        // 旧存档可能把整组煤都烧进去了，读进来先按现在的容量削平，不让它继续烧一个多小时
        fuelTime = Math.min(tag.getInt("FuelTime"), MAX_FUEL_TIME);
        maxFuelTime = Math.min(tag.getInt("MaxFuelTime"), MAX_FUEL_TIME);
        villageHearth = tag.getBoolean("VillageHearth");
        // 加载烹饪状态
        cookingTime = tag.getInt("CookingTime");
        maxCookingTime = tag.getInt("MaxCookingTime");
        isCooking = tag.getBoolean("IsCooking");
        // 加载烧制状态
        smeltingTime = tag.getInt("SmeltingTime");
        isSmelting = tag.getBoolean("IsSmelting");
        // 加载塘里攒着的贵金属碎料
        goldGramG = tag.getInt("GoldG");
        silverGramG = tag.getInt("SilverG");
        preciousMeltTicks = tag.getInt("PreciousMeltTicks");
        preciousMetal = tag.getInt("PreciousMetal");
        hasLi = tag.getBoolean("HasLi");
        liContents = tag.contains("LiContents") ? ItemStack.of(tag.getCompound("LiContents")) : ItemStack.EMPTY;
        liCookTime = tag.getInt("LiCookTime");
        liCookTotal = tag.getInt("LiCookTotal");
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
}