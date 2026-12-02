package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Phase 5：气候驱动的风化剖面。
 * <p>
 * 从地表向下依次为：土壤（本类只负责地表以下的层位，最上面两格保留原版草方块/泥土）→
 * 风化壳（REGOLITH）→ 半风化岩（SHATTERED_BEDROCK）→ 新鲜基岩（由地层计算）。
 * <p>
 * 厚度由气候（温度/降水）、坡度、基岩抗风化能力共同决定：
 * <ul>
 *   <li>热带雨林：风化壳 10–30 格，氧化土；</li>
 *   <li>温带：4–8 格，淋溶土/灰化土/黑钙土按降水区分；</li>
 *   <li>干旱：1–3 格，始成土；</li>
 *   <li>极地：1–2 格，冻土；</li>
 *   <li>陡坡与坚硬岩石显著减薄，直至基岩裸露。</li>
 * </ul>
 */
public record WeatheringProfile(int soilDepth, int saproliteDepth, int weatheredDepth, BlockState soil) {

    public enum Climate { POLAR, ARID, TEMPERATE, TROPICAL }

    public static WeatheringProfile compute(float temperature, float downfall, int slope,
                                            boolean underwater, RockClass topRock,
                                            int x, int z, long worldSeed) {
        double r1 = unit(GeoNoise.seedHashLong(x, z, worldSeed + 0x5A17L));
        double r2 = unit(GeoNoise.seedHashLong(x + 7, z - 3, worldSeed + 0x5A18L));

        Climate climate = climate(temperature, downfall);
        float resistance = clamp(1.45f - topRock.hardness.strength * 0.22f, 0.45f, 1.25f);
        float slopeFactor = switch (slope) {
            case 0 -> 1.0f;
            case 1 -> 0.75f;
            case 2 -> 0.5f;
            case 3 -> 0.3f;
            default -> 0.15f;
        };

        int soil;
        int saprolite;
        int weathered;

        if (underwater) {
            // 水下不发育土壤，只保留薄的风化壳与半风化层
            soil = 0;
            saprolite = 1;
            weathered = 2;
        } else {
            soil = switch (climate) {
                case POLAR -> r1 < 0.5 ? 0 : 1;
                case ARID -> r1 < 0.6 ? 0 : 1;
                case TEMPERATE -> 1 + (int)(r1 * 3);
                case TROPICAL -> 2 + (int)(r1 * 3);
            };
            soil = Math.round(soil * slopeFactor);

            int baseSaprolite = switch (climate) {
                case POLAR -> 1 + (int)(r2 * 2);
                case ARID -> 1 + (int)(r2 * 3);
                case TEMPERATE -> 4 + (int)(r2 * 5);
                case TROPICAL -> 10 + (int)(r2 * 20);
            };
            saprolite = Math.max(0, Math.round(baseSaprolite * resistance * slopeFactor));
            weathered = Math.max(1, Math.round((1 + (int)(r1 * 4)) * slopeFactor));
        }

        return new WeatheringProfile(soil, saprolite, weathered, soilBlock(climate, downfall));
    }

    public static Climate climate(float temperature, float downfall) {
        if (temperature < 0.15f) return Climate.POLAR;
        if (downfall < 0.2f && temperature > 0.9f) return Climate.ARID;
        if (downfall >= 0.5f && temperature >= 0.8f) return Climate.TROPICAL;
        return Climate.TEMPERATE;
    }

    private static BlockState soilBlock(Climate climate, float downfall) {
        return switch (climate) {
            case POLAR -> ModBlocks.GELISOL_SOIL.get().defaultBlockState();
            case ARID -> ModBlocks.ENTISOL_SOIL.get().defaultBlockState();
            case TROPICAL -> ModBlocks.OXISOL_SOIL.get().defaultBlockState();
            case TEMPERATE -> downfall >= 0.55f
                ? ModBlocks.SPODOSOL_SOIL.get().defaultBlockState()
                : downfall >= 0.25f
                    ? ModBlocks.ALFISOL_SOIL.get().defaultBlockState()
                    : ModBlocks.MOLLISOL_SOIL.get().defaultBlockState();
        };
    }

    /** 风化剖面总厚度（土壤+风化壳+半风化） */
    public int totalDepth() {
        return soilDepth + saproliteDepth + weatheredDepth;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double unit(long hash) {
        return ((hash >>> 11) & 0x1FFFFF) / (double)0x1FFFFF;
    }
}
