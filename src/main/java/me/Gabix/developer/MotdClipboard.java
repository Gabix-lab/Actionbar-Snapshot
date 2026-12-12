package me.Gabix.developer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/**
 * A szerver MOTD-jét MiniMessage formátumban másolja a vágólapra, a színekkel
 * és stílusokkal együtt, pl.
 * {@code <bold><#55ffff>ᴡᴏᴏᴅ<#00a8a8>ᴄʀᴀꜰᴛ }.
 *
 * <p>A formázást a {@link MiniMessageText} végzi, mert a tárgy-adatok
 * másolása ugyanezt használja.</p>
 *
 * <p>Fejlesztői eszköz: csak a developer settings bekapcsolásakor érhető el.</p>
 */
public final class MotdClipboard {
    private MotdClipboard() {
    }

    /** A szerver MOTD-jét másolja a vágólapra, és visszaadja a másolt szöveget. */
    public static String copy(MinecraftClient client, ServerInfo server) {
        Text motd = server.label != null ? server.label : Text.literal(server.name);
        String mini = miniMessageString(motd);
        client.keyboard.setClipboard(mini);
        return mini;
    }

    /** A formázott szöveget MiniMessage stringgé alakítja. */
    public static String miniMessageString(Text text) {
        return MiniMessageText.of(text);
    }
}
