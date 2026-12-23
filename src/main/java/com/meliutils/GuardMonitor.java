package com.meliutils;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Lado servidor del guard: recibe los latidos y expulsa si hay hallazgos o si el cliente deja de enviarlos. */
public class GuardMonitor {
    private static final Map<UUID, Long> lastBeat = new HashMap<>();

    public static void start(ServerPlayer p) {
        lastBeat.put(p.getUUID(), (long) p.getServer().getTickCount());
    }

    public static void forget(UUID id) {
        lastBeat.remove(id);
    }

    public static void onReport(ServerPlayer p, List<String> findings) {
        if (!lastBeat.containsKey(p.getUUID())) {
            return; // no lo esperabamos (guard apagado o ya expulsado)
        }
        MinecraftServer server = p.getServer();
        lastBeat.put(p.getUUID(), (long) server.getTickCount());
        if (findings.isEmpty()) {
            return;
        }
        lastBeat.remove(p.getUUID());
        String what = String.join(", ", findings.subList(0, Math.min(findings.size(), 5)));
        alertOps(server, "[MeliUtils] " + p.getGameProfile().getName() + " expulsado (guard): " + what);
        p.connection.disconnect(Component.literal("MeliUtils: cliente no permitido (" + findings.get(0) + ")"));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || lastBeat.isEmpty()) {
            return;
        }
        // Margen: 2 intervalos (los latidos varian +-30%) + el timeout de respuesta
        long allowed = (2L * MeliConfig.GUARD_INTERVAL_SECONDS.get() + MeliConfig.TIMEOUT_SECONDS.get()) * 20L;
        Iterator<Map.Entry<UUID, Long>> it = lastBeat.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> en = it.next();
            if (server.getTickCount() - en.getValue() < allowed) {
                continue;
            }
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p == null) {
                continue;
            }
            alertOps(server, "[MeliUtils] " + p.getGameProfile().getName() + " expulsado: el guard dejo de responder.");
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
