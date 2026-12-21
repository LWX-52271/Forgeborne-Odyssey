package com.lwx.forgeborneodyssey.menu;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModMenuTypes;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * 捏模的单子：一手攥着范料、另一手空着，右键就开。
 * 左栏捏铜器母模（镞到斧五种），右栏捏陶器生坯（弹丸到吹管八种）。
 * 一份料捏一秒，器形越大越吃料也越费工夫。
 */
public class MoldCarvingMenu extends AbstractContainerMenu {

    /** 一份范料捏一秒。 */
    public static final int TICKS_PER_CLAY = 20;

    /** 左栏的铜器母模行数，其余都排在右栏的陶坯里。 */
    public static final int MASTER_ROWS = 5;

    /** 一栏里的一行：铜器母模（form 非空）或陶坯（product 指向生坯本身）。 */
    public static final class Row {
        /** 铜器型式的键，陶坯为 null。 */
        public final String form;
        /** 这一行捏出来的是什么东西（母模行的给的是那件铜器的成品，只当图标用）。 */
        public final Supplier<Item> product;
        public final String labelKey;
        /** 要几份范料，也就是捏几秒。 */
        public final int cost;
        /** 一次出几件。 */
        public final int count;
        public final boolean pottery;

        private Row(String form, Supplier<Item> product, String labelKey, int cost, int count, boolean pottery) {
            this.form = form;
            this.product = product;
            this.labelKey = labelKey;
            this.cost = cost;
            this.count = count;
            this.pottery = pottery;
        }

        static Row master(String form) {
            return new Row(form, () -> BronzeCasting.productOf(form).getItem(),
                    BronzeCasting.nameKey(form), BronzeCasting.carveCost(form), 1, false);
        }

        static Row pottery(Supplier<Item> product, String labelKey, int cost, int count) {
            return new Row(null, product, labelKey, cost, count, true);
        }

        public ItemStack icon() {
            return pottery ? new ItemStack(product.get()) : BronzeCasting.productOf(form);
        }

        public Component label() {
            return Component.translatable(labelKey);
        }

        public int ticks() {
            return cost * TICKS_PER_CLAY;
        }
    }

    /**
     * 行序就是 clickMenuButton 传过来的 id：前五个是铜器母模，后面是陶坯。
     * 陶坯按吃料多少排，弹丸一份出八颗，吹管最费料。
     */
    public static final Row[] ROWS = {
            Row.master(BronzeCasting.FORM_CHISEL),
            Row.master(BronzeCasting.FORM_KNIFE),
            Row.master(BronzeCasting.FORM_ARROWHEAD),
            Row.master(BronzeCasting.FORM_AWL),
            Row.master(BronzeCasting.FORM_AXE),

            Row.pottery(ModItems.GREENWARE_SLING_BULLET::get,
                    "container.forgeborneodyssey.mold_carving.pottery.sling_bullet", 1, 8),
            Row.pottery(ModItems.GREENWARE_SPINNING_WHORL::get,
                    "container.forgeborneodyssey.mold_carving.pottery.spinning_whorl", 2, 1),
            Row.pottery(ModItems.GREENWARE_BRICK::get,
                    "container.forgeborneodyssey.mold_carving.pottery.brick", 2, 1),
            Row.pottery(ModItems.GREENWARE_STORAGE_POT::get,
                    "container.forgeborneodyssey.mold_carving.pottery.storage_pot", 4, 1),
            Row.pottery(ModItems.GREENWARE_WATER_JUG::get,
                    "container.forgeborneodyssey.mold_carving.pottery.water_jug", 4, 1),
            Row.pottery(ModItems.GREENWARE_LADLE::get,
                    "container.forgeborneodyssey.mold_carving.pottery.ladle", 4, 1),
            Row.pottery(ModItems.GREENWARE_CRUCIBLE::get,
                    "container.forgeborneodyssey.mold_carving.pottery.crucible", 5, 1),
            Row.pottery(ModItems.GREENWARE_BLOWPIPE::get,
                    "container.forgeborneodyssey.mold_carving.pottery.blowpipe", 6, 1),
            Row.pottery(ModItems.GREENWARE_INGOT_MOLD::get,
                    "container.forgeborneodyssey.mold_carving.pottery.ingot_mold", 3, 1),
            Row.pottery(ModItems.GREENWARE_LI::get,
                    "container.forgeborneodyssey.mold_carving.pottery.li", 5, 1),
            Row.pottery(ModItems.GREENWARE_DOU::get,
                    "container.forgeborneodyssey.mold_carving.pottery.dou", 4, 1),
            Row.pottery(ModItems.GREENWARE_BASIN::get,
                    "container.forgeborneodyssey.mold_carving.pottery.basin", 5, 1),
    };

    /** 五种铜器型式，顺序与左栏一致；JEI 与创造栏照这个遍历。 */
    public static final String[] FORMS = java.util.Arrays.stream(ROWS)
            .filter(row -> !row.pottery)
            .map(row -> row.form)
            .toArray(String[]::new);

    /** 0 = 正在捏第几行（存 index+1，0 表示手空着）, 1 = 已捏的刻, 2 = 总共要几刻, 3 = 主手还剩几份范料。 */
    private final ContainerData data = new SimpleContainerData(4);
    private final Player owner;
    /** 只在服务端有意义：正在捏的那一行的下标，捏完才清。 */
    private int carvingRow = -1;

    public MoldCarvingMenu(int windowId, Inventory playerInventory) {
        super(ModMenuTypes.MOLD_CARVING_MENU.get(), windowId);
        this.owner = playerInventory.player;
        addDataSlots(data);
        data.set(3, clayCount());
    }

    /** 正在捏的那一行的下标 +1；0 表示手空着。 */
    public int getCarvingIndex() {
        return data.get(0);
    }

    public int getCarveTicks() {
        return data.get(1);
    }

    public int getCarveTotal() {
        return data.get(2);
    }

    public boolean isCarving() {
        return data.get(0) > 0;
    }

    /**
     * 主手还攥着几份范料。这个数走 ContainerData，不靠玩家背包同步：
     * 扣完料若等背包槽同步，面板上会慢一拍（要关掉重开才对）。
     */
    public int getHeldClay() {
        return data.get(3);
    }

    /**
     * 范料攥在主手，界面开着的时候把料换走或换成别的东西，就自动合上。
     * 捏到一半不能合——不然料退了、界面也没了。
     */
    @Override
    public boolean stillValid(Player player) {
        return carvingRow >= 0 || player.getMainHandItem().is(ModItems.MOLD_CLAY.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= ROWS.length) return false;
        if (carvingRow >= 0) {
            // 手上这件还没捏完，不给换型
            notify(player, "container.forgeborneodyssey.mold_carving.busy");
            return false;
        }
        Row row = ROWS[id];

        ItemStack clay = player.getMainHandItem();
        if (!clay.is(ModItems.MOLD_CLAY.get())) {
            notify(player, "container.forgeborneodyssey.mold_carving.no_clay");
            return false;
        }
        if (clay.getCount() < row.cost) {
            player.displayClientMessage(Component.translatable(
                    "container.forgeborneodyssey.mold_carving.short", row.cost), true);
            return false;
        }

        clay.shrink(row.cost);
        carvingRow = id;
        data.set(0, id + 1);
        data.set(1, 0);
        data.set(2, row.ticks());
        data.set(3, clayCount());
        // 背包槽自己不会把变化推给客户端，得手动刷一次单
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.45F, 1.1F);
        return true;
    }

    /**
     * 服务端每 tick 会调 broadcastChanges，顺手把捏制往前推一掌；
     * 进度写进 ContainerData，客户端靠它画进度条。
     */
    @Override
    public void broadcastChanges() {
        if (!owner.level().isClientSide) {
            tickCarving();
            data.set(3, clayCount());
        }
        super.broadcastChanges();
    }

    private int clayCount() {
        ItemStack main = owner.getMainHandItem();
        return main.is(ModItems.MOLD_CLAY.get()) ? main.getCount() : 0;
    }

    private void tickCarving() {
        if (carvingRow < 0) return;
        int total = data.get(2);
        int ticks = data.get(1) + 1;
        if (ticks < total) {
            data.set(1, ticks);
            return;
        }

        Row row = ROWS[carvingRow];
        carvingRow = -1;
        data.set(0, 0);
        data.set(1, 0);
        data.set(2, 0);

        ItemStack made;
        if (row.pottery) {
            // 陶坯刚捏出来是湿的：不带 Dried 标记，得先上晾晒架阴干
            made = new ItemStack(row.product.get(), row.count);
        } else {
            made = new ItemStack(ModItems.MOLD_MASTER.get());
            BronzeCasting.markForm(made, row.form);
        }
        // 名字先取：Inventory#add 会把传进去的那栈清空
        Component madeName = made.getHoverName();
        if (!owner.getInventory().add(made)) {
            owner.drop(made, false);
        }
        owner.inventoryMenu.broadcastChanges();
        if (row.pottery) {
            owner.displayClientMessage(Component.translatable(
                    "container.forgeborneodyssey.mold_carving.made", madeName), true);
        } else {
            owner.displayClientMessage(Component.translatable(
                    "container.forgeborneodyssey.mold_carving.carved",
                    Component.translatable(BronzeCasting.nameKey(row.form))), true);
        }
        owner.playNotifySound(SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.5F, 1.35F);
    }

    /** 捏到一半关界面：料退回去，泥还能捏回团。 */
    @Override
    public void removed(Player player) {
        if (carvingRow >= 0 && !player.level().isClientSide) {
            ItemStack back = new ItemStack(ModItems.MOLD_CLAY.get(), ROWS[carvingRow].cost);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            player.inventoryMenu.broadcastChanges();
            notify(player, "container.forgeborneodyssey.mold_carving.cancelled");
            player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
        }
        carvingRow = -1;
        data.set(0, 0);
        data.set(1, 0);
        data.set(2, 0);
        super.removed(player);
    }

    private static void notify(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
