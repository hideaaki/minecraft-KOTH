package id.koth;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KothMod implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("rajagunungs");

    static boolean isOp(ServerPlayer p) {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    static void giveWand(ServerPlayer p) {
        p.getInventory().add(new ItemStack(ModStuff.PEMILIH));
    }

    @Override
    public void onInitialize() {
        ModStuff.init();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { Arena.load(); Settings.load(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> KothGame.stop(s, false));
        ServerTickEvents.END_SERVER_TICK.register(KothGame::tick);

        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> select(1, player, world, hand, pos));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> select(2, player, world, hand, hit.getBlockPos()));

        CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(Commands.literal("koth")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("menu").executes(c -> {
                ServerPlayer p = c.getSource().getPlayer();
                if (p == null) return fail(c, "Harus dijalankan oleh pemain.");
                KothMenu.open(p);
                return 1;
            }))
            .then(Commands.literal("waktu")
                .then(Commands.argument("menit", IntegerArgumentType.integer(0, 60))
                    .executes(c -> time(c, 0))
                    .then(Commands.argument("detik", IntegerArgumentType.integer(0, 59))
                        .executes(c -> time(c, IntegerArgumentType.getInteger(c, "detik"))))))
            .then(Commands.literal("tambah")
                .then(Commands.argument("detik", IntegerArgumentType.integer(-3600, 3600)).executes(c ->
                    KothGame.addTime(IntegerArgumentType.getInteger(c, "detik"))
                        ? ok(c, "Waktu ronde diubah.") : fail(c, "Game belum berjalan."))))
            .then(Commands.literal("wand").executes(this::wand))
            .then(Commands.literal("pos1").executes(c -> here(c, 1)))
            .then(Commands.literal("pos2").executes(c -> here(c, 2)))
            .then(Commands.literal("start")
                .executes(c -> start(c, Settings.seconds))
                .then(Commands.argument("detik", IntegerArgumentType.integer(10, 3600))
                    .executes(c -> start(c, IntegerArgumentType.getInteger(c, "detik")))))
            .then(Commands.literal("stop").executes(c -> {
                if (!KothGame.running()) return fail(c, "Game belum berjalan.");
                KothGame.stop(c.getSource().getServer(), true);
                return 1;
            }))
            .then(Commands.literal("dorongan")
                .then(Commands.argument("kekuatan", DoubleArgumentType.doubleArg(0, 3)).executes(c -> {
                    Settings.snowPower = DoubleArgumentType.getDouble(c, "kekuatan");
                    Settings.save();
                    return ok(c, "Kekuatan bola salju: " + Settings.snowPower);
                })))
            .then(Commands.literal("info").executes(c -> ok(c,
                "pos1: " + fmt(Arena.pos1) + " | pos2: " + fmt(Arena.pos2) + (Arena.ready() ? " | siap" : " | belum siap"))))
        ));
    }

    private static InteractionResult select(int which, Player player, Level world, InteractionHand hand, BlockPos pos) {
        if (world.isClientSide() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(ModStuff.PEMILIH)) return InteractionResult.PASS;
        ServerPlayer sp = (ServerPlayer) player;
        if (!isOp(sp)) return InteractionResult.PASS;
        if (KothGame.running()) {
            sp.sendSystemMessage(Component.literal("Stop game dulu sebelum mengubah area."));
        } else {
            Arena.set(which, (ServerLevel) world, pos);
            sp.sendSystemMessage(Component.literal("pos" + which + " = " + fmt(pos)).withStyle(st -> st.withColor(Board.AQUA)));
        }
        return InteractionResult.SUCCESS;
    }

    private int wand(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return fail(c, "Harus dijalankan oleh pemain.");
        giveWand(p);
        return ok(c, "Klik kiri blok = pos1, klik kanan blok = pos2.");
    }

    private int here(CommandContext<CommandSourceStack> c, int which) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return fail(c, "Harus dijalankan oleh pemain.");
        if (KothGame.running()) return fail(c, "Stop game dulu.");
        BlockPos pos = p.blockPosition().below();
        Arena.set(which, c.getSource().getLevel(), pos);
        return ok(c, "pos" + which + " = " + fmt(pos));
    }

    private int time(CommandContext<CommandSourceStack> c, int sec) {
        Settings.setSeconds(IntegerArgumentType.getInteger(c, "menit") * 60 + sec);
        return ok(c, "Waktu ronde: " + KothGame.clock(Settings.seconds));
    }

    private int start(CommandContext<CommandSourceStack> c, int seconds) {
        String error = KothGame.start(c.getSource().getServer(), seconds);
        return error == null ? ok(c, "Game dimulai: " + seconds + " detik.") : fail(c, error);
    }

    private static String fmt(BlockPos p) {
        return p == null ? "-" : p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg).withStyle(st -> st.withColor(Board.AQUA)), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
