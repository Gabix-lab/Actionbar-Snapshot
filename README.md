# MVP Mod

Kliensoldali Fabric mod Minecraft **1.19.4**, **1.20** és **1.20.1** verziókra. Egyetlen univerzális JAR-ban tartalmazza mindhárom változatot, a Stonecutter relokálja és fűzi össze őket.

A mod az actionbar szövegéből, a HUD-ból és a bossbar-okból dolgozik: saját HUD-ot rajzol (mana, sebzés, cooldownok, nyíl/totem számláló, FPS/CPS), és a játék beállításait hangolja, amikor az ablak inaktív.

## Telepítés

1. Fabric Loader **0.14+** és **Fabric API** kell hozzá, plusz a **Satin** shader könyvtár (a univerzális JAR saját példányt tartalmaz, külön telepítés nem kötelező).
2. Minecraft **1.19.4 / 1.20 / 1.20.1**, a **Mods** mappába be kell dobni a `MVP-<verzió>-universal.jar`-t.
3. A legfrissebb JAR a [Releases](https://github.com/Gabix-lab/Actionbar-Snapshot/releases/latest) oldalon van.

## Használat

- **Jobb Shift** – a beállítóképernyő megnyitása játék közben.
- **K** – motion blur ki/be (a kapcsoló a config képernyőn is megvan, és mentődik). Az erősség és a mintaszám is állítható a config képernyőn.
- A config a `config/ab-config.json` fájlba mentődik (a render scale beállítások a `config/renderscale.json`-ba).

Főbb funkciók a beállítóképernyőn:

| Csoport | Mit állít |
| --- | --- |
| HUD | mana, sebzés, cooldown kijelzés, 9 HUD slot (0 = offhand), pozíció/scale, FPS/CPS, nyíl/totem számláló, Lidérc cooldown |
| Boss | auto boss felismerés, értesítés, bossbar monitor |
| Inaktív ablak | HUD/BossMonitor/chunk mesh szüneteltetése, némítás, render felbontás csökkentése, auto FPS limit |
| Optimalizálás | FPS limit, chunk build budget (betöltéskor automatikusan emelkedik, ha van FPS tartalék), occlusion culling, chunk LOD, chunk fade-in |
| Vizuális | block breaking részecskék, összes részecske, block textúrák, fire overlay elrejtése, motion blur |

## Build

JDK **17** kell hozzá. Windowson:

```powershell
.\gradlew.bat build
```

A kész JAR: `build/libs/MVP-<verzió>-universal.jar`.

A build a Stonecutterrel először legenerálja az 1.19.4, 1.20 és 1.20.1 forrásváltozatokat, lefordítja és remapeli mindhármat, majd a `universal` projekt relokálja és egy JAR-ba fűzi őket. Emiatt **ne** a `:1.19.4:build` vagy `:universal:build` taskot futtasd külön – azok szándékosan le vannak tiltva.

Fejlesztés közben a kliens indítása (a `1.19.4` helyére bármelyik verzió írható):

```powershell
.\gradlew.bat :1.19.4:runClient
```

Betöltési idő mérése (init szakaszok, belépéstől a játszható világig, chunk sor):

```powershell
$env:MVP_LOAD_PROFILE="1"
.\gradlew.bat :1.19.4:runClient
```

A `[MVP-PROFILE]` sorok a szokásos logba kerülnek. Kapcsoló nélkül a mérés egyetlen boolean-ellenőrzés, tehát a normál játékot nem lassítja.

## Release

A `release.ps1` egy lépésben verziót emel, buildel, commitol, tagel, pushol és GitHub release-t készít:

```powershell
.\release.ps1 -Version 1.0.49
```

Ehhez `gh` CLI bejelentkezés és beállított `JAVA_HOME` kell.

## Licenc

All rights reserved. A részleteket lásd a [LICENSE.txt](LICENSE.txt)-ben.
