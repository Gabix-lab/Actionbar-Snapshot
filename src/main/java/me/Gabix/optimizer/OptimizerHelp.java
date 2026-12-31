package me.Gabix.optimizer;

import java.util.HashMap;
import java.util.Map;

/**
 * Plain-language explanations for the optimizer's cards and rows.
 *
 * <p>Every switch in the optimizer menu gets a small "i" icon beside it; the
 * explanation shown on hover comes from this table. The keys are the row and
 * section titles exactly as they are passed to {@code label()} (colour codes
 * stripped), so the table does not depend on the config field names and a
 * row keeps its help when its wording changes in only one place.</p>
 */
public final class OptimizerHelp {

    private static final Map<String, String> HELP = new HashMap<>();

    private OptimizerHelp() {
    }

    private static void put(String title, String text) {
        HELP.put(title, text);
    }

    /** Strips Minecraft colour codes and trims the text. */
    private static String plain(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\u00a7') {
                i++;
                continue;
            }
            sb.append(ch);
        }
        return sb.toString().trim();
    }

    /**
     * Explanation for a row or section title, or null when the title is not a
     * setting (a hint, a status or a button row without a switch).
     */
    public static String find(String title) {
        String key = plain(title);
        if (key.isEmpty()) return null;
        return HELP.get(key);
    }

    static {
        // --- Section cards ---
        put("Inaktív ablak",
                "Akkor lép működésbe, amikor a Minecraft ablaka nincs elöl, például átváltasz a böngészőre. Ilyenkor a játék leállítja a képet, hogy ne vegye el a géperőt.");
        put("FPS Limit",
                "Ha az ablak háttérben marad, egy idő után visszafogja a képfrissítést. Visszaváltva a játék azonnal újra teljes sebességgel fut.");
        put("Culling",
                "Azokat a dolgokat hagyja ki a rajzolásból, amik úgysem látszanak: túl messzi entitások, részecskék, névtáblák. Ez a legtöbb FPS-t hozó trükk.");
        put("Ég",
                "Az időjárás, a felhők és az égbolt elrejtése. Gyorsabb lesz a játék, cserébe üres lesz a látkép háttere.");
        put("Chunk optimalizálás",
                "A világ darabjainak (chunkoknak) a betöltését és felépítését osztja be időben, hogy ne akadjon a játék, amikor új területre érsz.");
        put("Chunk fade-in",
                "A most megjelenő világdarabok finom beúszását állítja. Kikapcsolva azonnal megjelennek, bekapcsolva szép lassan olvadnak a képbe.");
        put("Részecskék",
                "A világ apró effektjeinek (füst, törmelék, szikrák) elrejtése, hogy kevesebbet kelljen rajzolni.");
        put("Világ",
                "A világ látványához tartozó beállítások: víz alatti köd és a képernyőn lévő tűz elrejtése.");
        put("Motion blur",
                "Mozgás közben enyhe elmosást tesz a képre, amitől a játék mozgása simábbnak tűnik. Lassíthatja a gépet.");
        put("HUD",
                "A képernyőre írt szövegek (HUD) kinézetének beállításai.");
        put("Mana és sebzés",
                "A manát és a sebzést mutató kicsi kijelzők be- és kikapcsolása, helyzete és mérete.");
        put("Felvétel",
                "A képernyőfelvétel (videó készítése) beállításai: milyen éles legyen, hány kocka másodpercenként, látszódjon-e a REC jel.");
        put("Mentés",
                "A kész felvételek mentési helye, megnyitása és a felvétel indítása vagy leállítása.");
        put("REC - ",
                "A felvétel indításához és leállításához tartozó gyorsbillentyű. A gomb vagy a billentyű is ki-be kapcsolja a felvételt.");
        put("Felvétel állapota",
                "A képernyőfelvétel állapota és az Indítás / leállítás gomb. A gyorsbillentyű is ki-be kapcsolja a felvételt.");

        // --- Inactive window ---
        put("NoRender inaktív ablaknál",
                "Ha másik ablakban vagy, egyáltalán nem rajzolja ki a játék képét. Nagyon sokat spórol, de visszaváltva egy pillanatra újra kell épülnie a képnek.");
        put("Némítás inaktív ablaknál",
                "Ha másik ablakban vagy, elnémítja a játék hangját.");
        put("Chunk mesh építés szüneteltetése inaktívkor",
                "Ha az ablak nincs elöl, nem építi tovább a világ darabjait, így a háttérben sem pörög a gép.");
        put("HUD renderelés szüneteltetése inaktívkor",
                "Ha a játék nincs előtérben, a HUD (szövegek, ikonok) sem rajzolódik ki.");

        // --- FPS limit ---
        put("Auto FPS Limit idle",
                "Ha az ablak háttérben van, a beállított idő (perc és másodperc) után csökkenti a képfrissítést a megadott FPS értékre. Visszaváltva azonnal visszaáll a teljes sebesség.");
        put("FPS Limit azonnal inaktívkor",
                "Bekapcsolva az FPS csökkentés nem várja meg a fenti időt, hanem rögtön életbe lép, amikor az ablak háttérbe kerül.");

        // --- Performance presets ---
        put("Előbeállítás: a legnagyobb FPS-hez",
                "Gyorsgombok, amik egyszerre kapcsolnak be sok FPS-növelő beállítást. A Max teljesítmény értelmes alap, az Extrém még a látvány rovására is a maximumot hozza ki.");

        // --- Culling ---
        put("Távoli entitások",
                "A csúszkán beállított távolságon túli lényeket (mobokat, tárgyakat) nem rajzolja ki. A csúszka adja meg a határt blokkban.");
        put("Távoli játékosok is",
                "Bekapcsolva a távoli játékosokat is elrejti ugyanazzal a távolsággal. PVP-ben érdemes kikapcsolva hagyni.");
        put("Megnevezett entitások is",
                "Bekapcsolva azokat a lényeket is elrejti, amelyeknek neve van (például megnevezett mobok, háziállatok).");
        put("Távoli névtáblák",
                "A csúszkán beállított távolságon túli névtáblákat (játékos- és mobneveket) nem rajzolja ki.");
        put("Távoli blokk entitások",
                "A távoli ládák, táblák, máglyák és más külön rajzolt blokkok elrejtése a csúszkán megadott távolságon túl.");
        put("Távoli részecskék",
                "A csúszkán beállított távolságon túli részecskéket (füst, szikrák, effektek) nem rajzolja ki.");

        // --- Sky ---
        put("Eső / hó kikapcsolása",
                "Elrejti az esőt és a havat. A világ nem lesz vizesebb tőle, csak nem kell kirajzolni.");
        put("Felhők kikapcsolása",
                "Nem rajzolja ki a felhőket az égen.");
        put("Ég kikapcsolása (üres látkép)",
                "Teljesen elrejti az eget, helyette sima szín marad a háttérben. A legtöbbet akkor spórolsz, ha a felhőket is kikapcsolod.");
        put("Látótávolság-határ ködbe olvasztása",
                "A távoli ködöt a látható világ széléhez húzza, így a táj nem ér véget éles vonallal, hanem szépen elolvad a horizonton.");

        // --- Chunk optimization ---
        put("Chunk betöltés optimalizálás",
                "Okosabban osztja be a világdarabok betöltését és felépítését, így gyorsabban jelenik meg a környezet és kevesebbet akad a játék.");
        put("Chunk build budget / frame",
                "Hány világdarabot építhet fel a játék egy képkocka alatt. Kevesebb = simább játék, de lassabban épül fel a világ.");
        put("Chunk buffer feltöltés / frame",
                "Legfeljebb ennyi világdarab kerülhet fel a videókártyára egy képkocka alatt. Kisebb érték simább játékot ad, de a világ kicsit lassabban frissül.");
        put("Távolság prioritás (közeli chunk előbb)",
                "A hozzád közelebbi világdarabokat építi fel előbb, így hamarabb lesz kész a látótér.");
        put("Occlusion culling (teljesen takart chunkok)",
                "Nem rajzolja ki azokat a világdarabokat, amelyeket épületek vagy dombok teljesen eltakarnak.");
        put("LOD: távoli chunk rebuild ritkítás",
                "A nagyon távoli világdarabokat ritkábban építi újra, amit úgysem veszel észre, cserébe kevesebb munka jut rájuk.");

        // --- Chunk fade-in ---
        put("Chunk fade-in",
                "A frissen felépült világdarabok finom beúszása. Kikapcsolva azonnal megjelennek, bekapcsolva szép lassan olvadnak a képbe (kissé lassabb lehet).");
        put("Fade időtartam",
                "Mennyi idő alatt úszik be egy új világdarab. Rövid = gyors megjelenés, hosszú = lágyabb átmenet.");
        put("Kezdeti fade kihagyása",
                "Bekapcsolva a világdarabok egy kezdeti ideig nem úsznak be, hanem azonnal megjelennek, aztán később már szépen beúsznak.");
        put("Kihagyás hossza",
                "Meddig tartson az a kezdeti idő, amíg a beúszás ki van hagyva.");

        // --- Particles ---
        put("Block Break részecskék",
                "Elrejti a blokkütéskor keletkező apró törmeléket.");
        put("MINDEN PARTICLE KIKAPCSOLÁSA",
                "Teljesen elrejti az összes részecskét. A legtöbb FPS-t hozza, de a világ sokkal élettelenebb lesz tőle.");

        // --- World ---
        put("Tűz Overlay",
                "Bekapcsolva nem takarja el a tűz a képernyőt, amikor égsz. A Beállítás gombbal a tűz mérete is szabályozható.");
        put("Víz alatti köd kikapcsolása",
                "Víz alatt is tisztán lehet látni, mert a kék homály nem takarja el a látképet.");

        // --- Motion blur ---
        put("Motion Blur",
                "Bekapcsolja a mozgásból eredő elmosást. Mozgásnál a kép enyhén elkenődik, amitől simábbnak tűnik a játék, de picit lassíthatja a gépet.");
        put("Erősség",
                "Mennyire erős legyen az elmosás. Kicsi értéknél alig látszik, nagyobb értéknél erősebben elkenődik a kép.");
        put("Minták száma",
                "Hány helyről vesz mintát az elmosás kiszámításához. Több minta simább képet ad, de jobban megterheli a gépet.");

        // --- HUD ---
        put("HUD szöveg árnyék",
                "A HUD szövege alá árnyékot rajzol, hogy olvashatóbb legyen világos háttér előtt is.");
        put("Szerver HUD effektek (PUA) elrejtése a title-ből és subtitle-ből",
                "Eltünteti a szerver által a címbe és alcímbe csempészett különleges HUD elemeket (speciális karakterekkel rajzolt ikonokat, sávokat).");

        // --- Mana and damage boxes ---
        put("Mana kijelzés",
                "Bekapcsolja a manát mutató kis kijelzőt a képernyőn.");
        put("Mana X",
                "A mana kijelző vízszintes helye a képernyő bal szélétől számítva, pixelszámban.");
        put("Mana Y",
                "A mana kijelző függőleges helye a képernyő tetejétől számítva, pixelszámban.");
        put("Mana méret",
                "A mana kijelző mérete százalékban. 100% az alapméret.");
        put("Sebzés kijelzés",
                "Bekapcsolja a sebzést mutató kis kijelzőt a képernyőn.");
        put("Sebzés X",
                "A sebzés kijelző vízszintes helye a képernyő bal szélétől számítva, pixelszámban.");
        put("Sebzés Y",
                "A sebzés kijelző függőleges helye a képernyő tetejétől számítva, pixelszámban.");
        put("Sebzés méret",
                "A sebzés kijelző mérete százalékban. 100% az alapméret.");

        // --- Recording ---
        put("Minőség",
                "A felvétel felbontása. A kicsi (480p) gyorsabb és kisebb fájl, a legnagyobb (natív) a legélesebb, de sok helyet foglal.");
        put("Kocka / másodperc",
                "Hány képet rögzít másodpercenként. Több = simább videó, de nagyobb fájl.");
        put("Képminőség",
                "A kép tömörítésének minősége. Magasabb érték = szebb videó, de nagyobb fájl.");
        put("REC jelzés mutatása",
                "Bekapcsolva egy piros REC jel látszik a képernyőn, amíg felvétel készül.");
        put("Mappa",
                "A mappa neve, ahová a felvételek mentődnek. Üresen hagyva a recordings mappába kerülnek.");
        put("Felvételek",
                "Megnyitja a felvételek mappáját a géped fájlkezelőjében.");
    }
}
