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

    /**
     * Direct-mapped identity cache in front of {@link #CACHE}.
     *
     * <p>The HUD and the config screen pass the same {@code String} instances
     * on every frame (they are fields or constants), so a reference compare is
     * enough to answer most calls. That skips the language lookup and the hash
     * map on the hot path entirely. A collision only costs the normal path, and
     * the cache is cleared whenever the language changes.</p>
     */
    private static final int MEMO_SIZE = 64;
    private static final String[] MEMO_KEY = new String[MEMO_SIZE];
    private static final String[] MEMO_VALUE = new String[MEMO_SIZE];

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
        java.util.Arrays.fill(MEMO_KEY, null);
    }

    /** Returns the English form of {@code text}, or the text itself. */
    public static String tr(String text) {
        if (text == null || text.isEmpty()) return text;

        int slot = System.identityHashCode(text) & (MEMO_SIZE - 1);
        if (MEMO_KEY[slot] == text) return MEMO_VALUE[slot];

        if (!isEnglish()) return text;

        String cached = CACHE.get(text);
        if (cached == null) {
            cached = translate(text);
            if (CACHE.size() > 2048) CACHE.clear();
            CACHE.put(text, cached);
        }
        MEMO_KEY[slot] = text;
        MEMO_VALUE[slot] = cached;
        return cached;
    }

    private static String translate(String text) {
        return translate(text, true);
    }

    /**
     * English form regardless of the current game language, for search
     * matching. Unlike {@link #tr(String)} this never stops at the ASCII fast
     * path, so Hungarian labels without accents ("HUD Slotok") are still
     * searchable by their English text.
     */
    public static String english(String text) {
        if (text == null || text.isEmpty()) return text;
        return translate(text, false);
    }

    private static String translate(String text, boolean allowFastPath) {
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
        if (allowFastPath && !hasHungarian(text) && prefixEnd == 0) return text;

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

        // No accented letter, so the phrase pass would never see it: the HUD
        // editor's reset button used to stay Hungarian in English mode.
        exact("Alaphelyzet", "Reset layout");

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

        // --- Appearance and the shared UI package ---
        // These strings are drawn by me.Gabix.ui, which both mods compile in,
        // so the entries have to exist in both copies of this file.
        phrase("Developer mód feloldva!", "Developer mode unlocked!");
        phrase("A Developer addon nincs betöltve.", "The Developer addon is not loaded.");
        phrase("Megjelenés", "Appearance");
        phrase("Mindkét menüre érvényes", "Applies to both menus");
        phrase("Akcentus", "Accent colour");
        phrase("Panel átlátszósága", "Panel opacity");
        phrase("Sűrűség", "Row density");
        phrase("Animációk", "Animations");
        phrase("Minta sor", "Sample row");
        phrase("Tömör", "Compact");
        phrase("Kényelmes", "Comfortable");
        phrase("Normál", "Normal");
        phrase("Alapértelmezett", "Defaults");
        phrase("Alaphelyzet", "Reset layout");
        phrase("Keresés", "Search");
        phrase("Keresés a szekciók között…", "Search sections…");
        phrase("Keresés a beállítások között…", "Search settings…");
        phrase("Nincs találat: ", "No matches: ");
        phrase("Ebben a kategóriában nincs beállítás.", "No settings in this category.");
        phrase("Ebben a szekcióban nincs beállítás.", "No settings in this section.");
        phrase("Húzás: mozgatás · Görgő: méret", "Drag to move · Scroll to resize");
        phrase("Nyilak: mozgatás · Görgő: méret · R: alaphelyzet",
                "Arrows: move · Scroll: resize · R: reset");
        phrase("Mágneses igazítás: 5 px", "Snapping: 5 px");
        phrase("Kattints egy elemre a kijelöléshez", "Click an element to select it");
        phrase("Kikapcsolva", "Disabled");
        phrase("Boss, kijelzés, HUD slotok, tárgyak", "Boss, display, HUD slots, items");
        phrase("Boss, kijelzés, HUD slotok", "Boss, display, HUD slots");
        phrase("Tárgy presetek", "Item presets");
        phrase("Normál és fejleszthető item presetek", "Normal and leveled item presets");
        phrase("Világítás", "Lighting");
        phrase("Kategóriák", "Categories");
        phrase("Billentyűk", "Keybinds");
        phrase("Menü", "Menu");
        phrase("Vissza", "Back");
        phrase("Visszaállítás", "Reset");
        phrase("Részecskék, világ, motion blur", "Particles, world, motion blur");
        phrase("Képernyőfelvétel", "Screen recording");
        // Footer legend of the settings window (longest phrase first).
        phrase("Jobb Shift + kattintás: give parancs", "Right Shift + click: give command");
        phrase("Jobb Shift: give", "Right Shift: give");
        // Full-string only: "sor" is too short to replace inside words.
        exact("sor", "rows");

        // --- Buttons ---
        phrase("HUD elemek áthelyezése", "Move HUD Elements");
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
        phrase("Ég", "Sky");
        exact("Culling", "Culling");
        phrase("Világ", "World");
        phrase("Mana és sebzés", "Mana and damage");
        phrase("Chunk optimalizálás", "Chunk optimization");
        phrase("Részecskék", "Particles");
        phrase("Egyéb", "Other");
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
        phrase("Chunk mesh építés szüneteltetése inaktívkor", "Pause chunk mesh building when inactive");
        phrase("Auto FPS Limit idle", "Auto FPS limit when idle");
        phrase("FPS Limit azonnal inaktívkor", "FPS limit immediately when inactive");
        phrase("Chunk buffer feltöltés / frame", "Chunk buffer uploads / frame");
        phrase("ki (vanilla)", "off (vanilla)");
        phrase("Távoli blokk entitások", "Distant block entities");
        phrase("Távoli entitások", "Distant entities");
        phrase("Távoli játékosok is", "Distant players too");
        phrase("Megnevezett entitások is", "Named entities too");
        phrase("HUD szöveg árnyék", "HUD text shadow");
        phrase("Távoli névtáblák", "Distant nametags");
        phrase("Víz alatti köd kikapcsolása", "Disable underwater fog");
        phrase("Max teljesítmény", "Max performance");
        phrase("Extrém", "Extreme");
        phrase("Előbeállítás: a legnagyobb FPS-hez", "Preset: for the highest FPS");
        phrase("Távoli részecskék", "Distant particles");
        phrase("§a§lMax teljesítmény", "§a§lMax performance");
        phrase("Előbeállítás: a legnagyobb FPS-hez", "Preset: for the highest FPS");
        phrase("Eső / hó kikapcsolása", "Disable rain / snow");
        phrase("Felhők kikapcsolása", "Disable clouds");
        phrase("Ég kikapcsolása (üres látkép)", "Disable sky (empty horizon)");
        phrase("blokk", "blocks");
        phrase("A távoli entitások kimaradnak a renderelésből.",
                "Distant entities are skipped.");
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
        phrase("Fejleszthető", "Leveled");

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
        phrase("Húzás = Mozgatás | Görgő = Méretezés | Mágneses igazítás bekapcsolva",
                "Drag = Move | Wheel = Scale | Snapping on");
        phrase("Nincsenek item presetek", "No item presets");
        phrase("Alap", "Default");
        exact("Alap", "Default");
        exact("Keskeny", "Narrow");
        phrase("Betűtípus", "Font");
        phrase("Gépi", "Monospace");
        phrase("Visszaállítás alapértékre", "Restore the default value");

        // --- Row explanations of the HUD settings window ---
        phrase("A boss sávból ismeri fel, nem kell kiválasztani.",
                "Detected from the boss bar, no need to pick one.");
        phrase("Kattintásra vált a figyelt boss.", "Click to cycle the watched boss.");
        phrase("Kész felirat vagy pipa a cooldown végén.",
                "Ready text or a check mark when the cooldown ends.");
        phrase("A két számláló külön kapcsolható.", "The two counters switch separately.");
        phrase("Nyíl- és totemszámláló kapcsolója.", "Switches the arrow and totem counters.");
        phrase("A cooldown idejének kijelzése.", "Shows the remaining cooldown time.");
        phrase("A gammát tolja fel; a G billentyű is váltja.",
                "Raises gamma; the G key toggles it too.");
        phrase("Kattints a slot számára; a 0 az offhand.",
                "Click a slot number; 0 is the offhand.");
        phrase("Az FPS limit, a felbontás, a culling, a chunk és a felvétel beállításai az MVP Optimizer menüjében vannak.",
                "FPS limit, resolution, culling, chunks and recording live in the MVP Optimizer menu.");
        phrase("FPS limit, felbontás, culling és chunk:", "FPS limit, resolution, culling and chunks:");
        phrase("az MVP Optimizer menüben, bal oldalt.", "are in the MVP Optimizer menu, on the left.");
        phrase("Lidérc cooldown", "Liderc cooldown");
        phrase("Nyíl/mp / Totem", "Arrows/s / Totem");

        // --- Chat and status messages ---
        phrase("Actionbar Config Megnyitása", "Open Actionbar Config");
        phrase("Cooldown Nullázása", "Reset cooldown");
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

        // --- Boss names used inside the mod ---
        phrase("Jégsárkány", "Ice Dragon");
        phrase("Endermágus", "Endermage");
        phrase("RadioPók", "Radio Spider");
        phrase("Nyálkakirály", "Slime King");
        phrase("Lidércvadász", "Liderc Hunter");

        // --- HUD fragments ---
        phrase("kész", "ready");
        phrase("Sebzés:", "Damage:");

        // --- Optimizer info-icon tooltips (titles and explanations) ---
        // Whole-string entries: these are long sentences, so the phrase pass
        // would mangle them instead of translating them.
        exact("Inaktív ablak", "Inactive window");
        exact("Akkor lép működésbe, amikor a Minecraft ablaka nincs elöl, például átváltasz a böngészőre. Ilyenkor a játék leállítja a képet, hogy ne vegye el a géperőt.", "Takes effect when the Minecraft window is not in front, for example when you switch to a browser. The game then stops drawing frames so it does not use up your computer's power.");
        exact("FPS Limit", "FPS Limit");
        exact("Ha az ablak háttérben marad, egy idő után visszafogja a képfrissítést. Visszaváltva a játék azonnal újra teljes sebességgel fut.", "When the window stays in the background, the frame rate is reduced after a while. Switching back makes the game run at full speed again immediately.");
        exact("Culling", "Culling");
        exact("Azokat a dolgokat hagyja ki a rajzolásból, amik úgysem látszanak: túl messzi entitások, részecskék, névtáblák. Ez a legtöbb FPS-t hozó trükk.", "Skips drawing things you cannot see anyway: distant entities, particles, nametags. This is the trick that gives the most FPS.");
        exact("Ég", "Sky");
        exact("Az időjárás, a felhők és az égbolt elrejtése. Gyorsabb lesz a játék, cserébe üres lesz a látkép háttere.", "Hides the weather, the clouds and the sky. The game gets faster, but the background becomes empty.");
        exact("Chunk optimalizálás", "Chunk optimization");
        exact("A világ darabjainak (chunkoknak) a betöltését és felépítését osztja be időben, hogy ne akadjon a játék, amikor új területre érsz.", "Schedules loading and building of world pieces (chunks) over time so the game does not stutter when you reach new terrain.");
        exact("Chunk fade-in", "Chunk fade-in");
        exact("A most megjelenő világdarabok finom beúszását állítja. Kikapcsolva azonnal megjelennek, bekapcsolva szép lassan olvadnak a képbe.", "Controls the smooth fade-in of newly built world pieces. Turned off they appear immediately; turned on they fade into the view (may be slightly slower).");
        exact("Részecskék", "Particles");
        exact("A világ apró effektjeinek (füst, törmelék, szikrák) elrejtése, hogy kevesebbet kelljen rajzolni.", "Hides the world's small effects (smoke, debris, sparks) so less has to be drawn.");
        exact("Világ", "World");
        exact("A világ látványához tartozó beállítások: víz alatti köd és a képernyőn lévő tűz elrejtése.", "Settings for the look of the world: underwater fog and hiding fire on the screen.");
        exact("Motion blur", "Motion blur");
        exact("Mozgás közben enyhe elmosást tesz a képre, amitől a játék mozgása simábbnak tűnik. Lassíthatja a gépet.", "Adds a slight blur while moving, which makes motion look smoother. Can slow the game down.");
        exact("HUD", "HUD");
        exact("A képernyőre írt szövegek (HUD) kinézetének beállításai.", "Settings for the look of the on-screen text and HUD.");
        exact("Mana és sebzés", "Mana and damage");
        exact("A manát és a sebzést mutató kicsi kijelzők be- és kikapcsolása, helyzete és mérete.", "Turn the small mana and damage displays on and off, and set their position and size.");
        exact("Felvétel", "Recording");
        exact("A képernyőfelvétel (videó készítése) beállításai: milyen éles legyen, hány kocka másodpercenként, látszódjon-e a REC jel.", "Screen recording settings: sharpness, frames per second, and whether the REC indicator is shown.");
        exact("Mentés", "Saving");
        exact("A kész felvételek mentési helye, megnyitása és a felvétel indítása vagy leállítása.", "Where recordings are saved, opening the folder, and starting or stopping a recording.");
        exact("A felvétel indításához és leállításához tartozó gyorsbillentyű. A gomb vagy a billentyű is ki-be kapcsolja a felvételt.", "The hotkey that starts and stops recording. The button or the key both toggle it.");
        exact("A képernyőfelvétel állapota és az Indítás / leállítás gomb. A gyorsbillentyű is ki-be kapcsolja a felvételt.", "The screen recorder's status and the Start / stop button. The hotkey also toggles recording.");
        exact("NoRender inaktív ablaknál", "NoRender when inactive");
        exact("Ha másik ablakban vagy, egyáltalán nem rajzolja ki a játék képét. Nagyon sokat spórol, de visszaváltva egy pillanatra újra kell épülnie a képnek.", "When you are in another window, the game is not drawn at all. Saves a lot, but the view needs a moment to rebuild when you switch back.");
        exact("Némítás inaktív ablaknál", "Mute when inactive");
        exact("Ha másik ablakban vagy, elnémítja a játék hangját.", "Mutes the game's sound while you are in another window.");
        exact("Chunk mesh építés szüneteltetése inaktívkor", "Pause chunk mesh building when inactive");
        exact("Ha az ablak nincs elöl, nem építi tovább a világ darabjait, így a háttérben sem pörög a gép.", "When the window is not in front, world pieces stop being built, so the computer does not keep working in the background.");
        exact("HUD renderelés szüneteltetése inaktívkor", "Pause HUD rendering when inactive");
        exact("Ha a játék nincs előtérben, a HUD (szövegek, ikonok) sem rajzolódik ki.", "When the game is not in the foreground, the HUD (text, icons) is not drawn either.");
        exact("Auto FPS Limit idle", "Auto FPS Limit idle");
        exact("Ha az ablak háttérben van, a beállított idő (perc és másodperc) után csökkenti a képfrissítést a megadott FPS értékre. Visszaváltva azonnal visszaáll a teljes sebesség.", "When the window is in the background, after the set time (minutes and seconds) the frame rate drops to the given FPS value. Switching back restores full speed immediately.");
        exact("FPS Limit azonnal inaktívkor", "FPS Limit immediately when inactive");
        exact("Bekapcsolva az FPS csökkentés nem várja meg a fenti időt, hanem rögtön életbe lép, amikor az ablak háttérbe kerül.", "When on, the FPS reduction does not wait for the time above; it applies as soon as the window goes to the background.");
        exact("Előbeállítás: a legnagyobb FPS-hez", "Presets: for the highest FPS");
        exact("Gyorsgombok, amik egyszerre kapcsolnak be sok FPS-növelő beállítást. A Max teljesítmény értelmes alap, az Extrém még a látvány rovására is a maximumot hozza ki.", "One-click shortcuts that turn on many FPS-boosting settings at once. Max performance is a sensible base; Extreme squeezes out the maximum even at the cost of looks.");
        exact("Távoli entitások", "Distant entities");
        exact("A csúszkán beállított távolságon túli lényeket (mobokat, tárgyakat) nem rajzolja ki. A csúszka adja meg a határt blokkban.", "Does not draw creatures and items beyond the distance set on the slider. The slider sets the limit in blocks.");
        exact("Távoli játékosok is", "Distant players too");
        exact("Bekapcsolva a távoli játékosokat is elrejti ugyanazzal a távolsággal. PVP-ben érdemes kikapcsolva hagyni.", "When on, distant players are hidden with the same distance too. In PvP it is best left off.");
        exact("Megnevezett entitások is", "Named entities too");
        exact("Bekapcsolva azokat a lényeket is elrejti, amelyeknek neve van (például megnevezett mobok, háziállatok).", "When on, entities that have a name (for example named mobs or pets) are hidden as well.");
        exact("Távoli névtáblák", "Distant nametags");
        exact("A csúszkán beállított távolságon túli névtáblákat (játékos- és mobneveket) nem rajzolja ki.", "Nametags (player and mob names) beyond the distance set on the slider are not drawn.");
        exact("Távoli blokk entitások", "Distant block entities");
        exact("A távoli ládák, táblák, máglyák és más külön rajzolt blokkok elrejtése a csúszkán megadott távolságon túl.", "Hides distant chests, signs, campfires and other specially drawn blocks beyond the distance set on the slider.");
        exact("Távoli részecskék", "Distant particles");
        exact("A csúszkán beállított távolságon túli részecskéket (füst, szikrák, effektek) nem rajzolja ki.", "Particles (smoke, sparks, effects) beyond the distance set on the slider are not drawn.");
        exact("Eső / hó kikapcsolása", "Disable rain / snow");
        exact("Elrejti az esőt és a havat. A világ nem lesz vizesebb tőle, csak nem kell kirajzolni.", "Hides rain and snow. The world does not get any wetter; it just does not have to be drawn.");
        exact("Felhők kikapcsolása", "Disable clouds");
        exact("Nem rajzolja ki a felhőket az égen.", "Does not draw the clouds in the sky.");
        exact("Ég kikapcsolása (üres látkép)", "Disable sky (blank backdrop)");
        exact("Teljesen elrejti az eget, helyette sima szín marad a háttérben. A legtöbbet akkor spórolsz, ha a felhőket is kikapcsolod.", "Hides the sky entirely, leaving a plain colour in the background. You save the most if clouds are disabled too.");
        exact("Chunk betöltés optimalizálás", "Chunk loading optimization");
        exact("Okosabban osztja be a világdarabok betöltését és felépítését, így gyorsabban jelenik meg a környezet és kevesebbet akad a játék.", "Schedules loading and building of world pieces more cleverly, so the surroundings appear faster and the game stutters less.");
        exact("Chunk build budget / frame", "Chunk build budget / frame");
        exact("Hány világdarabot építhet fel a játék egy képkocka alatt. Kevesebb = simább játék, de lassabban épül fel a világ.", "How many world pieces the game may build during one frame. Fewer = smoother play, but the world builds up more slowly.");
        exact("Chunk buffer feltöltés / frame", "Chunk buffer uploads / frame");
        exact("Legfeljebb ennyi világdarab kerülhet fel a videókártyára egy képkocka alatt. Kisebb érték simább játékot ad, de a világ kicsit lassabban frissül.", "At most this many world pieces may be uploaded to the graphics card in one frame. A smaller value gives smoother play, but the world updates a bit more slowly.");
        exact("Távolság prioritás (közeli chunk előbb)", "Distance priority (near chunks first)");
        exact("A hozzád közelebbi világdarabokat építi fel előbb, így hamarabb lesz kész a látótér.", "Builds the world pieces closer to you first, so your field of view is ready sooner.");
        exact("Occlusion culling (teljesen takart chunkok)", "Occlusion culling (fully hidden chunks)");
        exact("Nem rajzolja ki azokat a világdarabokat, amelyeket épületek vagy dombok teljesen eltakarnak.", "Does not draw world pieces that are completely hidden by buildings or hills.");
        exact("LOD: távoli chunk rebuild ritkítás", "LOD: distant chunk rebuild throttling");
        exact("A nagyon távoli világdarabokat ritkábban építi újra, amit úgysem veszel észre, cserébe kevesebb munka jut rájuk.", "Rebuilds very distant world pieces less often; you hardly notice, yet it saves work on them.");
        exact("Fade időtartam", "Fade duration");
        exact("Mennyi idő alatt úszik be egy új világdarab. Rövid = gyors megjelenés, hosszú = lágyabb átmenet.", "How long a new world piece takes to fade in. Short = quick appearance, long = gentler transition.");
        exact("Kezdeti fade kihagyása", "Skip initial fade");
        exact("Bekapcsolva a világdarabok egy kezdeti ideig nem úsznak be, hanem azonnal megjelennek, aztán később már szépen beúsznak.", "When on, world pieces do not fade in for an initial period; they appear immediately, then fade in normally later.");
        exact("Kihagyás hossza", "Skip duration");
        exact("Meddig tartson az a kezdeti idő, amíg a beúszás ki van hagyva.", "How long the initial period lasts during which fade-in is skipped.");
        exact("Block Break részecskék", "Block break particles");
        exact("Elrejti a blokkütéskor keletkező apró törmeléket.", "Hides the small debris created when breaking blocks.");
        exact("MINDEN PARTICLE KIKAPCSOLÁSA", "DISABLE ALL PARTICLES");
        exact("Teljesen elrejti az összes részecskét. A legtöbb FPS-t hozza, de a világ sokkal élettelenebb lesz tőle.", "Hides all particles completely. Gives the most FPS, but the world feels much more lifeless.");
        exact("Tűz Overlay", "Fire Overlay");
        exact("Bekapcsolva nem takarja el a tűz a képernyőt, amikor égsz. A Beállítás gombbal a tűz mérete is szabályozható.", "When on, fire does not cover the screen while you are burning. The Settings button adjusts the fire's size too.");
        exact("Víz alatti köd kikapcsolása", "Disable underwater fog");
        exact("Víz alatt is tisztán lehet látni, mert a kék homály nem takarja el a látképet.", "Lets you see clearly underwater because the blue haze no longer blocks the view.");
        exact("Motion Blur", "Motion Blur");
        exact("Bekapcsolja a mozgásból eredő elmosást. Mozgásnál a kép enyhén elkenődik, amitől simábbnak tűnik a játék, de picit lassíthatja a gépet.", "Turns on motion blur. When moving, the picture smears slightly, which makes the game feel smoother but can slow the machine down a little.");
        exact("Erősség", "Strength");
        exact("Mennyire erős legyen az elmosás. Kicsi értéknél alig látszik, nagyobb értéknél erősebben elkenődik a kép.", "How strong the blur is. At a low value it is barely visible; at a higher value the picture smears more.");
        exact("Minták száma", "Sample count");
        exact("Hány helyről vesz mintát az elmosás kiszámításához. Több minta simább képet ad, de jobban megterheli a gépet.", "How many samples are taken to compute the blur. More samples give a smoother image but put more load on the machine.");
        exact("HUD szöveg árnyék", "HUD text shadow");
        exact("A HUD szövege alá árnyékot rajzol, hogy olvashatóbb legyen világos háttér előtt is.", "Draws a shadow under the HUD text so it stays readable against a light background.");
        exact("Szerver HUD effektek (PUA) elrejtése a title-ből és subtitle-ből", "Hide server HUD effects (PUA) from title and subtitle");
        exact("Eltünteti a szerver által a címbe és alcímbe csempészett különleges HUD elemeket (speciális karakterekkel rajzolt ikonokat, sávokat).", "Removes the special HUD elements that servers sneak into the title and subtitle (icons and bars drawn with special characters).");
        exact("Mana kijelzés", "Mana display");
        exact("Bekapcsolja a manát mutató kis kijelzőt a képernyőn.", "Turns on the small mana display on screen.");
        exact("Mana X", "Mana X");
        exact("A mana kijelző vízszintes helye a képernyő bal szélétől számítva, pixelszámban.", "Horizontal position of the mana display from the left edge of the screen, in pixels.");
        exact("Mana Y", "Mana Y");
        exact("A mana kijelző függőleges helye a képernyő tetejétől számítva, pixelszámban.", "Vertical position of the mana display from the top of the screen, in pixels.");
        exact("Mana méret", "Mana size");
        exact("A mana kijelző mérete százalékban. 100% az alapméret.", "Size of the mana display in percent. 100% is the default size.");
        exact("Sebzés kijelzés", "Damage display");
        exact("Bekapcsolja a sebzést mutató kis kijelzőt a képernyőn.", "Turns on the small damage display on screen.");
        exact("Sebzés X", "Damage X");
        exact("A sebzés kijelző vízszintes helye a képernyő bal szélétől számítva, pixelszámban.", "Horizontal position of the damage display from the left edge of the screen, in pixels.");
        exact("Sebzés Y", "Damage Y");
        exact("A sebzés kijelző függőleges helye a képernyő tetejétől számítva, pixelszámban.", "Vertical position of the damage display from the top of the screen, in pixels.");
        exact("Sebzés méret", "Damage size");
        exact("A sebzés kijelző mérete százalékban. 100% az alapméret.", "Size of the damage display in percent. 100% is the default size.");
        exact("Minőség", "Quality");
        exact("A felvétel felbontása. A kicsi (480p) gyorsabb és kisebb fájl, a legnagyobb (natív) a legélesebb, de sok helyet foglal.", "Recording resolution. Small (480p) is faster and makes smaller files; the largest (native) is the sharpest but takes a lot of space.");
        exact("Kocka / másodperc", "Frames / second");
        exact("Hány képet rögzít másodpercenként. Több = simább videó, de nagyobb fájl.", "How many frames are captured per second. More = smoother video, but a larger file.");
        exact("Képminőség", "Image quality");
        exact("A kép tömörítésének minősége. Magasabb érték = szebb videó, de nagyobb fájl.", "Image compression quality. Higher = nicer video, but a larger file.");
        exact("REC jelzés mutatása", "Show REC indicator");
        exact("Bekapcsolva egy piros REC jel látszik a képernyőn, amíg felvétel készül.", "When on, a red REC indicator is shown on screen while recording.");
        exact("Mappa", "Folder");
        exact("A mappa neve, ahová a felvételek mentődnek. Üresen hagyva a recordings mappába kerülnek.", "Name of the folder recordings are saved to. Left empty they go into the recordings folder.");
        exact("Felvételek", "Recordings");
        exact("Megnyitja a felvételek mappáját a géped fájlkezelőjében.", "Opens the recordings folder in your file explorer.");

        // --- HUD info-icon tooltips (titles and explanations) ---
        exact("Auto Boss Felismerés", "Auto boss detection");
        exact("A boss sávból magától felismeri, épp melyik boss elé álltál, így nem kell kézzel kiválasztani.", "Detects from the boss bar which boss you are facing, so you do not have to pick one by hand.");
        exact("Boss Értesítő", "Boss notification");
        exact("Kiválasztja, melyik bossra figyeljen a játék. Kattintva mindig a következő boss nevére vált.", "Picks which boss the game watches. Clicking switches to the next boss name.");
        exact("FPS / CPS", "FPS / CPS");
        exact("Az FPS (képkocka/másodperc) és a CPS (kattintás/másodperc) számláló külön-külön kapcsolható be vagy ki.", "The FPS (frames/second) and CPS (clicks/second) counters can be switched on or off separately.");
        exact("Nyíl/mp / Totem", "Arrows/s / Totem");
        exact("Az egy másodperc alatt kilőtt nyilak számát és az elhasznált totemek számát mutató kijelző kapcsolói.", "Switches for the display showing arrows fired per second and totems used.");
        exact("Lidérc cooldown", "Liderc cooldown");
        exact("Kiírja a képernyőre, mennyi idő van még hátra a lidérc képesség cooldownjából.", "Shows on screen how much time is left of the Liderc ability cooldown.");
        exact("Fullbright", "Fullbright");
        exact("Felerősíti a fényt, hogy sötét helyen (barlangban, éjjel) is mindent láss. A G billentyűvel is ki-be kapcsolható.", "Boosts the light so you can see everything in dark places (caves, night). The G key toggles it too.");
        exact("Slot 1", "Slot 1");
        exact("Slot 2", "Slot 2");
        exact("Slot 3", "Slot 3");
        exact("Slot 4", "Slot 4");
        exact("Slot 5", "Slot 5");
        exact("Slot 6", "Slot 6");
        exact("Slot 7", "Slot 7");
        exact("Slot 8", "Slot 8");
        exact("Slot 9", "Slot 9");
        exact("A hotbar 1. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 1.");
        exact("A hotbar 2. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 2.");
        exact("A hotbar 3. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 3.");
        exact("A hotbar 4. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 4.");
        exact("A hotbar 5. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 5.");
        exact("A hotbar 6. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 6.");
        exact("A hotbar 7. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 7.");
        exact("A hotbar 8. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 8.");
        exact("A hotbar 9. rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.", "Shows the small HUD indicator of the item in hotbar slot 9.");
        exact("Offhand", "Offhand");
        exact("A második kézben (pajzs, totem) tartott tárgy kijelzőjét mutatja a HUD-on.", "Shows the HUD indicator of the item held in the off hand (shield, totem).");
        exact("Cooldown kész jelzés", "Cooldown ready marker");
        exact("Amikor egy cooldown lejár, egy rövid kész feliratot vagy pipát ír a tárgy kijelzőjére.", "When a cooldown ends, shows a short ready text or check mark on the item indicator.");
        exact("HUD Slotok", "HUD slots");
        exact("Tíz kis gomb egymás mellett: az 1–9 a hotbar rekeszeit, a 0 az offhandet kapcsolja.", "Ten small buttons in a row: 1–9 toggle the hotbar slots, 0 toggles the offhand.");
        exact("Egy tárgy preset: a neve, a modellazonosítója (CMD) és a bal/jobb kattintáshoz tartozó cooldown másodpercben.", "An item preset: its name, model id (CMD) and the left/right click cooldowns in seconds.");
        exact("Fejleszthető tárgy preset. A nyíllal kinyithatók a szintek, mindegyikhez külön cooldown tartozik.", "A leveled item preset. The arrow expands its levels, each with its own cooldown.");
        exact("Egy szint a fejleszthető tárgyból: bal és jobb kattintás cooldownja másodpercben, zárójelben a mana-költséggel.", "One level of a leveled item: left and right click cooldown in seconds, with the mana cost in brackets.");

        // --- Optimizer per-row reset chip tooltip ---
        exact("Beállítás alaphelyzete", "Reset setting");
        exact("Visszaállítja ezt a beállítást az alapértékre. Nyomd le a Shiftet a kattintáshoz.", "Restores this setting to its default value. Hold Shift to click.");
        exact("Shift lenyomva: kattintásra visszaállítja ezt a beállítást az alapértékre.", "Shift held: click to restore this setting to its default value.");

        // --- Section reset chip tooltip (HUD + optimizer) ---
        exact("Szekció alaphelyzete", "Reset section");
        exact("Visszaállítja a szekció összes beállítását az alapértékre. Nyomd le a Shiftet a kattintáshoz.", "Restores all settings in this section to their default values. Hold Shift to click.");
        exact("Shift lenyomva: kattintásra visszaállítja a szekció összes beállítását az alapértékre.", "Shift held: click to restore all settings in this section to their default values.");

        // --- HUD section-card info-icon tooltips ---
        exact("Boss", "Boss");
        exact("A boss figyeléséhez tartozó beállítások: automatikus felismerés és a figyelt boss kiválasztása.", "Settings for boss tracking: automatic detection and picking which boss to watch.");
        exact("Kijelzés", "Display");
        exact("A képernyőn megjelenő számlálók (FPS, CPS, nyilak, totemek, cooldown) ki- és bekapcsolása.", "Turns the on-screen counters (FPS, CPS, arrows, totems, cooldown) on and off.");
        exact("Világítás", "Lighting");
        exact("A látvány fényerejéhez tartozó beállítások, például a Fullbright.", "Settings for the brightness of the view, such as Fullbright.");
        exact("A hotbar rekeszeihez és az offhandhez tartozó kijelzők külön-külön kapcsolhatók.", "The indicators for the hotbar slots and the offhand can be toggled separately.");
        exact("Tárgy presetek", "Item presets");
        exact("Normál és fejleszthető item presetek", "Normal and leveled item presets.");
        exact("Normál Itemek", "Normal items");
        exact("A beállított normál tárgy presetek listája; mindegyikhez külön cooldown tartozik.", "The list of configured normal item presets; each has its own cooldown.");
        exact("Fejleszthető Itemek", "Leveled items");
        exact("A beállított fejleszthető tárgy presetek listája; a nyíllal a szintek is kinyithatók.", "The list of configured leveled item presets; the arrow expands the levels too.");

        // Pure ASCII labels ("HUD Slotok", "Vissza", "Alap", ...) never reach
        // the accented phrase pass because of the fast path, so register them
        // for whole-string lookup as well. Without this the English UI kept a
        // few Hungarian labels and searching for their English text missed.
        for (Map.Entry<String, String> entry : PHRASES.entrySet()) {
            String key = entry.getKey();
            boolean ascii = true;
            for (int i = 0; i < key.length(); i++) {
                if (key.charAt(i) >= 0x80) {
                    ascii = false;
                    break;
                }
            }
            if (ascii) EXACT.putIfAbsent(key, entry.getValue());
        }

        buildOrdered();
    }
}
