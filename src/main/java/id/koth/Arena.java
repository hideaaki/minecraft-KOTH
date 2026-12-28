package id.koth;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Area bukit yang dipilih pemain, disimpan supaya tidak hilang saat restart. */
public final class Arena {
    public static BlockPos pos1, pos2;
    private static String dim1 = "", dim2 = "";

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("raja-gunung-es.properties");
    }

    public static void set(int which, ServerLevel level, BlockPos pos) {
        if (which == 1) { pos1 = pos.immutable(); dim1 = level.dimension().toString(); }
        else { pos2 = pos.immutable(); dim2 = level.dimension().toString(); }
        save();
    }

    public static boolean ready() {
        return pos1 != null && pos2 != null && dim1.equals(dim2);
    }

    public static ServerLevel level(MinecraftServer server) {
        for (ServerLevel l : server.getAllLevels())
            if (l.dimension().toString().equals(dim1)) return l;
        return null;
    }

    public static int minX() { return Math.min(pos1.getX(), pos2.getX()); }
    public static int maxX() { return Math.max(pos1.getX(), pos2.getX()); }
    public static int minY() { return Math.min(pos1.getY(), pos2.getY()); }
    public static int maxY() { return Math.max(pos1.getY(), pos2.getY()); }
    public static int minZ() { return Math.min(pos1.getZ(), pos2.getZ()); }
    public static int maxZ() { return Math.max(pos1.getZ(), pos2.getZ()); }

    /** Kaki pemain ada di dalam area (toleransi 3 blok ke atas untuk lompat). */
    public static boolean contains(Vec3 p) {
        return p.x >= minX() && p.x < maxX() + 1
            && p.z >= minZ() && p.z < maxZ() + 1
            && p.y >= minY() && p.y <= maxY() + 3;
    }

    private static void save() {
        Properties pr = new Properties();
        if (pos1 != null) { pr.setProperty("pos1", String.valueOf(pos1.asLong())); pr.setProperty("dim1", dim1); }
        if (pos2 != null) { pr.setProperty("pos2", String.valueOf(pos2.asLong())); pr.setProperty("dim2", dim2); }
        try (Writer w = Files.newBufferedWriter(file())) {
            pr.store(w, "Raja Gunung Es");
        } catch (Exception e) {
            KothMod.LOGGER.warn("Gagal menyimpan arena", e);
        }
    }

    public static void load() {
        pos1 = pos2 = null;
        dim1 = dim2 = "";
        if (!Files.exists(file())) return;
        Properties pr = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            pr.load(r);
            if (pr.containsKey("pos1")) { pos1 = BlockPos.of(Long.parseLong(pr.getProperty("pos1"))); dim1 = pr.getProperty("dim1", ""); }
            if (pr.containsKey("pos2")) { pos2 = BlockPos.of(Long.parseLong(pr.getProperty("pos2"))); dim2 = pr.getProperty("dim2", ""); }
        } catch (Exception e) {
            KothMod.LOGGER.warn("Gagal membaca arena", e);
        }
    }
}
