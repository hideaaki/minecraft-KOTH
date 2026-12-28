package id.koth;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.List;

/** Scoreboard samping tanpa angka merah. */
public final class Board {
    private static final String NAME = "koth_board";

    public static void remove(MinecraftServer server) {
        Scoreboard sb = server.getScoreboard();
        Objective old = sb.getObjective(NAME);
        if (old != null) sb.removeObjective(old);
    }

    public static void draw(MinecraftServer server, List<Component> lines) {
        Scoreboard sb = server.getScoreboard();
        Objective obj = sb.getObjective(NAME);
        if (obj == null) {
            obj = sb.addObjective(NAME, ObjectiveCriteria.DUMMY, title(),
                    ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
            sb.setDisplayObjective(DisplaySlot.SIDEBAR, obj);
        }
        for (int i = 0; i < 15; i++) {
            ScoreHolder holder = ScoreHolder.forNameOnly("koth_line_" + i);
            if (i < lines.size()) {
                var score = sb.getOrCreatePlayerScore(holder, obj);
                score.set(15 - i);
                score.display(lines.get(i));
            } else {
                sb.resetSinglePlayerScore(holder, obj);
            }
        }
    }

    /** Kilau yang bergerak di judul. */
    public static void shine(MinecraftServer server, int frame) {
        Objective obj = server.getScoreboard().getObjective(NAME);
        if (obj == null) return;
        MutableComponent out = Component.empty();
        String t = "❄ RAJA GUNUNG ES ❄";
        for (int i = 0; i < t.length(); i++) {
            int d = Math.abs(i - frame % (t.length() + 6));
            out.append(bold(String.valueOf(t.charAt(i)), d == 0 ? WHITE : d == 1 ? 0xC8F0FF : d == 2 ? 0x8CDCFF : 0x3FB8FF));
        }
        obj.setDisplayName(out);
    }

    private static Component title() {
        String text = "❄ RAJA GUNUNG ES ❄";
        int[] colors = {0xFFFFFF, 0xD6F4FF, 0xADE8FF, 0x7FD8FF, 0x55C8FF};
        MutableComponent out = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            int color = colors[Math.min(i, text.length() - 1 - i) % colors.length];
            out.append(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(s -> s.withColor(color).withBold(true)));
        }
        return out;
    }

    public static final int WHITE = 0xFFFFFF, GRAY = 0xAAAAAA, AQUA = 0x55FFFF, DARK_AQUA = 0x00AAAA,
            GREEN = 0x55FF55, RED = 0xFF5555, GOLD = 0xFFAA00, YELLOW = 0xFFFF55;

    public static MutableComponent bold(String s, int color) {
        return Component.literal(s).withStyle(st -> st.withColor(color).withBold(true));
    }

    public static MutableComponent text(String s, int color) {
        return Component.literal(s).withStyle(st -> st.withColor(color));
    }
}
