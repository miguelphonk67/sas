package com.meliutils;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Vigilante del cliente. Corre mientras el jugador esta conectado y cada ~intervalSeconds
 * revisa señales tipicas de inyeccion de jars/agentes Java y avisa al servidor (latido).
 *
 * LIMITE IMPORTANTE: esto corre dentro del mismo proceso que el cheat. Sube la barrera
 * contra injectables Java basicos, pero un cheat que parchee este mod, o que se inyecte
 * por una DLL nativa, no deja estas señales. Por eso el servidor tambien exige el latido.
 */
@Mod.EventBusSubscriber(modid = MeliUtils.MODID, value = Dist.CLIENT)
public class ClientGuard {
    private static final Random RNG = new Random();
    private static final Set<String> MODS_BASELINE = snapshotMods(); // se toma al cargar la clase (arranque)

    private static volatile boolean blocked = false;
    private static boolean running = false;
    private static String action = "BLOCK";
    private static int intervalTicks = 600;
    private static int countdown = 0;
    private static List<String> keywords = List.of();
    private static List<String> allowedAgents = List.of();

    public static void start(List<String> kws, String act, int seconds, List<String> agents) {
        keywords = kws.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        allowedAgents = agents.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        action = act;
        intervalTicks = Math.max(5, seconds) * 20;
        countdown = 40; // primera revision a los ~2 s de entrar
        running = true;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (blocked) { // BLOCK: no se puede jugar online hasta reiniciar el cliente
            disconnect(mc, "MeliUtils: cliente bloqueado hasta reiniciar el juego.");
            return;
        }
        if (!running || --countdown > 0) {
            return;
        }
        countdown = intervalTicks * (70 + RNG.nextInt(61)) / 100; // 70%-130% del intervalo

        List<String> findings = scan();
        Net.CH.sendToServer(new GuardReportPacket(findings)); // vacio = latido limpio
        if (findings.isEmpty()) {
            return;
        }
        switch (action) {
            case "CRASH" -> throw new ReportedException(CrashReport.forThrowable(
                    new IllegalStateException("MeliUtils: " + findings.get(0)), "MeliUtils anticheat"));
            case "BLOCK" -> {
                blocked = true;
                disconnect(mc, "MeliUtils: cliente no permitido (" + findings.get(0) + ")");
            }
            default -> { /* KICK: lo expulsa el servidor al recibir el reporte */ }
        }
    }

    private static void disconnect(Minecraft mc, String msg) {
        if (mc.getConnection() != null) {
            mc.getConnection().getConnection().disconnect(Component.literal(msg));
        }
    }

    static List<String> scan() {
        List<String> out = new ArrayList<>();

        // 1) Agentes / depuradores cargados por argumentos de la JVM
        try {
            for (String a : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                String l = a.toLowerCase(Locale.ROOT);
                boolean agentArg = l.startsWith("-javaagent") || l.startsWith("-agentlib")
                        || l.startsWith("-agentpath") || l.startsWith("-xrunjdwp")
                        || l.startsWith("-xbootclasspath/a");
                if (agentArg && allowedAgents.stream().noneMatch(l::contains)) {
                    out.add("jvm-arg:" + cut(a));
                }
            }
        } catch (Throwable ignored) {
        }

        // 2) Hilos: "Attach Listener" aparece cuando alguien se engancha a la JVM en caliente
        //    (tecnica comun de los injectables .jar). Tambien jcmd/VisualVM lo provocan.
        try {
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                String n = t.getName();
                if (n.equals("Attach Listener")) {
                    out.add("attach:Attach Listener");
                    continue;
                }
                String l = n.toLowerCase(Locale.ROOT);
                for (String k : keywords) {
                    if (!k.isBlank() && l.contains(k)) {
                        out.add("hilo:" + cut(n) + " [" + k + "]");
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 3) La carpeta mods cambio despues de arrancar el juego
        try {
            if (!snapshotMods().equals(MODS_BASELINE)) {
                out.add("mods:carpeta modificada tras el arranque");
            }
        } catch (Throwable ignored) {
        }

        return out.stream().distinct().limit(10).toList();
    }

    private static Set<String> snapshotMods() {
        Set<String> s = new TreeSet<>();
        try (Stream<Path> st = Files.list(FMLPaths.MODSDIR.get())) {
            st.forEach(f -> {
                try {
                    s.add(f.getFileName() + ":" + Files.size(f) + ":" + Files.getLastModifiedTime(f).toMillis());
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
        return s;
    }

    private static String cut(String s) {
        return s.length() > 60 ? s.substring(0, 60) : s;
    }
}
