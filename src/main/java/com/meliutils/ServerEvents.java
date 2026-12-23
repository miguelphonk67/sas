package com.meliutils;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

public class ServerEvents {
    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();

        d.register(Commands.literal("ragelock")
                .requires(s -> s.hasPermission(2) && CoreApi.ok())
                .then(Commands.literal("on")
                        .then(Commands.argument("targets", EntityArgument.players()).executes(c -> set(c, true))))
                .then(Commands.literal("off")
                        .then(Commands.argument("targets", EntityArgument.players()).executes(c -> set(c, false))))
                .then(Commands.literal("list").executes(this::list)));

        d.register(Commands.literal("meliutils")
                .requires(src -> src.hasPermission(2) && CoreApi.ok())
                .then(Commands.literal("scan")
                        .then(Commands.argument("targets", EntityArgument.players()).executes(c -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(c, "targets");
                            for (ServerPlayer p : players) {
                                AntiCheat.request(p);
                            }
                            c.getSource().sendSuccess(() -> Component.literal(
                                    "Verificacion enviada a " + players.size() + " jugador(es)"), true);
                            return players.size();
                        })))
                .then(Commands.literal("mods")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(c -> ModsCheck.request(c.getSource(), EntityArgument.getPlayer(c, "target")))))
                .then(Commands.literal("whitelist").requires(ModsCheck::canManage)
                        .then(Commands.literal("capture")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> ModsCheck.capture(c.getSource(), EntityArgument.getPlayer(c, "target")))))
                        .then(Commands.literal("on").executes(c -> ModsCheck.setEnabled(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> ModsCheck.setEnabled(c.getSource(), false)))
                        .then(Commands.literal("list").executes(c -> ModsCheck.listAllowed(c.getSource())))));
    }

    private int set(CommandContext<CommandSourceStack> c, boolean value) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(c, "targets");
        LockData data = LockData.get(c.getSource().getServer());
        for (ServerPlayer p : players) {
            data.set(p.getUUID(), value);
            Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new LockPacket(value));
        }
        c.getSource().sendSuccess(() -> Component.literal("Anti-ragequit " + (value ? "ACTIVADO" : "DESACTIVADO")
                + " para " + players.size() + " jugador(es)"), true);
        return players.size();
    }

    private int list(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        LockData data = LockData.get(server);
        StringBuilder sb = new StringBuilder();
        for (UUID id : data.all()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(p != null ? p.getGameProfile().getName() : id + " (offline)");
        }
        String out = sb.length() == 0 ? "Nadie est\u00e1 bloqueado" : "Bloqueados: " + sb;
        c.getSource().sendSuccess(() -> Component.literal(out), false);
        return data.all().size();
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!CoreApi.ok()) {
            return;
        }
        if (e.getEntity() instanceof ServerPlayer sp) {
            if (LockData.get(sp.getServer()).isLocked(sp.getUUID())) {
                Net.CH.send(PacketDistributor.PLAYER.with(() -> sp), new LockPacket(true));
            }
            AntiCheat.request(sp);
            ModsCheck.verify(sp);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            AntiCheat.tick(e.getServer());
            ModsCheck.tick(e.getServer());
            GuardMonitor.tick(e.getServer());
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            AntiCheat.forget(sp.getUUID());
            ModsCheck.forget(sp.getUUID());
            GuardMonitor.forget(sp.getUUID());
            if (LockData.get(sp.getServer()).isLocked(sp.getUUID())) {
                Component msg = Component.literal("[MeliUtils] " + sp.getGameProfile().getName()
                        + " se desconect\u00f3 estando bloqueado.");
                for (ServerPlayer op : sp.getServer().getPlayerList().getPlayers()) {
                    if (op.hasPermissions(2)) {
                        op.sendSystemMessage(msg);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent e) {
        if (!CoreApi.ok()) {
            LogUtils.getLogger().error("[MeliUtils] DESACTIVADO: falta MeliCore en el servidor.");
        }
    }
}
