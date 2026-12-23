package com.meliutils;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.language.IModInfo;

public class ClientMods {
    private static final Set<String> SKIP = Set.of("minecraft", "forge");
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    /** Hashear decenas de jars tarda, asi que va en un hilo aparte para no congelar el juego. */
    public static void handle() {
        Thread t = new Thread(ClientMods::run, "MeliUtils-Mods");
        t.setDaemon(true);
        t.start();
    }

    private static void run() {
        TreeMap<String, List<String>> ids = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, Path> paths = new HashMap<>();
        try {
            for (IModInfo m : ModList.get().getMods()) {
                String jar = m.getOwningFile().getFile().getFileName();
                ids.computeIfAbsent(jar, k -> new ArrayList<>()).add(m.getModId());
                paths.putIfAbsent(jar, m.getOwningFile().getFile().getFilePath());
            }
        } catch (Throwable ignored) {
        }

        List<String> loaded = new ArrayList<>();
        for (Map.Entry<String, List<String>> en : ids.entrySet()) {
            if (SKIP.containsAll(en.getValue())) {
                continue;
            }
            loaded.add(en.getKey() + "|" + String.join(",", en.getValue()) + "|" + sha(paths.get(en.getKey())));
        }

        List<String> extra = new ArrayList<>();
        try (Stream<Path> stream = Files.list(FMLPaths.MODSDIR.get())) {
            List<Path> files = new ArrayList<>(stream
                    .filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .filter(f -> !ids.containsKey(f.getFileName().toString()))
                    .toList());
            files.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getFileName().toString(), b.getFileName().toString()));
            for (Path f : files) {
                extra.add(f.getFileName() + "|" + sha(f));
            }
        } catch (Throwable ignored) {
        }

        Net.CH.sendToServer(new ModsReportPacket(loaded, extra));
    }

    private static String sha(Path p) {
        if (p == null) {
            return "?";
        }
        try {
            if (!Files.isRegularFile(p)) {
                return "dir";
            }
            String key = p.toAbsolutePath() + ":" + Files.size(p) + ":" + Files.getLastModifiedTime(p).toMillis();
            String cached = CACHE.get(key);
            if (cached != null) {
                return cached;
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(p)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            }
            String hex = HexFormat.of().formatHex(md.digest());
            CACHE.put(key, hex);
            return hex;
        } catch (Throwable t) {
            return "?";
        }
    }
}
