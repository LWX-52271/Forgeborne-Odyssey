package com.lwx.forgeborneodyssey.geology;

import java.util.ArrayList;
import java.util.List;

public final class GeoTectonics {

    private static final int TECTONIC_REGION_SCALE = 1024;
    private static final int PROVINCE_SCALE = 256;

    /** 边界抖动主尺度（格）：构造域/省区的接触线被推来推去，不再是数学上光滑的等值线。 */
    private static final double BOUNDARY_WARP_MAJOR = 18.0;
    /** 边界抖动细尺度（格）：让接触线带小尺度的拐折。 */
    private static final double BOUNDARY_WARP_MINOR = 6.0;

    private GeoTectonics() {}

    /**
     * 接触线横向抖动（x 分量）。
     *
     * <p>构造域和省区原本都是 (x,z) 的纯函数：域边界是低频噪声的一条光滑等值线，
     * 省区边界是 x≡0(mod 256) 的直线。两者在竖直方向都完全不变，所以两套不同岩石
     * 相接的地方是一张笔直的竖直面。把查询坐标先推歪 ±(18+6) 格，接触线就变成
     * 像真实地质界线那样会拐折的一条线。
     */
    private static double warpX(int x, int z, long worldSeed) {
        return warp(x, z, worldSeed).wx;
    }

    /** 同上（z 分量）。 */
    private static double warpZ(int x, int z, long worldSeed) {
        return warp(x, z, worldSeed).wz;
    }

    // 抖动只取一次：computeDomain 与 provinceSeed 对同一列都要用，
    // 一次建列要 4 次 perlin，不缓存就是 8 次。
    private static final class WarpMemo {
        int x = Integer.MIN_VALUE;
        int z = Integer.MIN_VALUE;
        long seed;
        double wx;
        double wz;
    }

    private static final ThreadLocal<WarpMemo> WARP_MEMO = ThreadLocal.withInitial(WarpMemo::new);

    private static WarpMemo warp(int x, int z, long worldSeed) {
        WarpMemo m = WARP_MEMO.get();
        if (m.x == x && m.z == z && m.seed == worldSeed) {
            return m;
        }
        m.x = x;
        m.z = z;
        m.seed = worldSeed;
        m.wx = GeoNoise.perlinNoise(x * 0.021, z * 0.021, worldSeed + 0xB0B1L) * BOUNDARY_WARP_MAJOR
             + GeoNoise.perlinNoise(x * 0.083, z * 0.083, worldSeed + 0xB0B2L) * BOUNDARY_WARP_MINOR;
        m.wz = GeoNoise.perlinNoise(x * 0.021, z * 0.021, worldSeed + 0xB0B3L) * BOUNDARY_WARP_MAJOR
             + GeoNoise.perlinNoise(x * 0.083, z * 0.083, worldSeed + 0xB0B4L) * BOUNDARY_WARP_MINOR;
        return m;
    }

    public static TectonicDomain computeDomain(int x, int z, long worldSeed) {
        // 先抖动查询坐标：域边界不再是噪声等值线那样的光滑曲线
        double wx = x + warpX(x, z, worldSeed);
        double wz = z + warpZ(x, z, worldSeed);
        double conti = GeoNoise.continentalityNoise(wx, wz, worldSeed);
        double boundary = GeoNoise.plateBoundaryNoise(wx, wz, worldSeed);

        if (boundary > 0.55) {
            return TectonicDomain.OROGENIC_BELT;
        }
        if (conti > 0.30) {
            if (conti > 0.65) {
                return isShield(wx, wz, worldSeed)
                    ? TectonicDomain.SHIELD
                    : TectonicDomain.PLATFORM;
            }
            return boundary > 0.30 && GeoNoise.continentalityNoise(wx, wz, worldSeed + 999) > 0.5
                ? TectonicDomain.CONTINENTAL_RIFT
                : TectonicDomain.PASSIVE_MARGIN;
        }
        if (conti > -0.10) {
            return TectonicDomain.VOLCANIC_ARC;
        }
        return TectonicDomain.OCEANIC_BASIN;
    }

    /**
     * 抖动后的**大陆度 c**（地形系统与构造域共用同一个值，不允许各算一套）。
     *
     * <p>warp 结果按 (x,z,seed) 记忆化，同一列的 c/b/domain 只付一次抖动成本。
     */
    public static double continentality(int x, int z, long worldSeed) {
        WarpMemo m = warp(x, z, worldSeed);
        return GeoNoise.continentalityNoise(x + m.wx, z + m.wz, worldSeed);
    }

    /** 抖动后的**板块边界强度 b = |a − b| ∈ [0, 2]**；b 越大越接近板块缝合带。 */
    public static double plateBoundary(int x, int z, long worldSeed) {
        WarpMemo m = warp(x, z, worldSeed);
        return GeoNoise.plateBoundaryNoise(x + m.wx, z + m.wz, worldSeed);
    }

    /**
     * 盾区/地台的分界。
     *
     * <p>原来用 4096 格网格上的哈希：网格线两侧一整个 4096×4096 格区块换成本/另一套
     * 地层柱（SHIELD vs PLATFORM 差别巨大），玩家会在一条直线上看到整列岩性突变。
     * 改用低频噪声的等值线，边界是一条自然弯曲的线（坐标已经过 warp 抖动）。
     */
    private static boolean isShield(int x, int z, long seed) {
        return GeoNoise.perlinNoise(x * 0.00025, z * 0.00025, seed + 777) > 0.0;
    }

    private static boolean isShield(double x, double z, long seed) {
        return isShield((int) Math.floor(x), (int) Math.floor(z), seed);
    }

    /**
     * 省区种子：决定这一整套地层柱与层内次岩性分布。
     *
     * <p>省区边界同样经过横向抖动，避免 x≡0(mod 256) 处出现一条笔直的竖直接触面。
     */
    public static long provinceSeed(int x, int z, long worldSeed) {
        int px = Math.floorDiv((int) Math.floor(x + warpX(x, z, worldSeed)), PROVINCE_SCALE);
        int pz = Math.floorDiv((int) Math.floor(z + warpZ(x, z, worldSeed)), PROVINCE_SCALE);
        return GeoNoise.seedHashLong(px, pz, worldSeed + 42);
    }

    /**
     * 该列使用的地层柱。
     *
     * <p>原来按 256 格省区哈希整份抽取：同省区内 256×256 格地层柱完全相同，跨过
     * x≡0(mod 256) 那条直线就整块换成另一套岩性——玩家看到的就是“一个区块一种岩石、
     * 隔壁区块全是另一种”。现在改为在两套候选柱之间按连续噪声插值：层厚平滑过渡，
     * 岩性在权重 0.5 的等值线上切换，而这条等值线是自然弯曲的界线，不贴任何网格。
     */
    public static List<StratigraphicUnit> selectColumn(
            int x, int z, long worldSeed, TectonicDomain domain) {

        var options = StratigraphicColumns.optionsFor(domain);
        if (options.isEmpty()) return List.of();
        if (options.size() == 1) return options.get(0);

        // 权重 0..1 来自 625 格尺度的低频噪声，省区之间是渐变而不是跳变
        double t = GeoNoise.perlinNoise(x * 0.0016, z * 0.0016, worldSeed + 0x5EEDL);
        float w = (float) Math.max(0.0, Math.min(1.0, 0.5 + t * 1.7));
        if (w < 0.03f) return options.get(0);
        if (w > 0.97f) return options.get(1);
        return blend(options.get(0), options.get(1), w);
    }

    /**
     * 按层序索引混合两套地层柱：层厚线性插值（保证接触处连续），岩性取权重大的一侧。
     * 两套柱层数不同时，多出来的部分直接沿用另一套。
     */
    private static List<StratigraphicUnit> blend(
            List<StratigraphicUnit> a, List<StratigraphicUnit> b, float w) {

        int n = Math.max(a.size(), b.size());
        List<StratigraphicUnit> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            StratigraphicUnit ua = i < a.size() ? a.get(i) : null;
            StratigraphicUnit ub = i < b.size() ? b.get(i) : null;
            StratigraphicUnit pick = ua == null ? ub : (ub == null ? ua : (w < 0.5f ? ua : ub));
            float thickness = ua == null ? ub.meanThickness()
                : ub == null ? ua.meanThickness()
                : ua.meanThickness() + (ub.meanThickness() - ua.meanThickness()) * w;
            // 厚度插值未显著偏离选中源：直接复用原记录，省掉每列 ~7 个新对象分配
            if (Math.abs(thickness - pick.meanThickness()) < 0.15f) {
                out.add(pick);
            } else {
                out.add(new StratigraphicUnit(pick.name(), pick.primaryRock(), pick.secondaryRock(),
                    pick.secondaryProbability(), thickness, pick.thicknessVariation(),
                    pick.depoEnv(), pick.thicknessReason(), pick.isUnconformable(),
                    pick.unconformityType()));
            }
        }
        return out;
    }

    public static StructuralStyle computeStyle(int x, int z, long worldSeed, TectonicDomain domain) {
        double varNoise = GeoNoise.perlinNoise(x * 0.01, z * 0.01, worldSeed + 5555);

        StructuralStyle base = switch (domain) {
            case SHIELD -> new StructuralStyle(
                5 + (float)(varNoise * 5),
                300, 80, 15,
                domainStrike(domain, worldSeed),
                true,
                15 + (float)(Math.abs(varNoise) * 20),
                8 + (float)(Math.abs(varNoise) * 4)
            );
            case PLATFORM -> new StructuralStyle(
                1.5f + (float)(varNoise * 2f),
                400, 100, 20,
                domainStrike(domain, worldSeed),
                false, 0, 0
            );
            case OROGENIC_BELT -> new StructuralStyle(
                20 + (float)(Math.abs(varNoise) * 20),
                200, 60, 12,
                domainStrike(domain, worldSeed),
                true,
                10 + (float)(Math.abs(varNoise) * 10),
                10 + (float)(Math.abs(varNoise) * 10)
            );
            case CONTINENTAL_RIFT -> new StructuralStyle(
                8 + (float)(Math.abs(varNoise) * 7),
                250, 70, 15,
                domainStrike(domain, worldSeed),
                false, 0, 0
            );
            case PASSIVE_MARGIN -> new StructuralStyle(
                3 + (float)(Math.abs(varNoise) * 5),
                350, 90, 18,
                domainStrike(domain, worldSeed),
                false, 0, 0
            );
            case VOLCANIC_ARC -> new StructuralStyle(
                10 + (float)(Math.abs(varNoise) * 10),
                200, 55, 12,
                domainStrike(domain, worldSeed),
                true,
                8 + (float)(Math.abs(varNoise) * 8),
                6 + (float)(Math.abs(varNoise) * 6)
            );
            case OCEANIC_BASIN -> new StructuralStyle(
                0 + (float)(Math.abs(varNoise) * 2),
                500, 120, 25,
                0,
                false, 0, 0
            );
        };

        // Phase 8-0：给每个构造域配一个区域倾角与倾向（倾向垂直于褶皱轴，即岩层向盆地/山前倾斜）
        float dip = dipFor(domain, varNoise);
        return dip <= 0f ? base : base.withDip(dip, base.foldAxisStrike() + (float)(Math.PI / 2));
    }

    /** 各构造域的区域倾角（度）：褶皱带最陡，克拉通平台最平，洋壳近水平。 */
    private static float dipFor(TectonicDomain domain, double varNoise) {
        float v = (float) Math.abs(varNoise);
        return switch (domain) {
            case SHIELD -> 2f + v * 4f;            // 2–6°，缓倾
            case PLATFORM -> 0.8f + v * 2.2f;      // ~1–3°，近水平
            case OROGENIC_BELT -> 22f + v * 20f;   // 22–42°，造山带陡倾
            case CONTINENTAL_RIFT -> 10f + v * 12f;// 10–22°，裂谷肩部掀斜
            case PASSIVE_MARGIN -> 3f + v * 5f;    // 3–8°，向海掀斜
            case VOLCANIC_ARC -> 15f + v * 15f;    // 15–30°
            case OCEANIC_BASIN -> 0f;              // 洋壳层理近水平
        };
    }

    /**
     * 褶皱轴走向：**每个构造域一个固定值**。
     *
     * <p>走向原来是一条随位置慢变的噪声场，而它又被当成坐标旋转角去算
     * {@code u = x·cosA + z·sinA}。A 每格转约 0.0126 rad，而 z 有上千的杠杆，
     * 于是 u 每格能跳 8 格 —— 相位梯度远远超过波长（细阶波长只有 12 格），
     * 褶皱场在远离原点处已经退化成随机噪声，岩层接触面因此是锯齿状。
     *
     * <p>走向按构造域取常数后 u 的梯度处处有界（≤1）；褶皱的蜿蜒改由
     * {@link GeoStructure} 里的低频弯曲场给出（梯度同样有界）。
     */
    private static float domainStrike(TectonicDomain domain, long worldSeed) {
        long h = GeoNoise.seedHashLong(domain.ordinal(), 7, worldSeed + 0x7A11L);
        return (float)((h & 0xFFFF) / 65535.0 * Math.PI);
    }

    public static float domainBoundaryDecay(int x, int z, long worldSeed, TectonicDomain domain) {
        double boundary = GeoNoise.plateBoundaryNoise(x, z, worldSeed);
        return switch (domain) {
            case OROGENIC_BELT -> (float)Math.min(1.0, boundary / 0.55);
            case SHIELD -> (float)Math.min(1.0, (1.0 - boundary) / 0.70);
            case VOLCANIC_ARC -> (float)Math.min(1.0, boundary / 0.40);
            case OCEANIC_BASIN -> (float)Math.max(0.0, (0.10 - boundary) / 0.10);
            case PLATFORM, PASSIVE_MARGIN, CONTINENTAL_RIFT -> 1.0f;
        };
    }
}