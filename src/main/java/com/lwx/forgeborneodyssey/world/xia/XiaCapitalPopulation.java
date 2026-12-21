package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import java.util.List;

/**
 * D8 人口规划：不在都邑里另造一套刷怪/岗位系统，而是把现成的 {@code settlement_core} /
 * {@code village_core} 预埋进蓝图（都在地表下一格 y=-1，方块本身无模型、无碰撞、不可见）。
 *
 * <p>核心按 {@code SettlementCoreBlockEntity} 的既有规则工作：
 * 扫描范围内 {@code straw_mat} 的 foot 半格作为床位，相邻 ≤4 格的草席归为一户，每户两人；
 * 普通核心半径 24、上限 10 成年人 + 4 儿童；{@code village_core} 半径 40、上限 24 成年人 + 6 儿童。
 * 核心之间按普通 50 格 / 与村庄核心 66 格以上的间距安置，保证同一户不会被两个核心重复刷出。
 *
 * <p>岗位映射复用现有 7 种 {@code XiaVillagerVariant}：
 * CHIEF=王/邑宰/族长/里正，ELDER=祭司/长老，WARRIOR=侍卫/宿卫，POTTER=百工/匠人，
 * WOMAN/VILLAGER=平民/农人/侍从/学徒，CHILD=儿童。本轮不新增村民模型。
 */
public final class XiaCapitalPopulation {
    private XiaCapitalPopulation() {}

    public enum Kind { SETTLEMENT, VILLAGE }

    public record Core(String name, int x, int z, Kind kind, String zone, String roleProfile) {
        public int adultCap() { return kind == Kind.VILLAGE ? 24 : 10; }
        public int childCap() { return kind == Kind.VILLAGE ? 6 : 4; }
        public int scanRadius() { return kind == Kind.VILLAGE ? 40 : 24; }
        public String blockKey() {
            return XiaKeys.st(kind == Kind.VILLAGE ? "village_core" : "settlement_core");
        }
    }

    /** 12 个里/坊核心：宫城 4、贵族区 2、百工 1（村庄核心）、南里与西郊 5。 */
    public static final List<Core> CORES = List.of(
            new Core("王宫·1号宫殿", -75, -110, Kind.SETTLEMENT, "宫城区",
                    "CHIEF=王/邑宰；ELDER=主祭/长老；WARRIOR=宿卫；POTTER=王室匠人；WOMAN/VILLAGER=侍从、宫人"),
            new Core("王寝·后寝", -80, -170, Kind.SETTLEMENT, "宫城区",
                    "CHIEF=王族家长；ELDER=内廷长老；WARRIOR=寝卫；其余为侍从、宫人"),
            new Core("2号宗庙", -15, -140, Kind.SETTLEMENT, "宫城区",
                    "CHIEF=庙祝/宗正；ELDER=祭司；WARRIOR=庙门卫；POTTER=礼器匠；其余为庙户"),
            new Core("4号寝殿", 15, -20, Kind.SETTLEMENT, "宫城区",
                    "CHIEF=寝殿主管；WARRIOR=卫士；ELDER=老臣；其余为侍从、宫人"),
            new Core("贵族区北里", 110, -125, Kind.SETTLEMENT, "贵族宅邸区",
                    "CHIEF=贵族家主；ELDER=家老；WARRIOR=家丁；POTTER=私匠；其余为家臣、仆役"),
            new Core("贵族区南里", 110, -75, Kind.SETTLEMENT, "贵族宅邸区",
                    "CHIEF=贵族家主；ELDER=家老；WARRIOR=家丁；POTTER=私匠；其余为家臣、仆役"),
            new Core("东南百工坊", 70, 105, Kind.VILLAGE, "手工业作坊区",
                    "CHIEF=百工之长；ELDER=老师傅；POTTER=陶匠/铸铜/玉石/纺织/皮革/木作百工与学徒；WARRIOR=坊丁"),
            new Core("西郊里", -190, 90, Kind.SETTLEMENT, "西部平民住区",
                    "CHIEF=里正；ELDER=乡老；POTTER=兼业陶匠；其余为农人、织妇、孩童"),
            new Core("中西里", -105, 110, Kind.SETTLEMENT, "南部平民住区",
                    "CHIEF=里正；ELDER=乡老；POTTER=匠人；其余为农人、平民"),
            new Core("西缘里", -225, 140, Kind.SETTLEMENT, "西部平民住区",
                    "CHIEF=里正；ELDER=乡老；其余为农人、织妇、牧人"),
            new Core("南里中心", -40, 110, Kind.SETTLEMENT, "南部平民住区",
                    "CHIEF=里正；ELDER=乡老；POTTER=匠人；其余为农人、平民"),
            new Core("南里南缘", -45, 160, Kind.SETTLEMENT, "南部平民住区",
                    "CHIEF=里正；ELDER=乡老；WARRIOR=里门守卫；其余为农人、渔人")
    );

    public static int totalAdultCap() {
        int n = 0;
        for (Core c : CORES) n += c.adultCap();
        return n;
    }

    public static int totalChildCap() {
        int n = 0;
        for (Core c : CORES) n += c.childCap();
        return n;
    }

    public static int matBedCount(XiaBlueprint bp) {
        int n = 0;
        for (var e : bp.counts().entrySet()) {
            String s = e.getKey();
            if (s.startsWith("forgeborneodyssey:straw_mat") && s.contains("part=foot")) {
                n += (int) (long) e.getValue();
            }
        }
        return n;
    }

    /** Must run AFTER XiaBlueprintQA: the core blocks are invisible utility blocks, not urban fabric. */
    public static void placeCores(XiaBlueprint bp) {
        for (Core c : CORES) {
            if (c.x() < bp.minX() || c.x() > bp.maxX() || c.z() < bp.minZ() || c.z() > bp.maxZ()) continue;
            bp.put(c.x(), -1, c.z(), c.blockKey());
        }
    }

    public static String summary() {
        return "cores=" + CORES.size() + " adultCap=" + totalAdultCap() + " childCap=" + totalChildCap();
    }
}
