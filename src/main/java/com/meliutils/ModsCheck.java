package com.meliutils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.PacketDistributor;

public class ModsCheck {
    private static final UUID CONSOLE = new UUID(0L, 0L);
    private static final Map<UUID, Req> pending = new HashMap<>();

    private enum Mode { SHOW, CAPTURE, VERIFY }

    private record Req(UUID requester, long deadline, Mode mode) {
    }

    // ---------------------------------------------------------------- comandos

    /** /meliutils mods <jugador>: muestra los mods (igual que antes, ahora tambien se pide el hash). */
    public static int request(CommandSourceStack src, ServerPlayer target) {
        return start(src, target, Mode.SHOW, "Pidiendo los mods de ");
    }

    /** /meliutils whitelist capture <jugador>: guarda los mods de ese jugador como la lista permitida. */
    public static int capture(CommandSourceStack src, ServerPlayer target) {
        return start(src, target, Mode.CAPTURE, "Capturando la lista de mods de ");
    }

    private static int start(CommandSourceStack src, ServerPlayer target, Mode mode, String msg) {
        Entity e = src.getEntity();
        UUID requester = e instanceof ServerPlayer sp ? sp.getUUID() : CONSOLE;
        pending.put(target.getUUID(), new Req(requester, src.getServer().getTickCount() + 200L, mode));
        Net.CH.send(PacketDistributor.PLAYER.with(() -> target), new ModsRequestPacket());
        src.sendSuccess(() -> Component.literal(msg + target.getGameProfile().getName() + "..."), false);
        return 1;
    }

    public static int setEnabled(CommandSourceStack src, boolean value) {
        MeliConfig.MODLIST_ENABLED.set(value);
        MeliConfig.MODLIST_ENABLED.save();
        src.sendSuccess(() -> Component.literal("Whitelist de mods " + (value ? "ACTIVADA" : "DESACTIVADA")
                + " (" + MeliConfig.MODLIST.get().size() + " jars en la lista)"), true);
        return 1;
    }

    public static int listAllowed(CommandSourceStack src) {
        List<? extends String> list = MeliConfig.MODLIST.get();
        src.sendSuccess(() -> Component.literal("Whitelist de mods: "
                + (MeliConfig.MODLIST_ENABLED.get() ? "activada" : "desactivada") + ", " + list.size() + " jars"), false);
        for (String l : list) {
            src.sendSuccess(() -> Component.literal(" - " + nameOf(l)).withStyle(ChatFormatting.GRAY), false);
        }
        return list.size();
    }

    // ---------------------------------------------------------------- permisos

    /** Quien puede usar /meliutils whitelist ...: consola, o un OP nivel 4 que ademas este en 'admins' (si la lista no esta vacia). */
    public static boolean canManage(CommandSourceStack src) {
        if (!src.hasPermission(4)) {
            return false;
        }
        if (src.getEntity() instanceof ServerPlayer p) {
            List<? extends String> admins = MeliConfig.MODLIST_ADMINS.get();
            return admins.isEmpty() || isAdmin(p);
        }
        return true; // consola
    }

    private static boolean isAdmin(ServerPlayer p) {
        String name = p.getGameProfile().getName();
        String uuid = p.getUUID().toString();
        for (String a : MeliConfig.MODLIST_ADMINS.get()) {
            if (a.equalsIgnoreCase(name) || a.equalsIgnoreCase(uuid)) {
                return true;
            }
        }
        return false;
    }

    private static boolean exempt(ServerPlayer p) {
        if (!MeliConfig.MODLIST_EXEMPT_OPS.get()) {
            return false;
        }
        return MeliConfig.MODLIST_ADMINS.get().isEmpty() ? p.hasPermissions(2) : isAdmin(p);
    }

    // ---------------------------------------------------------------- verificacion al entrar

    /** Se llama al entrar un jugador. No hace nada si la whitelist esta apagada. */
    public static void verify(ServerPlayer p) {
        if (!CoreApi.ok() || !MeliConfig.MODLIST_ENABLED.get()) {
            return;
        }
        if (exempt(p)) {
            return;
        }
        long deadline = p.getServer().getTickCount() + MeliConfig.TIMEOUT_SECONDS.get() * 20L;
        pending.put(p.getUUID(), new Req(CONSOLE, deadline, Mode.VERIFY));
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new ModsRequestPacket());
    }

    public static void forget(UUID id) {
        pending.remove(id);
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || pending.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Req>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Req> en = it.next();
            if (server.getTickCount() < en.getValue().deadline()) {
                continue;
            }
            it.remove();
            ServerPlayer t = server.getPlayerList().getPlayer(en.getKey());
            String name = t != null ? t.getGameProfile().getName() : en.getKey().toString();
            if (en.getValue().mode() == Mode.VERIFY) {
                if (t != null) {
                    alertOps(server, "[MeliUtils] " + name + " expulsado: no envio la lista de mods.");
                    t.connection.disconnect(Component.literal("MeliUtils: no se recibio la lista de mods."));
                }
            } else {
                reply(server, en.getValue().requester(),
                        Component.literal(name + " no respondio (puede tener el mod modificado).").withStyle(ChatFormatting.RED));
            }
        }
    }

    // ---------------------------------------------------------------- reporte del cliente

    public static void onReport(ServerPlayer target, List<String> loaded, List<String> extra) {
        Req r = pending.remove(target.getUUID());
        if (r == null) {
            return;
        }
        switch (r.mode()) {
            case VERIFY -> evaluate(target, loaded, extra);
            case CAPTURE -> doCapture(target, r.requester(), loaded, extra);
            case SHOW -> show(target, r.requester(), loaded, extra);
        }
    }

    private static void evaluate(ServerPlayer target, List<String> loaded, List<String> extra) {
        Map<String, String> have = hashes(loaded, extra);   // sha -> jar
        Map<String, String> allowed = allowed();            // sha -> jar
        List<String> unknown = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> en : have.entrySet()) {
            if (!allowed.containsKey(en.getKey())) {
                unknown.add(en.getValue());
            }
        }
        for (Map.Entry<String, String> en : allowed.entrySet()) {
            if (!have.containsKey(en.getKey())) {
                missing.add(en.getValue());
            }
        }
        if (unknown.isEmpty() && missing.isEmpty()) {
            return;
        }
        MinecraftServer server = target.getServer();
        String who = target.getGameProfile().getName();
        alertOps(server, "[MeliUtils] " + who + " expulsado por mods: " + unknown.size() + " no permitidos"
                + (unknown.isEmpty() ? "" : " (" + preview(unknown) + ")")
                + ", " + missing.size() + " faltan" + (missing.isEmpty() ? "" : " (" + preview(missing) + ")"));
        String reason = !unknown.isEmpty()
                ? "Mods no permitidos: " + preview(unknown)
                : "Faltan mods: " + preview(missing);
        target.connection.disconnect(Component.literal("MeliUtils: " + reason));
    }

    private static void doCapture(ServerPlayer target, UUID requester, List<String> loaded, List<String> extra) {
        List<String> entries = new ArrayList<>();
        for (Map.Entry<String, String> en : hashes(loaded, extra).entrySet()) {
            entries.add(en.getValue() + "|" + en.getKey());
        }
        MeliConfig.MODLIST.set(entries);
        MeliConfig.MODLIST.save();
        reply(target.getServer(), requester, Component.literal("Lista guardada con " + entries.size()
                + " jars de " + target.getGameProfile().getName()
                + ". Activala con /meliutils whitelist on").withStyle(ChatFormatting.GREEN));
    }

    private static void show(ServerPlayer target, UUID requester, List<String> loaded, List<String> extra) {
        MinecraftServer server = target.getServer();
        List<? extends String> kws = MeliConfig.KEYWORDS.get();
        reply(server, requester, Component.literal("== Mods de " + target.getGameProfile().getName()
                + " (" + loaded.size() + " jars) ==").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        int shown = 0;
        for (String line : loaded) {
            if (shown++ >= 300) {
                reply(server, requester, Component.literal("... (lista recortada)"));
                break;
            }
            String ids = idsOf(line);
            boolean bad = isBlocked(line, kws);
            MutableComponent c = Component.literal((bad ? "\u26a0 " : "") + nameOf(line))
                    .withStyle(bad ? ChatFormatting.RED : ChatFormatting.GREEN)
                    .append(Component.literal("  ->  " + ids).withStyle(ChatFormatting.GRAY));
            reply(server, requester, c);
        }
        if (!extra.isEmpty()) {
            reply(server, requester, Component.literal("-- En la carpeta mods pero NO cargados:").withStyle(ChatFormatting.YELLOW));
            int n = 0;
            for (String f : extra) {
                if (n++ >= 100) {
                    reply(server, requester, Component.literal("... (recortado)"));
                    break;
                }
                boolean bad = isBlocked(f, kws);
                reply(server, requester, Component.literal((bad ? "\u26a0 " : "") + nameOf(f))
                        .withStyle(bad ? ChatFormatting.RED : ChatFormatting.YELLOW));
            }
        }
    }

    // ---------------------------------------------------------------- utilidades

    /** sha256 -> nombre del jar, con lo que reporto el cliente. Una linea sin hash valido nunca coincide. */
    private static Map<String, String> hashes(List<String> loaded, List<String> extra) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String l : loaded) {
            out.put(shaOf(l), nameOf(l));
        }
        for (String e : extra) {
            out.put(shaOf(e), nameOf(e));
        }
        return out;
    }

    private static Map<String, String> allowed() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String l : MeliConfig.MODLIST.get()) {
            out.put(shaOf(l), nameOf(l));
        }
        return out;
    }

    private static String nameOf(String line) {
        int i = line.indexOf('|');
        return i < 0 ? line : line.substring(0, i);
    }

    private static String idsOf(String line) {
        int a = line.indexOf('|');
        int b = line.lastIndexOf('|');
        return a < 0 || b <= a ? "" : line.substring(a + 1, b);
    }

    private static String shaOf(String line) {
        int i = line.lastIndexOf('|');
        String s = i < 0 ? "" : line.substring(i + 1).toLowerCase(Locale.ROOT);
        return s.matches("[0-9a-f]{64}") ? s : "invalid:" + nameOf(line);
    }

    private static String preview(List<String> names) {
        String s = String.join(", ", names.subList(0, Math.min(names.size(), 3)));
        return names.size() > 3 ? s + " y " + (names.size() - 3) + " mas" : s;
    }

    private static boolean isBlocked(String text, List<? extends String> kws) {
        String t = text.toLowerCase(Locale.ROOT);
        for (String k : kws) {
            if (!k.isBlank() && t.contains(k.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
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

    private static void reply(MinecraftServer server, UUID to, Component c) {
        if (CONSOLE.equals(to)) {
            server.sendSystemMessage(c);
            return;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p != null) {
            p.sendSystemMessage(c);
        }
    }
}
