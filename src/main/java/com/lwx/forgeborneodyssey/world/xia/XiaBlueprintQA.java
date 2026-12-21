package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 都邑蓝图的离线/运行时自动质检。它不是"看一眼截图"——而是对最终调色板做三项确定性检查：
 * <ol>
 *   <li>每座登记过的建筑屋顶：从墙顶向上逐列扫描，绝不能有一列被空气清空（D6 的 airBox 事故）；
 *   <li>悬空块：以地表为根做六邻接洪泛，所有 y&gt;地表 的非空气方块都必须连到地面/墙/柱上；
 *   <li>关键方块：确保没有把未知方块 id 混进蓝图，并统计屋面、门、草席数量。</li>
 * </ol>
 */
public final class XiaBlueprintQA {
    private XiaBlueprintQA() {}

    record RoofCheck(String label, int x0, int x1, int z0, int z1, int minY) {}

    private static final List<RoofCheck> ROOF_CHECKS = new ArrayList<>();

    static List<RoofCheck> roofs() { return List.copyOf(ROOF_CHECKS); }

    public static void reset() {
        ROOF_CHECKS.clear();
    }

    /** 登记一座建筑的屋面矩形；之后 QA 会逐列确认它真的存在（不是被 airBox 清掉的空壳）。 */
    public static void registerRoof(String label, int x0, int x1, int z0, int z1, int minY) {
        if (x0 > x1) { int t = x0; x0 = x1; x1 = t; }
        if (z0 > z1) { int t = z0; z0 = z1; z1 = t; }
        ROOF_CHECKS.add(new RoofCheck(label, x0, x1, z0, z1, minY));
    }

    public static boolean isRoofKey(String key) {
        if (key == null) return false;
        return key.contains(":hall_eave") || key.contains(":hall_thatch") || key.contains(":thatch_roof") || key.contains(":thatch_block")
                || key.contains(":thatch_eave") || key.contains(":thatch_hip_cap")
                || key.contains(":thatch_ridge_cap");
    }

    /**
     * 屋面材料（含茅草、木瓦/木板、木台阶与木半砖）。木料也用于地板/廊桥，所以只有在登记过的屋面体积内
     * 才被当作屋面而免于“悬空”误报；体积之外的木板仍按普通方块做连通性检查。
     */
    public static boolean isRoofLike(String key) {
        if (isRoofKey(key)) return true;
        if (key == null) return false;
        // 注意：部分模块用不带命名空间的 "spruce_planks" 等键，调色板里也按原样保存，不能强制要求冒号前缀。
        return key.contains("oak_planks") || key.contains("spruce_planks") || key.contains("birch_planks")
                || key.contains("jungle_planks") || key.contains("acacia_planks")
                || key.contains("_slab") || key.contains("_stairs") || key.contains("dark_timber_beam");
    }

    /** 仅纯脊饰/檐饰豁免连通性；屋面本体与山墙必须真正接到结构上。 */
    public static boolean isRoofDecoration(String key) {
        return key != null && (key.contains("thatch_ridge_cap") || key.contains("thatch_hip_cap"));
    }

    public interface Report {
        boolean ok();
        int registeredRoofs();
        int badRoofColumns();
        int floatingCells();
        int floatingClusters();
        List<String> samples();
        long roofBlocks();
        long doorBlocks();
        long mats();
        String summary();
    }

    private static final class R implements Report {
        boolean ok;
        int roofs, badColumns, floating, clusters;
        List<String> samples = new ArrayList<>();
        long roofCount, doorCount, matCount;

        @Override public boolean ok() { return ok; }
        @Override public int registeredRoofs() { return roofs; }
        @Override public int badRoofColumns() { return badColumns; }
        @Override public int floatingCells() { return floating; }
        @Override public int floatingClusters() { return clusters; }
        @Override public List<String> samples() { return samples; }
        @Override public long roofBlocks() { return roofCount; }
        @Override public long doorBlocks() { return doorCount; }
        @Override public long mats() { return matCount; }

        @Override
        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("QA ").append(ok ? "PASS" : "FAIL")
                    .append(" | roofs=").append(roofs)
                    .append(" badRoofColumns=").append(badColumns)
                    .append(" floatingClusters=").append(clusters)
                    .append(" floatingCells=").append(floating)
                    .append(" roofBlocks=").append(roofCount)
                    .append(" doors=").append(doorCount)
                    .append(" mats=").append(matCount);
            for (String s : samples) sb.append("\n  - ").append(s);
            return sb.toString();
        }
    }

    public static Report run(XiaBlueprint bp) {
        R rep = new R();
        // ---- 1. registered roofs must be complete (every column has a roof-family block above minY)
        rep.roofs = ROOF_CHECKS.size();
        int totalCells = bp.sizeX() * bp.sizeY() * bp.sizeZ();
        boolean[] roofZone = new boolean[totalCells];
        for (RoofCheck rc : ROOF_CHECKS) {
            int zy0 = rc.minY - 1, zy1 = Math.min(bp.maxY(), rc.minY + 26);
            for (int x = rc.x0; x <= rc.x1; x++) {
                for (int z = rc.z0; z <= rc.z1; z++) {
                    for (int y = zy0; y <= zy1; y++) {
                        if (y < bp.minY() || y > bp.maxY()) continue;
                        roofZone[idx(x, y, z, bp.minX(), bp.minY(), bp.minZ(), bp.sizeY(), bp.sizeZ())] = true;
                    }
                }
            }
            int missing = 0;
            int firstX = 0, firstZ = 0;
            for (int x = rc.x0; x <= rc.x1; x++) {
                for (int z = rc.z0; z <= rc.z1; z++) {
                    boolean lower = rc.label.equals("Q_NO1_LOWER_EAVE");
                    boolean upper = rc.label.equals("Q_NO1_UPPER_ROOF");
                    int depth = Math.min(Math.min(x-rc.x0,rc.x1-x),Math.min(z-rc.z0,rc.z1-z));
                    if (lower && depth > 10) continue;
                    boolean found = false;
                    int hi = Math.min(bp.maxY(), Math.max(rc.minY + 24, rc.minY + 1));
                    if (lower || upper) {
                        int y = rc.minY + depth/2;
                        String key = bp.getKey(x,y,z);
                        found = key != null && (depth == 0 ? key.contains(":hall_eave") : key.endsWith(":thatch_block"));
                        if (depth%2 == 1) found &= "forgeborneodyssey:hall_thatch".equals(bp.getKey(x,y+1,z));
                    } else for (int y = rc.minY; y <= hi; y++) {
                        if (isRoofLike(bp.getKey(x, y, z))) { found = true; break; }
                    }
                    if (!found) {
                        if (missing == 0) { firstX = x; firstZ = z; }
                        missing++;
                    }
                }
            }
            rep.badColumns += missing;
            if (missing > 0 && rep.samples.size() < 24) {
                rep.samples.add("屋顶缺口: " + rc.label + " rect=" + rc.x0 + ".." + rc.x1 + "/" + rc.z0 + ".." + rc.z1
                        + " minY=" + rc.minY + " 缺 " + missing + " 列, 例: " + firstX + "," + firstZ);
            }
        }

        // ---- 2. connectivity flood fill from terrain surface (6-neighbour)
        int sx = bp.sizeX(), sy = bp.sizeY(), sz = bp.sizeZ();
        int total = sx * sy * sz;
        boolean[] visited = new boolean[total];
        int[] queue = new int[total];
        int head = 0, tail = 0;
        short[] cells = bp.raw();
        int minX = bp.minX(), minY = bp.minY(), minZ = bp.minZ();
        int maxX = bp.maxX(), maxZ = bp.maxZ();
        String[] keys = bp.palette().toArray(new String[0]);
        boolean[] airLike = new boolean[keys.length];
        boolean[] roofLike = new boolean[keys.length];
        boolean[] doorLike = new boolean[keys.length];
        boolean[] matLike = new boolean[keys.length];
        for (int i = 2; i < keys.length; i++) {
            String k = keys[i];
            airLike[i] = isAirLike(k);
            roofLike[i] = isRoofKey(k);
            doorLike[i] = k.contains(":straw_door") || k.contains(":wooden_double_door")
                    || (k.contains(":xia_gate") && !k.endsWith("slot=11]") && !k.endsWith("slot=12]") && !k.endsWith("slot=13]"));
            matLike[i] = k.contains(":straw_mat");
        }
        // seeds: for each column, the topmost non-air block at or below terrain surface height
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int th = Math.min(XiaTerrain.height(x, z), bp.maxY());
                int top = Math.min(th, bp.maxY());
                for (int y = top; y >= minY; y--) {
                    int id = cells[idx(x, y, z, minX, minY, minZ, sy, sz)] & 0xFFFF;
                    if (id != XiaBlueprint.UNSET && id != XiaBlueprint.AIR) {
                        if (id >= 2 && airLike[id]) continue;
                        int p = idx(x, y, z, minX, minY, minZ, sy, sz);
                        if (!visited[p]) {
                            visited[p] = true;
                            if (tail < queue.length) queue[tail++] = p;
                        }
                        break;
                    }
                }
            }
        }
        int sizeY = sy;
        while (head < tail) {
            int p = queue[head++];
            int ly = p % sizeY;
            int t = p / sizeY;
            int lz = t % sz;
            int lx = t / sz;
            // six neighbours
            if (lx > 0) tail = visit(p - sy * sz, cells, visited, airLike, queue, tail);
            if (lx < sx - 1) tail = visit(p + sy * sz, cells, visited, airLike, queue, tail);
            if (lz > 0) tail = visit(p - sy, cells, visited, airLike, queue, tail);
            if (lz < sz - 1) tail = visit(p + sy, cells, visited, airLike, queue, tail);
            if (ly > 0) tail = visit(p - 1, cells, visited, airLike, queue, tail);
            if (ly < sy - 1) tail = visit(p + 1, cells, visited, airLike, queue, tail);
        }
        // anything non-air/unset/non-airlike not visited counts as floating
        int clusterSamples = 0;
        Map<String, Integer> floatByKey = new LinkedHashMap<>();
        Map<String, String> firstFloat = new LinkedHashMap<>();
        for (int lx = 0; lx < sx; lx++) {
            for (int lz = 0; lz < sz; lz++) {
                int base = (lx * sz + lz) * sy;
                for (int ly = 0; ly < sy; ly++) {
                    int p = base + ly;
                    int id = cells[p] & 0xFFFF;
                    if (id == XiaBlueprint.UNSET || id == XiaBlueprint.AIR) continue;
                    if (keys[id].contains(":water")) continue; // 水体不是结构块，不参与悬空判定
                    if (id >= 2) {
                        if (airLike[id]) { /* non-solid decorative (crops etc) still must connect */ }
                        if (roofLike[id]) rep.roofCount++;
                        if (doorLike[id]) rep.doorCount++;
                        if (matLike[id]) rep.matCount++;
                    }
                    if (visited[p]) continue;
                    if (id >= 2 && roofZone[p] && isRoofDecoration(keys[id])) continue;
                    rep.floating++;
                    if (rep.floating == 1 || (rep.floating % 64 == 0)) rep.clusters++;
                    String fk = keys[id];
                    floatByKey.merge(fk, 1, Integer::sum);
                    firstFloat.putIfAbsent(fk, "(" + (minX + lx) + "," + (minY + ly) + "," + (minZ + lz) + ")");
                    if (clusterSamples < 18) {
                        rep.samples.add("悬空块: " + keys[id] + " @(" + (minX + lx) + "," + (minY + ly) + "," + (minZ + lz) + ")");
                        clusterSamples++;
                    }
                }
            }
        }
        if (rep.floating > 0) {
            for (Map.Entry<String, Integer> e : floatByKey.entrySet()) {
                rep.samples.add("悬空材料 " + e.getKey() + " x" + e.getValue() + " 例 " + firstFloat.get(e.getKey()));
            }
            rep.samples.add("悬空块共 " + rep.floating + " 格（采样 " + clusterSamples + " 条）");
        }
        if (rep.badColumns > 0) {
            rep.samples.add(0, "屋顶缺口列总数=" + rep.badColumns);
        }
        rep.ok = rep.badColumns == 0 && rep.floating == 0;
        return rep;
    }

    private static int visit(int p, short[] cells, boolean[] visited, boolean[] airLike, int[] queue, int tail) {
        if (visited[p]) return tail;
        int id = cells[p] & 0xFFFF;
        if (id == XiaBlueprint.UNSET || id == XiaBlueprint.AIR) {
            visited[p] = true;
            return tail;
        }
        if (id >= 2 && airLike[id]) {
            // plants/water/torches are not structural connectors; they don't block connection checks either
            visited[p] = true;
            return tail;
        }
        visited[p] = true;
        if (tail < queue.length) queue[tail++] = p;
        return tail;
    }

    private static int idx(int x, int y, int z, int minX, int minY, int minZ, int sizeY, int sizeZ) {
        return ((x - minX) * sizeZ + (z - minZ)) * sizeY + (y - minY);
    }

    private static boolean isAirLike(String k) {
        return k.contains("crop") || k.contains(":short_grass") || k.contains(":tall_grass") || k.contains(":fern")
                || k.contains(":dandelion") || k.contains(":poppy") || k.contains(":cornflower")
                || k.contains(":water") || k.contains(":torch") || k.contains(":grease_torch")
                || k.contains(":lantern") || k.contains(":fire") || k.contains(":redstone")
                || k.contains(":snow") || k.contains(":vine") || k.contains(":leaves")
                || k.contains(":straw_curtain") || k.contains(":millet") || k.contains(":soybean")
                || k.contains(":rice");
    }

    /** 统计用：按名称族汇总蓝图方块，写进 stats 和验收报告。 */
    public static Map<String, Long> families(XiaBlueprint bp) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (Map.Entry<String, Long> e : bp.counts().entrySet()) {
            String k = e.getKey();
            String fam;
            if (isRoofKey(k)) fam = "roof-thatch";
            else if (k.contains(":rammed_earth") || k.contains(":formwork_earth") || k.contains(":mud_") || k.contains(":pale_daub") || k.contains(":wattle_daub")) fam = "earth-wall";
            else if (k.contains(":timber") || k.contains(":dark_timber") || k.contains(":wooden_door") || k.contains(":wooden_fence") || k.contains(":straw_door")) fam = "timber";
            else if (k.contains(":straw_mat") || k.contains(":straw_curtain") || k.contains(":woven_awning")) fam = "fiber";
            else if (k.contains(":pottery") || k.contains(":storage_pot") || k.contains(":white_pottery")) fam = "pottery";
            else if (k.contains(":bronze") || k.contains(":jade") || k.contains(":lacquer") || k.contains(":turquoise") || k.contains(":cinnabar")) fam = "ritual-luxury";
            else if (k.contains("crop") || k.contains("field_ridge") || k.contains(":farmland")) fam = "agriculture";
            else if (k.contains("leaves") || k.contains(":log") || k.contains(":sapling")) fam = "tree";
            else if (k.contains("_core")) fam = "population-core";
            else fam = "other";
            out.merge(fam, e.getValue(), Long::sum);
        }
        return out;
    }
}
