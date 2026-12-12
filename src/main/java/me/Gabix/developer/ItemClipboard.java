package me.Gabix.developer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Egy tárgy adatait másolja a vágólapra: az azonosítót, a darabszámot, a nevet
 * és a lore-t MiniMessage formátumban (hex színek, stílus-tagek), majd a teljes
 * NBT-t nyers SNBT-ként.
 *
 * <p>Példa egy színezett nevű és lore-os tárgyra:</p>
 * <pre>
 * minecraft:paper x1
 * name = &lt;bold&gt;&lt;#55ffff&gt;Téli Event kupon
 * lore[0] = &lt;#a8a8a8&gt;Csak a téli event alatt használható
 * nbt = {display:{...},CustomModelData:1001}
 * </pre>
 *
 * <p>Fejlesztői eszköz: csak a developer settings bekapcsolásakor érhető el.</p>
 */
public final class ItemClipboard {
    private ItemClipboard() {
    }

    /** A tárgy szöveges leírása; üres tárgynál üres string. */
    public static String describe(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";

        List<String> lines = new ArrayList<>();
        lines.add(Registries.ITEM.getId(stack.getItem()) + " x" + stack.getCount());
        lines.add("name = " + MiniMessageText.of(stack.getName()));

        NbtCompound display = stack.getSubNbt("display");
        if (display != null) {
            NbtList lore = display.getList("Lore", NbtElement.STRING_TYPE);
            for (int i = 0; i < lore.size(); i++) {
                lines.add("lore[" + i + "] = " + MiniMessageText.of(parseText(lore.getString(i))));
            }
        }

        NbtCompound nbt = stack.getNbt();
        if (nbt != null && !nbt.isEmpty()) {
            lines.add("nbt = " + nbt);
        }

        return String.join("\n", lines);
    }

    /** A tárgy adatait a vágólapra másolja, és visszaadja a másolt szöveget. */
    public static String copy(MinecraftClient client, ItemStack stack) {
        String text = describe(stack);
        if (text.isEmpty()) return text;

        client.keyboard.setClipboard(text);
        client.inGameHud.setOverlayMessage(
                Text.literal("§a✓ §7" + Registries.ITEM.getId(stack.getItem())), false);
        return text;
    }

    /** A lore JSON-jét szöveggé alakítja; hibás JSON esetén nyers szöveget ad. */
    private static Text parseText(String json) {
        try {
            Text parsed = Text.Serializer.fromJson(json);
            return parsed != null ? parsed : Text.literal(json);
        } catch (RuntimeException e) {
            return Text.literal(json);
        }
    }
}
