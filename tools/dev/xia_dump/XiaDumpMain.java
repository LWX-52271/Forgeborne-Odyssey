import com.lwx.forgeborneodyssey.world.xia.XiaCapitalPlanner;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Offline dumper for the pure-Java Xia capital blueprint. Writes the XIABP1 binary consumed by
 * tools/dev/xia_capital_render.py, plus a small stats report.
 *
 * Usage: java -Xmx2G -cp <classes> XiaDumpMain [out.bin] [stats.txt] [seed]
 */
public final class XiaDumpMain {
    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "tools/dev/out/xia_capital/dump.bin");
        Path stats = Path.of(args.length > 1 ? args[1] : out.resolveSibling("stats.txt").toString());
        if (out.getParent() != null) Files.createDirectories(out.getParent());

        long t0 = System.nanoTime();
        XiaBlueprint bp = args.length > 2 ? XiaCapitalPlanner.buildBlueprint(Long.parseLong(args[2]))
                : XiaCapitalPlanner.buildBlueprint();
        long t1 = System.nanoTime();

        List<String> palette = bp.palette();
        try (DataOutputStream os = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(out.toFile()), 1 << 20))) {
            os.write(new byte[]{'X', 'I', 'A', 'B', 'P', '1', 0, 0});
            os.writeInt(Integer.reverseBytes(bp.minX()));
            os.writeInt(Integer.reverseBytes(bp.minY()));
            os.writeInt(Integer.reverseBytes(bp.minZ()));
            os.writeInt(Integer.reverseBytes(bp.sizeX()));
            os.writeInt(Integer.reverseBytes(bp.sizeY()));
            os.writeInt(Integer.reverseBytes(bp.sizeZ()));
            os.writeInt(Integer.reverseBytes(palette.size()));
            for (String key : palette) {
                byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
                os.writeInt(Integer.reverseBytes(bytes.length));
                os.write(bytes);
            }
            // XiaBlueprint.raw() is already in (x, z, y) order with little-endian short ids on x86.
            short[] cells = bp.raw();
            byte[] buf = new byte[1 << 20];
            int p = 0;
            for (short cell : cells) {
                int v = cell & 0xFFFF;
                buf[p++] = (byte) (v & 0xFF);
                buf[p++] = (byte) ((v >>> 8) & 0xFF);
                if (p == buf.length) {
                    os.write(buf);
                    p = 0;
                }
            }
            if (p > 0) os.write(buf, 0, p);
        }
        long t2 = System.nanoTime();

        Map<String, Long> counts = bp.counts();
        long placed = 0, air = 0, unset = 0;
        for (short cell : bp.raw()) {
            int id = cell & 0xFFFF;
            if (id == 0) unset++;
            else if (id == 1) air++;
            else placed++;
        }
        List<String> lines = new ArrayList<>();
        lines.add("min=" + bp.minX() + "," + bp.minY() + "," + bp.minZ());
        lines.add("size=" + bp.sizeX() + "," + bp.sizeY() + "," + bp.sizeZ());
        lines.add("palette=" + palette.size());
        lines.add("cells_total=" + bp.raw().length);
        lines.add("cells_placed=" + placed);
        lines.add("cells_air=" + air);
        lines.add("cells_unset=" + unset);
        lines.add(String.format("build_seconds=%.3f write_seconds=%.3f", (t1 - t0) / 1e9, (t2 - t1) / 1e9));
        for (Map.Entry<String, Long> e : counts.entrySet()) {
            if (!"minecraft:air".equals(e.getKey())) {
                lines.add(String.format("count %8d  %s", e.getValue(), e.getKey()));
            }
        }
        if (stats.getParent() != null) Files.createDirectories(stats.getParent());
        Files.write(stats, lines);
        try (PrintWriter pw = new PrintWriter(Files.newBufferedWriter(stats, StandardCharsets.UTF_8))) {
            for (String l : lines) pw.println(l);
        }
        // print the most useful part of the report
        for (int i = 0; i < Math.min(lines.size(), 10); i++) System.out.println(lines.get(i));
        System.out.println("palette states: " + (palette.size() - 2));
        System.out.println("population: " + com.lwx.forgeborneodyssey.world.xia.XiaCapitalPopulation.summary()
                + ", matBeds=" + com.lwx.forgeborneodyssey.world.xia.XiaCapitalPopulation.matBedCount(bp));
        for (var core : com.lwx.forgeborneodyssey.world.xia.XiaCapitalPopulation.CORES) {
            System.out.println("  core " + core.kind() + " (" + core.x() + ",-1," + core.z() + ") " + core.name()
                    + " cap=" + core.adultCap() + "+" + core.childCap());
        }
        com.lwx.forgeborneodyssey.world.xia.XiaBlueprintQA.Report qa = com.lwx.forgeborneodyssey.world.xia.XiaCapitalPlanner.lastQaReport();
        if (qa != null) {
            System.out.println(qa.summary());
            try (PrintWriter pw = new PrintWriter(Files.newBufferedWriter(stats, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND))) {
                pw.println();
                pw.println(qa.summary());
                for (Map.Entry<String, Long> e : com.lwx.forgeborneodyssey.world.xia.XiaBlueprintQA.families(bp).entrySet()) {
                    pw.println(String.format("family %-16s %d", e.getKey(), e.getValue()));
                }
            }
        }
        System.out.println("dump bytes: " + Files.size(out));
        System.out.println("dump: " + out.toAbsolutePath());
        System.out.println("stats: " + stats.toAbsolutePath());
    }
}
