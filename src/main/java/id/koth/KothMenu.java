package id.koth;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.Arrays;
import java.util.List;

/** Menu pengaturan berbentuk peti: semua tombol diproses di server. */
public final class KothMenu extends ChestMenu {
    private final SimpleContainer box;

    private KothMenu(int id, Inventory inv, SimpleContainer box) {
        super(MenuType.GENERIC_9x3, id, inv, box, 3);
        this.box = box;
        refresh();
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new KothMenu(id, inv, new SimpleContainer(27)),
                Board.bold("❄ Atur Raja Gunung Es", 0x1F5F99)));
    }

    private void button(int slot, Item icon, String name, int color, String... info) {
        ItemStack s = new ItemStack(icon);
        s.set(DataComponents.CUSTOM_NAME, Board.bold(name, color));
        List<Component> lore = Arrays.stream(info).<Component>map(l -> Board.text(l, Board.GRAY)).toList();
        s.set(DataComponents.LORE, new ItemLore(lore));
        box.setItem(slot, s);
    }

    private void refresh() {
        for (int i = 0; i < 27; i++) button(i, Items.SNOW_BLOCK, " ", Board.WHITE);
        button(2, Items.REDSTONE_BLOCK, "-1 menit", Board.RED);
        button(3, Items.ARROW, "-10 detik", Board.RED);
        button(4, Items.CLOCK, "Waktu: " + KothGame.clock(Settings.seconds), Board.GOLD, "Lama satu ronde");
        button(5, Items.ARROW, "+10 detik", Board.GREEN);
        button(6, Items.EMERALD_BLOCK, "+1 menit", Board.GREEN);
        button(10, ModStuff.BOLA, "Dorongan: " + String.format("%.1f", Settings.snowPower), Board.AQUA, "Klik kiri +0.2", "Klik kanan -0.2");
        button(14, Items.BLUE_ICE, "Badai Salju: " + onOff(Settings.storm), Board.AQUA, "Poin x2 di 30 detik terakhir");
        button(16, ModStuff.PEMILIH, "Ambil Pemilih", Board.YELLOW, "Klik kiri = pos1, klik kanan = pos2");
        button(21, Items.GOLDEN_HELMET, "MULAI", Board.GREEN, Arena.ready() ? "Area siap" : "Area belum dipilih");
        button(23, Items.BARRIER, "STOP", Board.RED);
        broadcastChanges();
    }

    private static String onOff(boolean b) { return b ? "NYALA" : "MATI"; }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (!(player instanceof ServerPlayer sp) || slot < 0 || slot >= 27 || input != ContainerInput.PICKUP) return;
        if (!KothMod.isOp(sp)) return;
        switch (slot) {
            case 2 -> Settings.setSeconds(Settings.seconds - 60);
            case 3 -> Settings.setSeconds(Settings.seconds - 10);
            case 5 -> Settings.setSeconds(Settings.seconds + 10);
            case 6 -> Settings.setSeconds(Settings.seconds + 60);
            case 10 -> Settings.snowPower = Math.max(0, Math.min(3, Settings.snowPower + (button == 0 ? 0.2 : -0.2)));
            case 14 -> Settings.storm = !Settings.storm;
            case 16 -> KothMod.giveWand(sp);
            case 21 -> {
                String error = KothGame.start(sp.level().getServer(), Settings.seconds);
                if (error == null) { sp.closeContainer(); return; }
                sp.sendSystemMessage(Board.text(error, Board.RED));
            }
            case 23 -> KothGame.stop(sp.level().getServer(), true);
            default -> { return; }
        }
        Settings.save();
        refresh();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
