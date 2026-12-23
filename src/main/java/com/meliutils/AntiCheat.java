package com.meliutils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Escaneo al entrar: pide al cliente que busque las palabras bloqueadas y expulsa si encuentra algo o no responde. */
public class AntiCheat {
    private static final Map<UUID, Long> pending = new HashMap<>();

    public static void request(ServerPlayer p) {
        if (!CoreApi.ok() || !MeliConfig.ANTICHEAT_ENABLED.get()) {
            return;
        }
        List<String> kws = new ArrayList<>(MeliConfig.KEYWORDS.get());
        pending.put(p.getUUID(), (long) p.getServer().getTickCount() + MeliConfig.TIMEOUT_SECONDS.get() * 20L);

        boolean guard = MeliConfig.GUARD_ENABLED.get();
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new ScanRequestPacket(
                kws,
                MeliConfig.GUARD_ACTION.get(),
                guard ? MeliConfig.GUARD_INTERVAL_SECONDS.get() : 0,
                new ArrayList<>(MeliConfig.ALLOWED_AGENTS.get())));
        if (guard) {
            GuardMonitor.start(p);
        }
    }

    public static void forget(UUID id) {
        pending.remove(id);
    }

    public static void onReport(ServerPlayer p, List<String> findings) {
        if (pending.remove(p.getUUID()) == null) {
            return;
        }
        if (findings.isEmpty()) {
            return;
        }
        String what = String.join(", ", findings.subList(0, Math.min(findings.size(), 5)));
        alertOps(p.getServer(), "[MeliUtils] " + p.getGameProfile().getName() + " expulsado, detectado: " + what);
        p.connection.disconnect(Component.literal("MeliUtils: cliente no permitido (" + findings.get(0) + ")"));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || pending.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Long>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> en = it.next();
            if (server.getTickCount() < en.getValue()) {
                continue;
            }
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p == null) {
                continue;
            }
            alertOps(server, "[MeliUtils] " + p.getGameProfile().getName() + " expulsado: no respondio a la verificacion.");
            p.connection.disconnect(Component.literal("MeliUtils: no se recibio la verificacion del cliente."));
        }
    }

    private static void alertOps(MinecraftServer server, String text) {
        Component msg = Component.literal(text);
        server.sendSystemMessage(msg);
        for (ServerPlayer op : server.getPlayerList().getPlayers()) {
            if (op.hasPermissions(2)) {
                op.sendSystemMessage(msg);
            }
        }
    }
}
