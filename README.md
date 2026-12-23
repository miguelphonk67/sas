# MeliUtils

Mod de utilidades para servidores **Forge 1.20.1**. Requiere el mod **MeliCore** en el servidor
(sin él, MeliUtils queda desactivado y lo avisa en el log).

## Funciones
| Función | Comando / config |
|---|---|
| **Anti-ragequit**: bloquea Escape, Alt+F4 y el cierre de ventana a jugadores concretos | `/ragelock on\|off <jugadores>`, `/ragelock list` |
| **Verificación al entrar**: busca palabras bloqueadas (p. ej. `doomsday`) en mods, archivos, argumentos de Java e hilos del cliente | `/meliutils scan <jugadores>` |
| **Guard anti-inyección**: revisa agentes Java, `Attach Listener` y cambios en `mods/`; el servidor exige un latido periódico | `[guard]` en la config |
| **Whitelist de mods** por hash SHA-256: ni un mod más, ni uno menos | `/meliutils whitelist capture\|on\|off\|list` |
| Ver los mods de un jugador | `/meliutils mods <jugador>` |

Los jugadores deben saber que el mod hace estas comprobaciones y el bloqueo de `/ragelock`.

## Configuración (`config/meliutils-common.toml`)
- `[anticheat]` `enabled`, `timeoutSeconds`, `blockedKeywords`
- `[guard]` `enabled`, `action` (`KICK` / `BLOCK` / `CRASH`), `intervalSeconds`, `allowedAgents`
- `[modlist]` `enabled`, `exemptOps`, `admins`, `allowed` (la rellena `/meliutils whitelist capture`)

### Actualizar los mods del pack
1. `/meliutils whitelist off` y avisar a los jugadores.
2. Actualizar tu carpeta `mods` y repartir el pack nuevo.
3. Entrar con tu cliente actualizado y ejecutar `/meliutils whitelist capture <tu_nick>`.
4. `/meliutils whitelist list` para revisar y `/meliutils whitelist on`.

### Que solo tú puedas cambiar la lista
- `admins = ["TuNick"]` en `[modlist]`.
- `op-permission-level=2` en `server.properties` y tu cuenta con `"level": 4` en `ops.json`.
- Solo protege de verdad en servidores **online-mode**.

## Límites de la detección
El guard corre dentro del mismo proceso que el cheat: sube la barrera contra injectables `.jar`, pero no
detecta los que entran por una DLL nativa ni los que parchean este mod. Úsalo junto a un anticheat de
servidor y revisiones manuales.

## Compilar
**En GitHub (sin instalar nada):** al subir el código, la pestaña *Actions* compila solo. Descarga el JAR
en *Artifacts* del run. Si creas un tag `v1.1.0`, el JAR se publica además en *Releases*.

**En tu PC** (JDK 17): `./gradlew build` → `build/libs/meliutils-<versión>.jar`

## Notas
- Licencia: *All Rights Reserved* (ver `mods.toml`). Si el repo es público, cambia la licencia o ponlo privado.
- El código se reconstruyó a partir del JAR 1.0.1 (no había fuentes) y se amplió con las funciones nuevas.
  Prueba cliente y servidor antes de subirlo a producción.
- Cliente y servidor deben usar la **misma versión**: el canal de red es `"2"` y `mods.toml` usa `MATCH_VERSION`.
