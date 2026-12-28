package id.koth;

import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Pengaturan permainan, tersimpan antar restart. */
public final class Settings {
    public static int seconds = 300;
    public static double snowPower = 0.6;
    public static boolean storm = true;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("raja-gunung-es-setting.properties");
    }

    public static void setSeconds(int s) {
        seconds = Math.max(30, Math.min(3600, s));
        save();
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("seconds", "" + seconds);
        p.setProperty("snowPower", "" + snowPower);
        p.setProperty("storm", "" + storm);
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Raja Gunung Es");
        } catch (Exception e) {
            KothMod.LOGGER.warn("Gagal menyimpan pengaturan", e);
        }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
            seconds = Integer.parseInt(p.getProperty("seconds", "300"));
            snowPower = Double.parseDouble(p.getProperty("snowPower", "0.6"));
            storm = Boolean.parseBoolean(p.getProperty("storm", "true"));
        } catch (Exception e) {
            KothMod.LOGGER.warn("Gagal membaca pengaturan", e);
        }
    }
}
