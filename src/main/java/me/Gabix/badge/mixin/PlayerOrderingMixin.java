package me.Gabix.badge.mixin;

import me.Gabix.badge.ModPlayerTracker;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(value = PlayerListHud.class, priority = 2000)
public class PlayerOrderingMixin {

    /** Sort keys by player name; see {@link #normalized(String)}. */
    private static final Map<String, String> NORMALIZED_NAMES = new ConcurrentHashMap<>();

    @Shadow
    @Final
    @Mutable
    private static Comparator<PlayerListEntry> ENTRY_ORDERING;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void overrideOrdering(CallbackInfo ci) {
        Comparator<PlayerListEntry> original = ENTRY_ORDERING;

        ENTRY_ORDERING = (entry1, entry2) -> {
            boolean user1HasMod = ModPlayerTracker.usesMod(
                    entry1.getProfile().getId(), entry1.getProfile().getName());
            boolean user2HasMod = ModPlayerTracker.usesMod(
                    entry2.getProfile().getId(), entry2.getProfile().getName());

            if (user1HasMod && !user2HasMod) return -1;
            if (!user1HasMod && user2HasMod) return 1;

            if (user1HasMod && user2HasMod) {
                String name1 = entry1.getProfile().getName();
                String name2 = entry2.getProfile().getName();
                int cmp = compareNormalized(name1, name2);
                if (cmp != 0) return cmp;
            }

            return original.compare(entry1, entry2);
        };
    }

    private static int compareNormalized(String a, String b) {
        String ka = normalized(a);
        String kb = normalized(b);

        int len = Math.min(ka.length(), kb.length());
        for (int i = 0; i < len; i++) {
            char ca = ka.charAt(i);
            char cb = kb.charAt(i);
            if (ca != cb) {
                return Character.compare(ca, cb);
            }
        }
        return Integer.compare(ka.length(), kb.length());
    }

    /**
     * Memoised sort key.
     *
     * <p>{@code Normalizer.normalize} plus a {@code StringBuilder} allocates two
     * strings per comparison, and vanilla sorts the whole tab list every frame
     * it is open. On a server with 80 players that is roughly a thousand
     * normalisations and two thousand short-lived strings per frame — pure
     * garbage on the render thread, and this comparator was in front of it.</p>
     *
     * <p>Names are stable for a session, so a plain cache removes the work
     * entirely after the first few frames.</p>
     */
    private static String normalized(String name) {
        if (name == null) return "";
        String cached = NORMALIZED_NAMES.get(name);
        if (cached != null) return cached;

        String value = normalizeForSort(name);
        if (NORMALIZED_NAMES.size() > 512) NORMALIZED_NAMES.clear();
        NORMALIZED_NAMES.put(name, value);
        return value;
    }

    private static String normalizeForSort(String s) {
        if (s == null) return "";
        String decomposed = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if ((c >= '0' && c <= '9') ||
                    (c >= 'A' && c <= 'Z') ||
                    (c >= 'a' && c <= 'z')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}