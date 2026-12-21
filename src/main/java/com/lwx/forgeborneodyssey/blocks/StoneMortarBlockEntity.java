package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 石臼：一块凿出凹坑的石头，配一根杵，靠上下捣击把东西捣碎、脱壳。
 *
 * <p>为什么要有它：模组里的"碎"一直只有两条路——石砧上拿锤子敲（管矿石），磨盘上加水磨（管刃口、砂、石灰岩）。
 * 而"舂"是第三种活：上下捣、不必加水、可以多料配着捣。夏代的谷子去壳、草药捣烂都是杵臼干的，
 * 臼杵也早于旋转磨盘——所以面粉这道口子现在要从臼里过一遍：谷子先舂成净谷，磨盘才磨得出粉。
 */
public class StoneMortarBlockEntity extends BlockEntity {

    /** 臼里最多同时放几件料。 */
    public static final int MAX_CHARGE = 3;
    /** 舂谷要几下。 */
    public static final int POUNDS_GRAIN = 4;
    /** 捣药要几下（两份纤维 + 一朵花，得捣得久些才成糊）。 */
    public static final int POUNDS_POULTICE = 5;
    /** 骨头捣成骨粉要几下（骨头硬，多捣两下）。 */
    public static final int POUNDS_BONE = 6;
    /** 碎陶片捣成碎陶砂要几下。 */
    public static final int POUNDS_SHARD = 4;
    /** 面粉兑水揉成团要几下。 */
    public static final int POUNDS_DOUGH = 5;
    /** 兑水用的容器：皮囊、陶水罐。 */
    public static final TagKey<Item> WATER_CONTAINERS = TagKey.create(Registries.ITEM,
            new ResourceLocation("forgeborneodyssey", "water_containers"));

    /**
     * 一道捣活的定义：逐件列出用料（标签也逐件列，方便按件匹配），捣够 {@code pounds} 下出 {@code outputs}。
     *
     * <p>用"逐件"而不是"用料 + 数量"，是因为臼里最多三件料，凑不出多复杂的花样，
     * 逐件列出反而让匹配与 JEI 展示都直白：两件草纤维就是两条 Ingredient。
     */
    public record PoundJob(List<Ingredient> inputs, int pounds, List<ItemStack> outputs,
                           boolean needsWater) {
        public PoundJob(List<Ingredient> inputs, int pounds, List<ItemStack> outputs) {
            this(inputs, pounds, outputs, false);
        }
    }

    /** 捣活的表。这里加一行，方块、JEI、渲染都跟着走。 */
    public static final List<PoundJob> JOBS = List.of(
            // 舂谷：谷子 → 净谷 + 稻壳（稻壳是既有燃料链的料）
            new PoundJob(
                    List.of(Ingredient.of(Items.WHEAT)),
                    POUNDS_GRAIN,
                    List.of(new ItemStack(ModItems.HULLED_GRAIN.get(), 1),
                            new ItemStack(ModItems.RICE_HUSK.get(), 1))),
            // B2 作物线：粟粒 / 黍粒 / 稻谷 也走同一道舂谷活，出净谷 + 谷壳
            new PoundJob(
                    List.of(Ingredient.of(ModItems.MILLET_GRAIN.get())),
                    POUNDS_GRAIN,
                    List.of(new ItemStack(ModItems.HULLED_GRAIN.get(), 1),
                            new ItemStack(ModItems.RICE_HUSK.get(), 1))),
            new PoundJob(
                    List.of(Ingredient.of(ModItems.BROOMCORN_MILLET_GRAIN.get())),
                    POUNDS_GRAIN,
                    List.of(new ItemStack(ModItems.HULLED_GRAIN.get(), 1),
                            new ItemStack(ModItems.RICE_HUSK.get(), 1))),
            new PoundJob(
                    List.of(Ingredient.of(ModItems.PADDY.get())),
                    POUNDS_GRAIN,
                    List.of(new ItemStack(ModItems.HULLED_GRAIN.get(), 1),
                            new ItemStack(ModItems.RICE_HUSK.get(), 1))),
            // 捣药：草纤维两份 + 花一朵 → 草药敷料（原先是网格配方借石锤捣）
            new PoundJob(
                    List.of(Ingredient.of(ModItems.GRASS_FIBER.get()),
                            Ingredient.of(ModItems.GRASS_FIBER.get()),
                            Ingredient.of(ItemTags.SMALL_FLOWERS)),
                    POUNDS_POULTICE,
                    List.of(new ItemStack(ModItems.HERB_POULTICE.get(), 1))),
            // 捣骨：骨头 → 骨粉（骨头硬，敲不断但能舂碎；骨粉下地当肥，也能掺进陶土当瘦化剂）
            new PoundJob(
                    List.of(Ingredient.of(Items.BONE)),
                    POUNDS_BONE,
                    List.of(new ItemStack(Items.BONE_MEAL, 3))),
            // 捣陶片：碎陶片 → 碎陶砂（掺和料）：窑里烧坏的陶片砸碎了掺进泥料，顶住开裂
            new PoundJob(
                    List.of(Ingredient.of(ModItems.KILN_WASTE_SHARD.get())),
                    POUNDS_SHARD,
                    List.of(new ItemStack(ModItems.TEMPER_GROG.get(), 1))),
            // 和面：臼里先倒进水，再放面粉 → 面团（水是倒进来的，不是把整只皮囊塞进去）
            new PoundJob(
                    List.of(Ingredient.of(ModItems.FLOUR.get())),
                    POUNDS_DOUGH,
                    List.of(new ItemStack(ModItems.DOUGH.get(), 1)),
                    true)
    );

    private final List<ItemStack> charge = new ArrayList<>();
    private int pounds = 0;
    /** 上一次捣的时间戳（游戏刻）：客户端靠它算杵抬起来的高度，-1 表示还没捣过。 */
    private long poundTime = -1L;
    /** 臼里有没有倒过水：和面这类活要先有水。 */
    private boolean wet = false;

    public StoneMortarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.STONE_MORTAR_BLOCK_ENTITY.get(), pos, state);
    }

    public boolean wet() {
        return wet;
    }

    /** 往里倒一份水；已经有水就不重复加。 */
    public boolean pourWater() {
        if (wet) {
            return false;
        }
        wet = true;
        setChanged();
        sync();
        return true;
    }

    /** 这件东西能不能往臼里放。 */
    public static boolean isPoundable(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (PoundJob job : JOBS) {
            for (Ingredient ingredient : job.inputs()) {
                if (ingredient.test(stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 臼里现有料 + 再放一件，还凑不凑得出某道捣活（凑不出就不许放，免得多塞一件把活儿堵死）。 */
    public boolean canAccept(ItemStack stack) {
        if (charge.size() >= MAX_CHARGE || !isPoundable(stack)) {
            return false;
        }
        List<ItemStack> trial = new ArrayList<>(charge);
        trial.add(stack.copyWithCount(1));
        return jobFor(trial, wet) != null || startsSomeJob(trial);
    }

    /**
     * 手上这几件是不是某道活的前半截（还差几件才凑齐）。多料的活（捣药要三件）
     * 得先放第一件、第二件，件数没齐之前凑不出成品活，所以这里只要求“能逐件对得上、且不超件数”。
     */
    private static boolean startsSomeJob(List<ItemStack> items) {
        for (PoundJob job : JOBS) {
            if (job.inputs().size() < items.size()) {
                continue;
            }
            boolean[] used = new boolean[job.inputs().size()];
            if (matchFrom(items, 0, job.inputs(), used)) {
                return true;
            }
        }
        return false;
    }

    /** 手上这件料和臼里现有的是不是同一路（用来给"臼里是别的料"这类提示让路）。 */
    public boolean isEmpty() {
        return charge.isEmpty();
    }

    public List<ItemStack> charge() {
        return charge;
    }

    public int pounds() {
        return pounds;
    }

    /** 现在凑成的是哪道活；凑不成返回 null。 */
    public PoundJob currentJob() {
        return jobFor(charge, wet);
    }

    /** 当前活要捣几下；没凑成返回 0。 */
    public int requiredPounds() {
        PoundJob job = currentJob();
        return job == null ? 0 : job.pounds();
    }

    /** 按"逐件匹配"找料表：件数必须完全对上，每件料各配一条 Ingredient。 */
    private static PoundJob jobFor(List<ItemStack> items, boolean wet) {
        for (PoundJob job : JOBS) {
            if (job.inputs().size() != items.size()) {
                continue;
            }
            if (job.needsWater() != wet) {
                continue;
            }
            boolean[] used = new boolean[job.inputs().size()];
            if (matchFrom(items, 0, job.inputs(), used)) {
                return job;
            }
        }
        // 同一种料多件：走“只吃一件”的那道活，下数与产物按件数放大（放三件小麦就一次舂三份）
        return batchJob(items);
    }

    /** 多件同一种料对应的活；不是同一种、或找不到只吃一件的活就返回 null。 */
    private static PoundJob batchJob(List<ItemStack> items) {
        if (items.size() < 2) {
            return null;
        }
        ItemStack first = items.get(0);
        for (ItemStack item : items) {
            if (!ItemStack.isSameItemSameTags(item, first)) {
                return null;
            }
        }
        for (PoundJob job : JOBS) {
            if (job.inputs().size() != 1 || !job.inputs().get(0).test(first)) {
                continue;
            }
            int count = items.size();
            List<ItemStack> outputs = new ArrayList<>();
            for (ItemStack output : job.outputs()) {
                ItemStack scaled = output.copy();
                scaled.setCount(Math.min(output.getCount() * count, output.getMaxStackSize()));
                outputs.add(scaled);
            }
            return new PoundJob(job.inputs(), job.pounds() * count, outputs);
        }
        return null;
    }

    private static boolean matchFrom(List<ItemStack> items, int index, List<Ingredient> inputs, boolean[] used) {
        if (index >= items.size()) {
            return true;
        }
        for (int i = 0; i < inputs.size(); i++) {
            if (used[i] || !inputs.get(i).test(items.get(index))) {
                continue;
            }
            used[i] = true;
            if (matchFrom(items, index + 1, inputs, used)) {
                return true;
            }
            used[i] = false;
        }
        return false;
    }

    public void insert(ItemStack stack) {
        this.charge.add(stack.copyWithCount(1));
        this.pounds = 0;
        setChanged();
        sync();
    }

    /** 把臼里的料原样取回（潜行空手 / 拆方块时用），捣击数一并清零。 */
    public List<ItemStack> takeCharge() {
        List<ItemStack> back = new ArrayList<>(charge);
        charge.clear();
        pounds = 0;
        setChanged();
        sync();
        return back;
    }

    /** 能拿来舂谷脱壳的原粮（村民只看这几种）。 */
    public static boolean isGrainInput(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.WHEAT) || stack.is(ModItems.MILLET_GRAIN.get())
                || stack.is(ModItems.BROOMCORN_MILLET_GRAIN.get()) || stack.is(ModItems.PADDY.get()));
    }

    /** 臼里现在这份活是不是单料的舂谷（干的），村民可以接手捣完。 */
    public boolean hasGrainJob() {
        if (this.wet || this.charge.isEmpty()) return false;
        PoundJob job = currentJob();
        return job != null && !job.needsWater() && job.inputs().size() == 1 && isGrainInput(this.charge.get(0));
    }

    /**
     * 捣一下（真人与村民共用的一下）：返回这一下舂出的产物，还没舂够时返回空列表。
     * 不负责掉落——真人由 {@link #pound(Player)} 丢到臼旁，村民把产物收进自己的携带。
     */
    public List<ItemStack> poundOnce() {
        if (level == null || level.isClientSide) return List.of();
        PoundJob job = currentJob();
        if (charge.isEmpty() || job == null) return List.of();
        // 粉末用第一件料的贴图，得在清空料之前取好
        ItemStack dust = charge.get(0).copyWithCount(1);
        this.pounds++;
        this.poundTime = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.STONE_HIT, SoundSource.BLOCKS,
                0.6F, 0.75F + level.random.nextFloat() * 0.2F);
        if (level instanceof ServerLevel serverLevel) {
            Vec3 mouth = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 0.36, worldPosition.getZ() + 0.5);
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, dust),
                    mouth.x, mouth.y, mouth.z, 2, 0.12, 0.02, 0.12, 0.01);
        }
        List<ItemStack> outputs = new ArrayList<>();
        if (this.pounds >= job.pounds()) {
            for (ItemStack output : job.outputs()) {
                outputs.add(output.copy());
            }
            this.charge.clear();
            this.pounds = 0;
            if (job.needsWater()) {
                // 水揉进面里了
                this.wet = false;
            }
        }
        setChanged();
        sync();
        return outputs;
    }

    public void pound(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        if (charge.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.stone_mortar.empty"), true);
            return;
        }
        PoundJob job = currentJob();
        if (job == null) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.stone_mortar.no_recipe"), true);
            return;
        }
        List<ItemStack> outputs = poundOnce();
        if (!outputs.isEmpty()) {
            for (ItemStack output : outputs) {
                // 名字在交出去之前取：dropItemStack 会把栈抽干
                Component outName = output.getHoverName();
                Containers.dropItemStack(level,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, output);
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.done", outName), true);
            }
        } else {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.stone_mortar.progress",
                            this.pounds, job.pounds()), true);
        }
    }

    public void dropContents() {
        if (level == null) {
            return;
        }
        for (ItemStack stack : charge) {
            Containers.dropItemStack(level,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, stack);
        }
        charge.clear();
        pounds = 0;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (ItemStack stack : charge) {
            list.add(stack.save(new CompoundTag()));
        }
        tag.put("Charge", list);
        tag.putInt("Pounds", pounds);
        tag.putLong("PoundTime", poundTime);
        tag.putBoolean("Wet", wet);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        charge.clear();
        ListTag list = tag.getList("Charge", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            charge.add(ItemStack.of(list.getCompound(i)));
        }
        pounds = tag.getInt("Pounds");
        poundTime = tag.getLong("PoundTime");
        wet = tag.getBoolean("Wet");
    }

    /** 上一次捣下去的游戏刻；{@code -1} 表示还没捣过。 */
    public long poundTime() {
        return poundTime;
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
