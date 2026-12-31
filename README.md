# MVP Mod

Kliensoldali Fabric mod Minecraft **1.19.4**, **1.20** és **1.20.1** verziókra. A HUD és az FPS-optimalizáló egyetlen modba van beépítve (mod id: `mvp`): a csomagok ugyanabban a JAR-ban élnek, közös configgal (`config/ab-config.json`) és közös UI-val.

A JAR univerzális: egyetlen fájlban ott van mindhárom Minecraft-változat, a Stonecutter relokálja és fűzi össze őket.

## Telepítés

1. Fabric Loader **0.14+**, **Fabric API** és a megfelelő Minecraft-verzió kell hozzá. Más futásidejű függőség (owo-lib, Satin) nem szükséges: a menüket saját rajzoló kód adja, a motion blur saját shadert használ.
2. Minecraft **1.19.4 / 1.20 / 1.20.1**, a **mods** mappába dobd be a JAR-t: `MVP-<verzió>-universal.jar`.
3. A legfrissebb JAR a [Releases](https://github.com/Gabix-lab/Actionbar-Snapshot/releases/latest) oldalon van.

## Használat

- **Jobb Shift** – a HUD beállítóképernyő megnyitása (Általános / Teljesítmény / Vizuális / Felvétel / Megjelenés fülek).
- **Jobb Ctrl** – az optimalizáló menüje (Teljesítmény / Vizuális / Felvétel), ide visznek a HUD menü Teljesítmény / Vizuális / Felvétel fülei is.
- **F9** – képernyőfelvétel indítása / leállítása.
- **F8** – diagnosztika mentése a `logs/mvp-diag.txt` fájlba.
- **K** – motion blur ki/be.
- **G** – fullbright ki/be.
- A billentyűk a Controls menüben átállíthatók; a config a `config/ab-config.json` fájlba mentődik.

Főbb funkciók a beállítóképernyőn:

| Csoport | Mit állít |
| --- | --- |
| HUD | cooldown kijelzés, 9 HUD slot (0 = offhand), pozíció/scale, FPS/CPS, nyíl/totem számláló, Liderc cooldown |
| Világítás | fullbright (gamma felülírás), **G** billentyűvel is |
| Mana és sebzés | a két box be/ki, X, Y és méret csúszkája; az értékeket a HUD olvassa az actionbarról |
| Boss | auto boss felismerés, értesítés, bossbar monitor |
| Inaktív ablak | némítás, auto FPS limit, chunk mesh szüneteltetése |
| Kijelzés | HUD text shadow, PUA title/subtitle elrejtése, info ikonok, „i” leírások |
| Optimalizálás | FPS limit, chunk build budget, occlusion culling, chunk LOD, chunk fade-in, culling, ég-szél elrejtése, diagnosztika |
| Vizuális | block breaking részecskék, összes részecske, water fog, fire overlay elrejtése, motion blur (erősség, mintaszám) |
| Felvétel | felbontás (480p / 720p / 1080p / natív), FPS, képminőség, REC jelzés, mentési mappa |

A menü tetején **keresőmező** szűri a sorokat (több szó is megadható, mindegyiknek szerepelnie kell); találat hiányában „Nincs találat” jelenik meg. Minden opciós sorban van **info ikon** („i”) és **reset ikon**: a reset csak **Shift lenyomva** kattintva állít vissza, Shift nélkül a kattintás nem csinál semmit; a leírás a Shift állapotát is mutatja. A szekciócímeknél lévő reset a teljes szekciót állítja vissza.

### Megjelenés és kezelés

Mindkét menü (a Jobb Shiftes HUD menü és az optimalizáló menüje) ugyanazt a felületet használja, mert a kinézet és a viselkedés közös csomagban (`me.Gabix.ui`) van:

- **Egyetlen lekerekített ablak** fogja közre a menüt, lágy árnyékkal és vékony világos szegéllyel. A háttér sötétített, 1.20+ alatt elmosott, 1.19.4-en átmenetes.
- **Kategória-fülek** a fejléc alatt, a keresőmező a jobb szélükön; a kereső tartalma kategóriaváltás után is megmarad.
- A **Megjelenés** képernyő: előnézet, 8 kész akcentszín, panelátlátszóság, sorszűrűség (Tömör / Normál / Kényelmes) és animációk ki/be. A kiválasztott szín azonnal átfest minden kapcsolót, csúszkát és kiemelést; az értékek a közös configba mentődnek (`uiAccent`, `uiPanelOpacity`, `uiDensity`, `uiAnimations`).
- A **HUD elemek áthelyezése** képernyő ugyanezt a kinézetet használja: húzással mozgatás, görgővel méretezés, mágneses illesztés; alul Alaphelyzet / Megjelenés / Kész & Mentés gombok.

### Felvétel

A felvétel (H.264 MP4) beállításai a menü **Felvétel** fülén vannak, az **F9** indítja és állítja le. A REC jelzést a HUD rajzolja, amíg a felvétel fut.

## Build

JDK **17** kell hozzá. Windowson:

```powershell
.\gradlew.bat build
```

A kész JAR: `build/libs/MVP-<verzió>-universal.jar`.

A build a Stonecutterrel először legenerálja az 1.19.4, 1.20 és 1.20.1 forrásváltozatokat, lefordítja és remapeli mindhármat, majd a `universal` projekt minden változatból egy rész-JAR-t készít, és ezeket fűzi össze egyetlen JAR-ba. Emiatt **ne** a `:1.19.4:build` vagy `:universal:build` taskot futtasd külön – azok szándékosan le vannak tiltva.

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

A `release.ps1` egy lépésben verziót emel, buildel, commitol, tagel, pushol és GitHub release-t készít. A futtatás előtt commitolatlan változásaid is bekerülnek a kiadásba, a verziót pedig magától emeli:

```powershell
.\release.ps1
```

Ez a legegyszerűbb eset: a patch szám eggyel nő (pl. 1.0.52 → 1.0.53), a commit üzenete a változott fájlokból generálódik, a release jegyzet pedig az utolsó tag óta történt commitokból.

Ha kézzel akarsz irányítani:

```powershell
.\release.ps1 -Version 1.1.0 -Message "feat: uj funkcio"
```

| Kapcsoló | Mit tesz |
| --- | --- |
| `-Version 1.1.0` | Kézi verzió (előre kiadás: `1.1.0-beta.1`). Kihagyva a patch számot emeli. |
| `-Message "..."` | A commit üzenete. Kihagyva a szkript generálja. |
| `-Notes "..."` / `-NotesFile fajl.md` | Kézi release jegyzet. Kihagyva az utolsó tag óta történt commitokból áll össze. |
| `-Prerelease` | Előre kiadásként publikál (nem lesz Latest). |
| `-DryRun` | Csak kiírja a tervet, semmit nem módosít. |
| `-Ask` | Megerősítést kér a kiadás előtt. |
| `-Force` | Nem kérdez rá a main branchre és a verzió nagyságára. |

Hiba esetén a szkript visszaállítható állapotot hagy maga után: buildhibánál visszaírja a korábbi verziót, elutasított pushnál visszabontja a commitot és törli a taget, így ugyanaz a parancs újra futtatható. A build naplója `%TEMP%\mvp-release-build.log`.

Ehhez `gh` CLI bejelentkezés és egy JDK 17 kell. A `JAVA_HOME`-ot használja, ha az érvényes; különben magától megkeresi a telepített JDK 17-et.

## Licenc

All rights reserved. A részleteket lásd a [LICENSE.txt](LICENSE.txt)-ben.
