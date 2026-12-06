package me.Gabix.core;

import net.minecraft.client.MinecraftClient;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * English translation of the mod's on-screen text.
 *
 * <p>The mod was written with Hungarian labels baked into the code, and those
 * labels have to stay for Hungarian players. Instead of duplicating every
 * screen, the text is translated at draw time: if the game language is not
 * Hungarian, {@link #tr(String)} rewrites the string before it is rendered.
 * That covers the config screen, the HUD and chat messages in one place.</p>
 *
 * <p>Translation works on the finished string, so colour codes ({@code §x}) and
 * dynamic parts such as numbers survive untouched. Longest phrases win, which
 * is why the phrase table is applied in length order.</p>
 */
public final class Translation {

    /** Strings that are Hungarian but contain no accented letter. */
    private static final Map<String, String> EXACT = new HashMap<>();

    /** Hungarian phrases in replacement order: longest first. */
    private static final Map<String, String> PHRASES = new LinkedHashMap<>();
    private static final java.util.List<Map.Entry<String, String>> ORDERED = new java.util.ArrayList<>();

    /** Results are reused; the game re-renders the same labels every frame. */
    private static final Map<String, String> CACHE = new HashMap<>(256);

    private static Boolean english;

    /** Language code the cached value belongs to, so a language change is noticed. */
    private static String cachedLanguage;

    private Translation() {
    }

    /**
     * Current game language code, or null before the client has one.
     *
     * <p>Read on every {@link #tr(String)} call is fine: it is a field read and
     * a string identity check, and the result only changes when the player
     * picks another language in the options.</p>
     */
    private static String currentLanguage() {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getLanguageManager() != null) {
                return client.getLanguageManager().getLanguage();
            }
        } catch (Throwable ignored) {
            // Before the client exists there is no language yet.
        }
        return null;
    }

    /** True when the game is running in a language other than Hungarian. */
    public static boolean isEnglish() {
        String language = currentLanguage();

        // A language switch must not leave the old texts cached: the whole
        // screen would stay in the previous language until a restart.
        if (language != null && !language.equals(cachedLanguage)) {
            invalidate();
            cachedLanguage = language;
            english = !language.toLowerCase(java.util.Locale.ROOT).startsWith("hu");
            return english;
        }

        Boolean known = english;
        if (known != null) return known;

        boolean result = language == null
                || !language.toLowerCase(java.util.Locale.ROOT).startsWith("hu");
        cachedLanguage = language;
        english = result;
        return result;
    }

    /** Called when the language setting changes so the cache is not stale. */
    public static void invalidate() {
        english = null;
        CACHE.clear();
    }

    /** Returns the English form of {@code text}, or the text itself. */
    public static String tr(String text) {
        if (text == null || text.isEmpty()) return text;
        if (!isEnglish()) return text;

        String cached = CACHE.get(text);
        if (cached != null) return cached;

        String result = translate(text);
        if (CACHE.size() > 2048) CACHE.clear();
        CACHE.put(text, result);
        return result;
    }

    private static String translate(String text) {
        String exactMatch = EXACT.get(text);
        if (exactMatch != null) return exactMatch;

        // "§cMappa" is the same word as "Mappa" with a colour in front. Without
        // this, the exact table would miss it and the phrase table would chew
        // the word apart ("Felvételek" turning into "Recordingek").
        int prefixEnd = colourPrefixEnd(text);
        if (prefixEnd > 0) {
            String body = text.substring(prefixEnd);
            String bodyMatch = EXACT.get(body);
            if (bodyMatch != null) return text.substring(0, prefixEnd) + bodyMatch;
        }

        // Fast path: a string with neither an accented letter nor a colour code
        // cannot be one of ours. The colour code alone matters because chat
        // messages are written in plain ASCII words ("Elmentve") behind one.
        if (!hasHungarian(text) && prefixEnd == 0) return text;

        String out = text;
        for (Map.Entry<String, String> entry : ORDERED) {
            if (out.contains(entry.getKey())) {
                out = out.replace(entry.getKey(), entry.getValue());
            }
        }
        return out;
    }

    /** Index just past the leading {@code §x} codes, or 0 when there are none. */
    private static int colourPrefixEnd(String text) {
        int i = 0;
        while (i + 1 < text.length() && text.charAt(i) == '\u00a7') {
            i += 2;
        }
        return i > 0 && i < text.length() ? i : 0;
    }

    private static boolean hasHungarian(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x80 && c != '\u00a7') return true;
        }
        return false;
    }

    private static void phrase(String hu, String en) {
        PHRASES.put(hu, en);
    }

    private static void exact(String hu, String en) {
        EXACT.put(hu, en);
    }

    private static void buildOrdered() {
        ORDERED.addAll(PHRASES.entrySet());
        ORDERED.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
    }

    static {
        // Strings that have no accented letter at all, so the accented-text
        // fast path would never reach them. They either carry a colour code or
        // are short plain words.
        exact("sima", "smooth");
        exact("erős", "strong");
        exact("gyenge", "weak");
        exact("Ki", "Off");
        exact("Mentés", "Saving");
        exact("Be", "On");

        // Recording tab. The tab itself is a phrase entry; these are the
        // labels and buttons whose whole text is a single word or contains a
        // colour code, so the accent-only fast path would miss them.
        exact("Mappa", "Folder");
        exact("Felvételek", "Recordings");

        // Toggle and slider labels: the colour code is part of the string.
        exact("§aBE", "§aON");
        exact("§cKI", "§cOFF");
        exact("§a(BE)", "§a(ON)");
        exact("§c(KI)", "§c(OFF)");
        exact("§aBEKAPCSOLVA", "§aENABLED");
        exact("§cKIKAPCSOLVA", "§cDISABLED");
        exact("§aFPS BE", "§aFPS ON");
        exact("§cFPS KI", "§cFPS OFF");
        exact("§aCPS BE", "§aCPS ON");
        exact("§cCPS KI", "§cCPS OFF");
        exact("§aTOTEM BE", "§aTOTEM ON");
        exact("§cTOTEM KI", "§cTOTEM OFF");
        exact("§aNYÍL BE", "§aARROWS ON");
        exact("§cNYÍL KI", "§cARROWS OFF");
        exact("§eKész felirat", "§eReady title");
        exact("§a✔ Pipa", "§a✔ Checkmark");
        exact("§aNYÍL BE §7/ §cNYÍL KI", "§aARROWS ON §7/ §cARROWS OFF");
        exact("§eNyíl/mp / Totem", "§eArrows/s / Totem");

        // --- Window and tab titles ---
        phrase("Actionbar Storage Beállítások", "Actionbar Storage Settings");
        phrase("HUD Szerkesztő", "HUD Editor");
        phrase("Tűz Overlay Magasság", "Fire Overlay Height");
        phrase("Felvétel", "Recording");
        phrase("Minőség", "Quality");
        phrase("Kocka / másodperc", "Frames per second");
        phrase("Képminőség", "Image quality");
        phrase("REC jelzés mutatása", "Show REC indicator");
        phrase("Mappa megnyitása", "Open folder");
        phrase("Indítás / leállítás", "Start / stop");
        phrase("A felvétel leállt.", "Recording stopped.");
        phrase("A felvétel nem indult el.", "The recording could not start.");
        phrase("Ellenőrizd a mappát a beállításokban.", "Check the folder in the config.");
        phrase("Elmentve:", "Saved:");
        phrase(" kocka)", " frames)");
        phrase("Felvétel →", "Recording →");
        phrase("Általános", "General");
        phrase("Teljesítmény", "Performance");
        phrase("Vizuális", "Visual");

        // --- Buttons ---
        phrase("HUD Elemek Áthelyezése", "Move HUD Elements");
        phrase("Kész & Mentés", "Done & Save");
        phrase("Bezárás", "Close");
        phrase("Alkalmazás", "Apply");
        phrase("Beállítások Alkalmazása", "Apply settings");
        phrase("Beállítás", "Settings");
        phrase("Kész", "Done");

        // --- Config sections ---
        phrase("Kijelzés", "Display");
        phrase("HUD Slotok", "HUD slots");
        phrase("Mentés", "Saving");
        phrase("Title / HUD effektek", "Title / HUD effects");
        phrase("HUD effektek", "HUD effects");
        phrase("Inaktív ablak", "Inactive window");
        phrase("Chunk optimalizálás", "Chunk optimization");
        phrase("Részecskék", "Particles");
        phrase("Egyéb", "Other");
        phrase("Fejlesztői eszközök", "Developer tools");
        phrase("Dev Eszközök használata", "Use dev tools");
        phrase("Normál Itemek", "Normal items");
        phrase("Fejleszthető Itemek", "Leveled items");

        // --- Toggles and labels ---
        phrase("Auto Boss Felismerés", "Auto boss detection");
        phrase("Boss Értesítő", "Boss notification");
        phrase("Cooldown kész jelzés", "Cooldown ready marker");
        phrase("Kész felirat", "Ready title");
        phrase("Sebzés", "Damage");
        phrase("Nyíl/mp", "Arrows/s");
        phrase("Lidérc cooldown láthatóság", "Liderc cooldown visibility");
        phrase("Lidérc", "Liderc");
        phrase("NoRender inaktív ablaknál", "NoRender when inactive");
        phrase("Némítás inaktív ablaknál", "Mute when inactive");
        phrase("HUD renderelés szüneteltetése inaktívkor", "Pause HUD rendering when inactive");
        phrase("BossMonitor tick szüneteltetése inaktívkor", "Pause boss monitor ticks when inactive");
        phrase("Chunk mesh építés szüneteltetése inaktívkor", "Pause chunk mesh building when inactive");
        phrase("Render felbontás csökkentés inaktívkor", "Reduce render resolution when inactive");
        phrase("Auto FPS Limit idle", "Auto FPS limit when idle");
        phrase("FPS Limit azonnal inaktívkor", "FPS limit immediately when inactive");
        phrase("Chunk betöltés optimalizálás", "Chunk load optimization");
        phrase("Chunk build budget", "Chunk build budget");
        phrase("Távolság prioritás (közeli chunk előbb)", "Distance priority (near chunks first)");
        phrase("Occlusion culling (teljesen takart chunkok)", "Occlusion culling (fully hidden chunks)");
        phrase("LOD: távoli chunk rebuild ritkítás", "LOD: rebuild far chunks less often");
        phrase("Chunk fade-in", "Chunk fade-in");
        phrase("Fade időtartam", "Fade duration");
        phrase("Kezdeti fade kihagyása", "Skip initial fade");
        phrase("Kihagyás hossza", "Skip length");
        phrase("Block Break részecskék", "Block break particles");
        phrase("MINDEN PARTICLE KIKAPCSOLÁSA", "DISABLE ALL PARTICLES");
        phrase("Tűz Overlay", "Fire overlay");
        phrase("Motion Blur", "Motion Blur");
        phrase("Erősség", "Strength");
        phrase("Minták száma", "Sample count");
        phrase("Szerver HUD effektek (PUA) elrejtése a title-ből és subtitle-ből",
                "Hide server HUD effects (PUA) in title and subtitle");
        phrase("BLOKK TEXTÚRÁK ELREJTÉSE", "HIDE BLOCK TEXTURES");
        phrase("Fejleszthető", "Leveled");
        phrase("Blokk textúrák", "Block textures");
        phrase("Block Textúrák", "Block textures");
        phrase("Developer mód", "Developer mode");
        phrase("MC Beállítások", "MC settings");

        // --- Toggle values ---
        phrase("NYÍL BE", "ARROWS ON");
        phrase("NYÍL KI", "ARROWS OFF");
        phrase("BEKAPCSOLVA", "ENABLED");
        phrase("KIKAPCSOLVA", "DISABLED");
        phrase("BE", "ON");
        phrase("KI", "OFF");

        // --- Slider descriptions ---
        phrase("alig látszik", "barely visible");
        phrase("nagyon erős", "very strong");
        phrase("közepes", "medium");
        phrase("nagyon sima, lassabb", "very smooth, slower");
        phrase("gyors, szaggatott", "fast, choppy");
        phrase("sima, kiegyensúlyozott", "smooth, balanced");
        phrase("kiegyensúlyozott", "balanced");

        // --- Hints ---
        phrase("Erősség: kisebb = alig látszik, nagyobb = erősebben elkenődik. Alap: 0.70 (közepes).",
                "Strength: lower = barely visible, higher = stronger smear. Default: 0.70 (medium).");
        phrase("Minták: több = simább, de lassabb. kevesebb = gyorsabb, szaggatottabb. Alap: 7.",
                "Samples: more = smoother but slower, fewer = faster but choppier. Default: 7.");
        phrase("Gépeld be: marcsi / seged a funkciókéhoz", "Type: marcsi / seged for the features");
        phrase("Gépeld be: §emarcsi §7/ §eseged §7a funkciókéhoz", "Type: §emarcsi §7/ §eseged §7for the features");
        phrase("Dev eszközök kikapcsolva. A H/J/I/O/U billentyűk inaktívak.",
                "Dev tools disabled. The H/J/I/O/U keys are inactive.");
        phrase("§cDev eszközök kikapcsolva. §7A H/J/I/O/U billentyűk inaktívak.",
                "§cDev tools disabled. §7The H/J/I/O/U keys are inactive.");
        phrase("Dev eszközök kikapcsolva. A H/J/I/O/U billentyűk inaktívak.",
                "Dev tools disabled. The H/J/I/O/U keys are inactive.");
        phrase("Húzás = Mozgatás | Görgő = Méretezés | Mágneses igazítás bekapcsolva",
                "Drag = Move | Wheel = Scale | Snapping on");
        phrase("Nincsenek item presetek", "No item presets");
        phrase("Alap", "Default");
        phrase("Visszaállítás alapértékre", "Restore the default value");

        // --- Chat and status messages ---
        phrase("Actionbar Config Megnyitása", "Open Actionbar Config");
        phrase("Cooldown Nullázása", "Reset cooldown");
        phrase("Actionbar Nyers Beolvasása", "Dump raw actionbar");
        phrase("BossBar Név Beolvasása", "Dump boss bar name");
        phrase("Item Info Megjelenítése", "Show item info");
        phrase("Leaderboard Beolvasása", "Dump leaderboard");
        phrase("Tab Lista Körítés Beolvasása", "Dump tab list header");
        phrase(" feloldva!", " unlocked!");
        phrase(" inicializálásakor:", " during init:");
        phrase("Mod inicializálva.", "mod initialized.");
        phrase("Ablak aktív - 3D Renderelés", "Window active - 3D rendering");
        phrase("Ablak inaktív - 3D Renderelés", "Window inactive - 3D rendering");
        phrase("3D Renderelés:", "3D rendering:");
        phrase("NoRender Ablak Inaktívnál:", "NoRender when window inactive:");
        phrase("Kész felirat:", "Ready title:");
        phrase("Folyamatosan a képernyőn marad", "stays on screen");
        phrase("Csak egyszer villan fel", "flashes once");
        phrase("MÓD VÁLTVA", "MODE CHANGED");
        phrase("Profil automatikusan átállítva:", "Profile switched automatically:");
        phrase("KÉSZ", "READY");

        // --- Developer diagnostics (dumped to chat and clipboard) ---
        phrase("[Actionbar] Jelenleg nincs aktív Actionbar a képernyőn!", "[Actionbar] No active actionbar on screen!");
        phrase("[Actionbar] Aktív Actionbar adatok:", "[Actionbar] Active actionbar data:");
        phrase(" - Tiszta név: ", " - Clean name: ");
        phrase("   Színezett/Kódolt (&): ", "   Colored/encoded (&): ");
        phrase("[Item Info] Nincs tárgy a kezedben!", "[Item Info] No item in your hand!");
        phrase("[Item Info] Az adatok a vágólapra másolva!", "[Item Info] Data copied to the clipboard!");
        phrase("Név: ", "Name: ");
        phrase("Szín (festés): alapértelmezett (nincs festve)", "Color (dye): default (not dyed)");
        phrase("Szín (festés): ", "Color (dye): ");
        phrase("[hibás JSON]", "[invalid JSON]");
        phrase("[hibás formátum]", "[invalid format]");
        phrase("(üres)", "(empty)");
        phrase("nincs", "none");
        phrase("[Leaderboard] Jelenleg nincs aktív leaderboard a képernyőn!", "[Leaderboard] No active leaderboard on screen!");
        phrase("[Leaderboard] A leaderboard üres!", "[Leaderboard] The leaderboard is empty!");
        phrase("Cím (tiszta): ", "Title (clean): ");
        phrase("Cím (színezett): ", "Title (colored): ");
        phrase("--- Színezett lista ---", "--- Colored list ---");
        phrase(" bejegyzés a vágólapra másolva!", " entries copied to the clipboard!");
        phrase("[Tablist] Nem vagy játékban!", "[Tablist] You are not in a game!");
        phrase("[Tablist] Nincs header/footer a tab listán!", "[Tablist] No header/footer on the tab list!");
        phrase("===== TABLIST KÖRÍTÉS =====", "===== TABLIST FRAME =====");
        phrase("Tiszta (olvasható):", "Clean (readable):");
        phrase("Színezett (&):", "Colored (&):");
        phrase("Nyers (& + escape-elt custom chars):", "Raw (& + escaped custom chars):");
        phrase("[Tablist] A körítés (header/footer) a vágólapra másolva!", "[Tablist] The header/footer has been copied to the clipboard!");
        phrase("[Tablist] Hiba: ", "[Tablist] Error: ");
        phrase("[BossBar] Jelenleg nincs aktív BossBar a képernyőn!", "[BossBar] No active BossBar on screen!");
        phrase("BossBar adatok:", "BossBar data:");
        phrase("Tiszta név: ", "Clean name: ");
        phrase("[BossBar] Az adatok a vágólapra másolva!", "[BossBar] Data copied to the clipboard!");
        phrase("[BossBar] Hiba történt a BossBar-ok kiolvasása közben!", "[BossBar] Error while reading the BossBars!");
        phrase("[Leaderboard] Hiba: ", "[Leaderboard] Error: ");

        // --- Boss names used inside the mod ---
        phrase("Jégsárkány", "Ice Dragon");
        phrase("Endermágus", "Endermage");
        phrase("RadioPók", "Radio Spider");
        phrase("Nyálkakirály", "Slime King");
        phrase("Lidércvadász", "Liderc Hunter");

        // --- HUD fragments ---
        phrase("kész", "ready");
        phrase("Sebzés:", "Damage:");

        buildOrdered();
    }
}
