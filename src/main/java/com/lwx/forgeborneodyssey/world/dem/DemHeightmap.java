package com.lwx.forgeborneodyssey.world.dem;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 真实地形高度图：从 data/&lt;namespace&gt;/heightmaps/&lt;path&gt;.png 读 16bit 灰度图，
 * 像素值就是方块高度 Y（海平面、垂直缩放都已在烘焙脚本里算好）。
 *
 * <p>世界坐标 (x,z) 以方块为单位，对高度图尺寸取模平铺；采样为双线性，避免 4 格台阶。</p>
 */
public final class DemHeightmap {
    private static final Logger LOGGER = LoggerFactory.getLogger("ForgeborneOdyssey/DemHeightmap");
    private static final Map<ResourceLocation, DemHeightmap> CACHE = new ConcurrentHashMap<>();
    private static final DemHeightmap EMPTY = new DemHeightmap(4, new float[]{62f, 62f, 62f, 62f, 62f, 62f, 62f, 62f,
            62f, 62f, 62f, 62f, 62f, 62f, 62f, 62f});

    private final int size;
    private final float[] heights;

    private DemHeightmap(int size, float[] heights) {
        this.size = size;
        this.heights = heights;
    }

    public static DemHeightmap get(ResourceLocation id) {
        return CACHE.computeIfAbsent(id, DemHeightmap::load);
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static DemHeightmap load(ResourceLocation id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            LOGGER.warn("高度图 {} 加载失败：服务器尚未启动", id);
            return EMPTY;
        }
        ResourceLocation png = new ResourceLocation(id.getNamespace(), "heightmaps/" + id.getPath() + ".png");
        try (InputStream in = server.getResourceManager().getResourceOrThrow(png).open()) {
            BufferedImage img = ImageIO.read(in);
            if (img == null) {
                LOGGER.warn("高度图 {} 无法解码", png);
                return EMPTY;
            }
            int w = img.getWidth();
            int h = img.getHeight();
            float[] data = new float[w * h];
            for (int z = 0; z < h; z++) {
                for (int x = 0; x < w; x++) {
                    data[z * w + x] = img.getRaster().getSample(x, z, 0);
                }
            }
            LOGGER.info("高度图已加载：{} ({}x{})", png, w, h);
            return new DemHeightmap(w, data);
        } catch (Exception e) {
            LOGGER.warn("加载高度图 {} 失败：{}", png, e.toString());
            return EMPTY;
        }
    }

    public int size() {
        return size;
    }

    /** 方块坐标 (x,z) 处的地表高度 Y。 */
    public double heightAt(double x, double z) {
        int fx = (int) Math.floor(x);
        int fz = (int) Math.floor(z);
        double tx = x - fx;
        double tz = z - fz;
        int x0 = Math.floorMod(fx, size);
        int z0 = Math.floorMod(fz, size);
        int x1 = (x0 + 1) % size;
        int z1 = (z0 + 1) % size;
        float h00 = heights[z0 * size + x0];
        float h10 = heights[z0 * size + x1];
        float h01 = heights[z1 * size + x0];
        float h11 = heights[z1 * size + x1];
        double a = h00 + (h10 - h00) * tx;
        double b = h01 + (h11 - h01) * tx;
        return a + (b - a) * tz;
    }
}
