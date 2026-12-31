package me.Gabix.hud;

import java.util.HashMap;
import java.util.Map;

/**
 * Plain-language explanations for the HUD settings rows.
 *
 * <p>The keys are the row titles exactly as they are passed to
 * {@code RowEntry}, so a row keeps its help even if the underlying config
 * field is renamed. Rows whose title is data (item presets) use the shared
 * constants at the bottom instead.</p>
 */
public final class HudHelp {

    /** Explanation for an item preset row whose title is the item's name. */
    public static final String NORMAL_ITEM =
            "Egy tárgy preset: a neve, a modellazonosítója (CMD) és a bal/jobb kattintáshoz tartozó cooldown másodpercben.";
    /** Explanation for a leveled item preset header row. */
    public static final String LEVELED_ITEM =
            "Fejleszthető tárgy preset. A nyíllal kinyithatók a szintek, mindegyikhez külön cooldown tartozik.";
    /** Explanation for one level under a leveled item preset. */
    public static final String LEVEL_SUB =
            "Egy szint a fejleszthető tárgyból: bal és jobb kattintás cooldownja másodpercben, zárójelben a mana-költséggel.";

    private static final Map<String, String> HELP = new HashMap<>();

    private HudHelp() {
    }

    private static void put(String title, String text) {
        HELP.put(title, text);
    }

    /** Explanation for a row title, or null when the row has no help entry. */
    public static String find(String title) {
        if (title == null) return null;
        return HELP.get(title);
    }

    private static final Map<String, String> SECTION = new HashMap<>();

    /** Explanation for a section card title, or null when it has none. */
    public static String findSection(String title) {
        if (title == null) return null;
        return SECTION.get(title);
    }

    static {
        SECTION.put("Boss",
                "A boss figyeléséhez tartozó beállítások: automatikus felismerés és a figyelt boss kiválasztása.");
        SECTION.put("Kijelzés",
                "A képernyőn megjelenő számlálók (FPS, CPS, nyilak, totemek, cooldown) ki- és bekapcsolása.");
        SECTION.put("Világítás",
                "A látvány fényerejéhez tartozó beállítások, például a Fullbright.");
        SECTION.put("HUD Slotok",
                "A hotbar rekeszeihez és az offhandhez tartozó kijelzők külön-külön kapcsolhatók.");
        SECTION.put("Normál Itemek",
                "A beállított normál tárgy presetek listája; mindegyikhez külön cooldown tartozik.");
        SECTION.put("Fejleszthető Itemek",
                "A beállított fejleszthető tárgy presetek listája; a nyíllal a szintek is kinyithatók.");
    }

    static {
        put("Auto Boss Felismerés",
                "A boss sávból magától felismeri, épp melyik boss elé álltál, így nem kell kézzel kiválasztani.");
        put("Boss Értesítő",
                "Kiválasztja, melyik bossra figyeljen a játék. Kattintva mindig a következő boss nevére vált.");
        put("FPS / CPS",
                "Az FPS (képkocka/másodperc) és a CPS (kattintás/másodperc) számláló külön-külön kapcsolható be vagy ki.");
        put("Nyíl/mp / Totem",
                "Az egy másodperc alatt kilőtt nyilak számát és az elhasznált totemek számát mutató kijelző kapcsolói.");
        put("Lidérc cooldown",
                "Kiírja a képernyőre, mennyi idő van még hátra a lidérc képesség cooldownjából.");
        put("Fullbright",
                "Felerősíti a fényt, hogy sötét helyen (barlangban, éjjel) is mindent láss. A G billentyűvel is ki-be kapcsolható.");
        for (int i = 1; i <= 9; i++) {
            put("Slot " + i,
                    "A hotbar " + i + ". rekeszében lévő tárgy kis kijelzőjét mutatja a HUD-on.");
        }
        put("Offhand",
                "A második kézben (pajzs, totem) tartott tárgy kijelzőjét mutatja a HUD-on.");
        put("Cooldown kész jelzés",
                "Amikor egy cooldown lejár, egy rövid kész feliratot vagy pipát ír a tárgy kijelzőjére.");
        put("HUD Slotok",
                "Tíz kis gomb egymás mellett: az 1–9 a hotbar rekeszeit, a 0 az offhandet kapcsolja.");
    }
}
