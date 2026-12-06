# MVP Mod

Kliensoldali Fabric mod Minecraft **1.19.4**, **1.20** és **1.20.1** verziókra. Egyetlen univerzális JAR-ban tartalmazza mindhárom változatot, a Stonecutter relokálja és fűzi össze őket.

A mod az actionbar szövegéből, a HUD-ból és a bossbar-okból dolgozik: saját HUD-ot rajzol (mana, sebzés, cooldownok, nyíl/totem számláló, FPS/CPS), és a játék beállításait hangolja, amikor az ablak inaktív.

## Telepítés

1. Fabric Loader **0.14+** és **Fabric API** kell hozzá, plusz a **Satin** shader könyvtár (a univerzális JAR saját példányt tartalmaz, külön telepítés nem kötelező).
2. Minecraft **1.19.4 / 1.20 / 1.20.1**, a **Mods** mappába be kell dobni a `MVP-<verzió>-universal.jar`-t.
3. A legfrissebb JAR a [Releases](https://github.com/Gabix-lab/Actionbar-Snapshot/releases/latest) oldalon van.

## Használat

- **Jobb Shift** – a beállítóképernyő megnyitása játék közben.
- **F9** – képernyőfelvétel indítása / leállítása (a billentyű átállítható a Controls menüben).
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
| Felvétel | felbontás (480p / 720p / 1080p / natív), FPS, képminőség, REC jelzés, mentési mappa |

Minden állítható sor bal szélén van egy **↺** gomb: az adott sort állítja vissza az alapértékére (a többi sor érintetlen marad).

### Felvétel

A felvétel **H.264 MP4** fájl, ezért a szokásos lejátszókkal (VLC, Windows, böngésző) is nyílik nála. A kockák időbélyeggel kerülnek a fájlba: a lejátszott videó sebessége mindig a valós időt követi, akkor is, ha a játék közben kockákat dobott el.

A render szálon csak a kész framebuffer kiolvasása fut, méghozzá aszinkron: a kocka egy pixel-pack pufferbe másolódik, és a render szál két kockával később veszi át, amikor a GPU már rég végzett. A színkonverzió és a H.264 kódolás háttérszálakon, 10 kockás GOP-okban történik. Mérve 1080p-n a felvétel így kockánként ~0,5 ms-ba kerül a render szálon, és a játék frame-ideje felvétel közben gyakorlatilag nem változik. Ha a kódolás lassabb, mint a képkocka-érkezés, a mod kockákat dob el a játék megakasztása helyett — a felvétel sosem lassítja a játékot.

- Indítás/leállítás: **F9**, vagy a config **Felvétel** fülén a Start / stop gomb.
- A hangot nem rögzíti (csak videó).
- Ablak-átméretezéskor a felvétel leáll, mert a videó felbontása rögzítés közben fix.
- Alapértelmezett mappa: `recordings` (a configban átállítható, abszolút útvonal is lehet).
- A REC jelzés a jobb felső sarokban mutatja az eltelt időt; kikapcsolható.
- A felület szövege a játék nyelvét követi: magyar játéknál magyar, minden más nyelven angol.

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
