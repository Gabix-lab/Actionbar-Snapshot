package me.Gabix.developer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

/**
 * A konténer-képernyőkön hoverelt tárgy másolásának időzítése.
 *
 * <p>A kurzor gyors mozgatása közben nem írjuk tele a vágólapot: csak akkor
 * másolunk, ha ugyanaz a tárgy legalább {@link #HOVER_DELAY_MS} ideje az
 * egér alatt van. Amikor az egér lekerül a tárgyról, az állapot nullázódik,
 * így visszatérve újra másol.</p>
 *
 * <p>Fejlesztői eszköz: csak a developer settings bekapcsolásakor másol.</p>
 */
public final class HoverCopy {
    /** Ennyi ideig kell az egérnek ugyanazon a tárgyon maradnia. */
    private static final long HOVER_DELAY_MS = 500L;

    /** Az utoljára hoverelt stack-példány; a slot tartalma cserénél új példány jön. */
    private static ItemStack hoveredStack;
    private static long hoveredSince;
    private static boolean copiedForCurrent;

    private HoverCopy() {
    }

    /**
     * A képernyő minden kirajzolásakor hívandó a pillanatnyilag hoverelt
     * tárggyal (üres stack, ha nincs ilyen).
     *
     * @return igaz, ha éppen most másolta a tárgy adatait a vágólapra
     */
    public static boolean onHovered(MinecraftClient client, ItemStack stack) {
        if (client == null || stack == null || stack.isEmpty() || !DevAccess.isToolsEnabled()) {
            reset();
            return false;
        }

        if (stack != hoveredStack) {
            hoveredStack = stack;
            hoveredSince = System.currentTimeMillis();
            copiedForCurrent = false;
            return false;
        }

        if (copiedForCurrent) return false;
        if (System.currentTimeMillis() - hoveredSince < HOVER_DELAY_MS) return false;

        copiedForCurrent = true;
        ItemClipboard.copy(client, stack);
        return true;
    }

    /** Képernyő bezárásakor hívandó, hogy a következő megnyitás frissen induljon. */
    public static void reset() {
        hoveredStack = null;
        copiedForCurrent = false;
    }
}
