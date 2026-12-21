import com.lwx.forgeborneodyssey.world.xia.XiaCapitalPlanner;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import java.util.Arrays;

/** Offline regression check. Compile alongside XiaDumpMain and run with -Xmx2G. */
public final class XiaSeedCheck {
    private static XiaBlueprint checked(long seed) {
        XiaBlueprint bp = XiaCapitalPlanner.blueprint(seed);
        var qa = XiaCapitalPlanner.lastQaReport();
        System.out.println(seed + " " + qa.summary());
        if (!qa.ok()) throw new AssertionError(qa.samples());
        for (int z = 118; z <= 144; z++) {
            for (int x = -71; x <= -65; x++) {
                for (int y = 1; y <= 2; y++) {
                    if (bp.getId(x, y, z) != XiaBlueprint.AIR)
                        throw new AssertionError("Blocked avenue at " + x + "," + y + "," + z);
                }
            }
        }
        return bp;
    }

    public static void main(String[] args) {
        XiaBlueprint a = checked(42);
        XiaBlueprint b = checked(43);
        if (a != XiaCapitalPlanner.blueprint(42)) throw new AssertionError("Cache miss");
        int changed = 0;
        for (int x = a.minX(); x <= a.maxX(); x++) {
            for (int z = a.minZ(); z <= a.maxZ(); z++) {
                for (int y = a.minY(); y <= a.maxY(); y++) {
                    if (a.getKey(x, y, z).equals(b.getKey(x, y, z))) continue;
                    if (x >= -125 && x <= 60 && z >= -186 && z <= 53)
                        throw new AssertionError("Palace changed at " + x + "," + y + "," + z);
                    changed++;
                }
            }
        }
        if (changed == 0) throw new AssertionError("Seeds gave identical cities");
        XiaBlueprint copy = XiaCapitalPlanner.buildBlueprint(42);
        if (!a.palette().equals(copy.palette()) || !Arrays.equals(a.raw(), copy.raw()))
            throw new AssertionError("Same seed gave different blueprints");
        System.out.println("PASS. Changed cells outside palace: " + changed);
    }
}
