package com.meliutils;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public class MeliConfig {
    public static final ForgeConfigSpec SPEC;

    // --- ya existian ---
    public static final ForgeConfigSpec.BooleanValue ANTICHEAT_ENABLED;
    public static final ForgeConfigSpec.IntValue TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> KEYWORDS;

    // --- guard anti-inyeccion (nuevo) ---
    public static final ForgeConfigSpec.BooleanValue GUARD_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> GUARD_ACTION;
    public static final ForgeConfigSpec.IntValue GUARD_INTERVAL_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ALLOWED_AGENTS;

    // --- whitelist de mods (nuevo) ---
    public static final ForgeConfigSpec.BooleanValue MODLIST_ENABLED;
    public static final ForgeConfigSpec.BooleanValue MODLIST_EXEMPT_OPS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODLIST_ADMINS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODLIST;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("anticheat");
        ANTICHEAT_ENABLED = b.comment("Activa la verificacion de clientes no permitidos al entrar al server")
                .define("enabled", true);
        TIMEOUT_SECONDS = b.comment("Segundos que tiene el cliente para responder a la verificacion antes de ser expulsado")
                .defineInRange("timeoutSeconds", 15, 5, 120);
        KEYWORDS = b.comment("Palabras (en minusculas) que, si aparecen en mods, archivos, argumentos de Java o hilos del cliente, causan expulsion")
                .defineList("blockedKeywords", List.of("doomsday"), o -> o instanceof String);
        b.pop();

        b.push("guard");
        GUARD_ENABLED = b.comment("Vigila el cliente mientras juega (agentes Java, attach en caliente, cambios en la carpeta mods)")
                .define("enabled", true);
        GUARD_ACTION = b.comment("Que hace el cliente al detectar algo: KICK = solo expulsa el server, BLOCK = expulsa y no deja volver a entrar hasta reiniciar el juego, CRASH = cierra el juego con un crash")
                .defineInList("action", "BLOCK", List.of("KICK", "BLOCK", "CRASH"));
        GUARD_INTERVAL_SECONDS = b.comment("Cada cuantos segundos (aprox., con variacion aleatoria) revisa el cliente y avisa al server")
                .defineInRange("intervalSeconds", 30, 5, 300);
        ALLOWED_AGENTS = b.comment("Fragmentos de argumentos JVM de agentes permitidos (en minusculas), por ejemplo el nombre de un launcher legitimo")
                .defineList("allowedAgents", List.of(), o -> o instanceof String);
        b.pop();

        b.push("modlist");
        MODLIST_ENABLED = b.comment("Solo entran jugadores cuyos mods coincidan EXACTAMENTE con la lista (ni uno mas, ni uno menos)")
                .define("enabled", false);
        MODLIST_EXEMPT_OPS = b.comment("Los operadores (nivel 2+) no pasan por la comprobacion. Si 'admins' tiene nombres, solo esos admins se la saltan")
                .define("exemptOps", true);
        MODLIST_ADMINS = b.comment("Quienes pueden cambiar la lista de mods (nick o UUID). Vacia = cualquier OP nivel 4. Con nombres = solo ellos (ademas de nivel 4)")
                .defineList("admins", List.of(), o -> o instanceof String);
        MODLIST = b.comment("Lista permitida, formato nombre.jar|sha256. Se genera con /meliutils whitelist capture <jugador>")
                .defineList("allowed", List.of(), o -> o instanceof String);
        b.pop();

        SPEC = b.build();
    }
}
