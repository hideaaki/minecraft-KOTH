package id.koth;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.*;

import static id.koth.Board.bold;
import static id.koth.Board.text;

public final class KothGame {
    private static final int COUNTDOWN = 5 * 20;

    private static boolean running;
    private static int ticks, duration;
    private static ServerLevel level;
    private static UUID king;
    private static boolean contested;
    private static final Set<UUID> players = new LinkedHashSet<>();
    private static final Map<UUID, Integer> held = new HashMap<>(); // dalam tick
    private static final Map<UUID, String> names = new HashMap<>();
    private static final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Raja Gunung Es"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    public static boolean running() { return running; }

    public static boolean isPlaying(ServerPlayer p) {
        return running && ticks >= COUNTDOWN && players.contains(p.getUUID());
    }

    /** Mengembalikan pesan error, atau null kalau berhasil. */
    public static String start(MinecraftServer server, int seconds) {
        if (running) return "Game sudah berjalan. Pakai /koth stop dulu.";
        if (!Arena.ready()) return "Area belum lengkap. Pilih pos1 dan pos2 di dimensi yang sama.";
        level = Arena.level(server);
        if (level == null) return "Dimensi arena tidak ditemukan.";
        players.clear(); held.clear(); names.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            players.add(p.getUUID());
            names.put(p.getUUID(), p.getScoreboardName());
            giveItems(p);
        }
        if (players.isEmpty()) return "Tidak ada pemain.";
        running = true;
        ticks = 0;
        duration = seconds * 20;
        king = null;
        contested = false;
        Board.remove(server);
        return null;
    }

    public static void stop(MinecraftServer server, boolean announce) {
        if (!running) return;
        running = false;
        if (announce) announceWinner(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (players.contains(p.getUUID())) cleanup(p);
        }
        bar.removeAllPlayers();
        Board.remove(server);
    }

    public static void tick(MinecraftServer server) {
        if (!running) return;
        ticks++;
        List<ServerPlayer> online = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (players.contains(p.getUUID())) online.add(p);
        }
        if (ticks % 20 == 1) for (ServerPlayer p : online) bar.addPlayer(p);
        if (ticks % 5 == 0) outline();

        if (ticks < COUNTDOWN) {
            if (ticks % 20 == 1) {
                int n = (COUNTDOWN - ticks) / 20 + 1;
                for (ServerPlayer p : online) title(p, bold("" + n, Board.AQUA), text("Bersiap...", Board.GRAY));
                sound(online, ModStuff.S_HITUNG);
            }
            return;
        }
        if (ticks == COUNTDOWN) {
            for (ServerPlayer p : online) title(p, bold("MULAI!", Board.GREEN), text("Rebut puncaknya!", Board.WHITE));
            sound(online, ModStuff.S_MULAI);
        }

        // Siapa yang ada di puncak? Poin hanya jalan kalau sendirian.
        List<ServerPlayer> onHill = new ArrayList<>();
        for (ServerPlayer p : online) {
            if (p.isAlive() && !p.isSpectator() && p.level() == level && Arena.contains(p.position())) onHill.add(p);
        }
        UUID now = onHill.size() == 1 ? onHill.get(0).getUUID() : null;
        contested = onHill.size() > 1;
        if (now != null) {
            held.merge(now, storm() ? 2 : 1, Integer::sum);
            if (ticks % 5 == 0) crown(onHill.get(0));
            if (!now.equals(king)) {
                Component msg = text("♛ " + names.get(now) + " menguasai puncak!", Board.GOLD);
                for (ServerPlayer p : online) p.sendSystemMessage(msg);
                sound(online, ModStuff.S_REBUT);
            }
        }
        king = now;

        for (ServerPlayer p : online) {
            // Tidak bisa mati karena dipukul atau jatuh, tapi tetap terdorong
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 4, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, false, false));
            if (ticks % 100 == 0) {
                if (!p.getInventory().contains(x -> x.is(ModStuff.TONGKAT))) giveItems(p);
                else refillSnow(p);
            }
        }

        int played = ticks - COUNTDOWN;
        if (Settings.storm && duration > 600 && duration - played == 600) {
            for (ServerPlayer p : online) title(p, bold("BADAI SALJU!", Board.AQUA), text("Poin puncak x2", Board.WHITE));
            sound(online, ModStuff.S_BADAI);
        }
        if (storm() && ticks % 4 == 0) {
            for (ServerPlayer p : online) p.level().sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 3, p.getZ(), 25, 5, 1.5, 5, 0.02);
        }
        if (ticks % 10 == 0) update(server);
        if (ticks - COUNTDOWN >= duration) stop(server, true);
    }

    private static boolean storm() {
        return Settings.storm && duration > 600 && duration - (ticks - COUNTDOWN) <= 600;
    }

    private static void crown(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20, 0, false, false));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + ticks * 0.1;
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.45, p.getY() + 2.3,
                    p.getZ() + Math.sin(a) * 0.45, 1, 0, 0, 0, 0);
        }
    }

    public static boolean addTime(int seconds) {
        if (!running) return false;
        duration = Math.max(ticks - COUNTDOWN + 200, duration + seconds * 20);
        return true;
    }

    private static List<Map.Entry<UUID, Integer>> ranking() {
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>();
        for (UUID id : players) list.add(Map.entry(id, held.getOrDefault(id, 0)));
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list;
    }

    private static void update(MinecraftServer server) {
        int left = Math.max(0, duration - (ticks - COUNTDOWN)) / 20;
        String status = contested ? "⚔ DIPEREBUTKAN" : king == null ? "○ Puncak kosong" : "♛ " + names.get(king);
        int color = contested ? Board.RED : king == null ? Board.GRAY : Board.GOLD;

        List<Component> lines = new ArrayList<>();
        lines.add(text("━━━━━━━━━━━━━━━━", Board.DARK_AQUA));
        lines.add(text("⌛ Sisa: ", Board.WHITE).append(text(clock(left), left <= 10 ? Board.RED : Board.AQUA)));
        lines.add(text(bar(duration == 0 ? 0 : (double) left * 20 / duration), Board.AQUA));
        if (storm()) lines.add(bold("❄ BADAI SALJU x2 ❄", Board.AQUA));
        lines.add(text(status, color));
        lines.add(text(" ", Board.WHITE));
        lines.add(bold("PERINGKAT", Board.AQUA));
        var rank = ranking();
        String[] medal = {"①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧"};
        int[] mc = {Board.GOLD, Board.WHITE, Board.YELLOW};
        for (int i = 0; i < Math.min(rank.size(), 7); i++) {
            var e = rank.get(i);
            lines.add(text(medal[i] + " " + names.get(e.getKey()) + "  ", i < 3 ? mc[i] : Board.GRAY)
                    .append(text(clock(e.getValue() / 20), Board.GREEN)));
        }
        lines.add(text("━━━━━━━━━━━━━━━━ ", Board.DARK_AQUA));
        Board.draw(server, lines);
        Board.shine(server, ticks / 10);

        bar.setName(bold(status + "  |  " + clock(left), color));
        bar.setProgress(Math.max(0f, Math.min(1f, 1f - (float) (ticks - COUNTDOWN) / duration)));
    }

    private static void announceWinner(MinecraftServer server) {
        var rank = ranking();
        int best = rank.isEmpty() ? 0 : rank.get(0).getValue();
        List<String> winners = new ArrayList<>();
        for (var e : rank) if (best > 0 && e.getValue() == best) winners.add(names.get(e.getKey()));
        String head = winners.isEmpty() ? "Tidak ada pemenang" : winners.size() > 1 ? "SERI!" : "♛ " + winners.get(0);
        String sub = winners.isEmpty() ? "Puncak tidak pernah dikuasai" : String.join(", ", winners) + " - " + clock(best / 20);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, bold(head, Board.GOLD), text(sub, Board.AQUA));
            p.sendSystemMessage(bold("❄ Hasil Raja Gunung Es ❄", Board.AQUA));
            for (int i = 0; i < rank.size(); i++) {
                var e = rank.get(i);
                p.sendSystemMessage(text((i + 1) + ". " + names.get(e.getKey()) + " - " + clock(e.getValue() / 20), Board.WHITE));
            }
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModStuff.S_MENANG, SoundSource.PLAYERS, 1f, 1f);
        }
    }

    private static String bar(double part) {
        int full = (int) Math.round(Math.max(0, Math.min(1, part)) * 16);
        return "▰".repeat(full) + "▱".repeat(16 - full);
    }

    static String clock(int s) {
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static void title(ServerPlayer p, Component main, Component sub) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(main));
    }

    private static void sound(List<ServerPlayer> list, SoundEvent event) {
        for (ServerPlayer p : list) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), event, SoundSource.PLAYERS, 1f, 1f);
        }
    }

    private static void outline() {
        double y = Arena.maxY() + 1.2;
        double x0 = Arena.minX(), x1 = Arena.maxX() + 1, z0 = Arena.minZ(), z1 = Arena.maxZ() + 1;
        var type = king != null ? ParticleTypes.END_ROD : ParticleTypes.SNOWFLAKE;
        for (double x = x0; x <= x1; x++) { dot(type, x, y, z0); dot(type, x, y, z1); }
        for (double z = z0; z <= z1; z++) { dot(type, x0, y, z); dot(type, x1, y, z); }
        double rise = (ticks % 40) / 10.0;
        for (double x : new double[]{x0, x1}) for (double z : new double[]{z0, z1}) dot(ParticleTypes.END_ROD, x, y + rise, z);
    }

    private static void dot(net.minecraft.core.particles.SimpleParticleType type, double x, double y, double z) {
        level.sendParticles(type, x, y, z, 1, 0, 0, 0, 0);
    }

    private static boolean ours(ItemStack s) {
        return s.is(ModStuff.TONGKAT) || s.is(ModStuff.BOLA);
    }

    private static void giveItems(ServerPlayer p) {
        cleanup(p);
        ItemStack stick = new ItemStack(ModStuff.TONGKAT);
        var knockback = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK);
        stick.enchant(knockback, 2);
        p.getInventory().add(stick);
        p.getInventory().add(new ItemStack(ModStuff.BOLA, 16));
    }

    private static void refillSnow(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ModStuff.BOLA)) {
                if (s.getCount() < 16) s.grow(1);
                return;
            }
        }
        inv.add(new ItemStack(ModStuff.BOLA));
    }

    private static void cleanup(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ours(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        }
    }
}
