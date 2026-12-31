package me.Gabix.badge.mixin;

import com.mojang.authlib.GameProfile;
import me.Gabix.badge.ModPlayerTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListEntry.class)
public abstract class PlayerListEntryMixin {

    @Shadow public abstract GameProfile getProfile();
    @Shadow private Text displayName;

    private static final Identifier DEFAULT_FONT = Identifier.of("minecraft", "default");
    private static final ThreadLocal<Boolean> IS_PROCESSING = ThreadLocal.withInitial(() -> false);

    /**
     * Last result, keyed by the exact {@code displayName} instance it was built
     * from.
     *
     * <p>Vanilla calls {@code getDisplayName()} once per entry per frame while
     * the tab list is open, and the nametag renderer calls it again for every
     * visible player. Building {@code Text.empty().append(...).append(...)}
     * every time allocated four objects and copied the whole name per call. The
     * {@code displayName} field only changes when the server sends a new one,
     * so an identity check makes the repeat calls free.</p>
     */
    @Unique
    private Text mvp$cachedSource;
    @Unique
    private Text mvp$cachedResult;
    @Unique
    private Text mvp$fallbackName;

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void overridePlayerName(CallbackInfoReturnable<Text> cir) {
        if (IS_PROCESSING.get()) return;

        try {
            IS_PROCESSING.set(true);

            PlayerListEntry entry = (PlayerListEntry) (Object) this;
            MinecraftClient client = MinecraftClient.getInstance();

            if (client.player == null || entry.getProfile() == null) return;

            boolean isSelf = entry.getProfile().getId().equals(client.player.getUuid());
            boolean isModUser = ModPlayerTracker.usesMod(
                    entry.getProfile().getId(), entry.getProfile().getName());

            if (!isSelf && !isModUser) return;

            Text baseDisplayName = this.displayName;
            if (baseDisplayName == null || baseDisplayName.getString().isEmpty()) {
                baseDisplayName = mvp$fallback(entry.getProfile().getName());
            }

            if (baseDisplayName == mvp$cachedSource && mvp$cachedResult != null) {
                cir.setReturnValue(mvp$cachedResult);
                return;
            }

            if (baseDisplayName.getString().contains("\uE111")) return;

            Style iconStyle = Style.EMPTY.withFont(DEFAULT_FONT).withColor(0xFFFFFF);
            MutableText badge = Text.literal("\uE111").setStyle(iconStyle);

            MutableText result = Text.empty();
            result.append(badge);
            result.append(baseDisplayName);

            mvp$cachedSource = baseDisplayName;
            mvp$cachedResult = result;
            cir.setReturnValue(result);

        } finally {
            IS_PROCESSING.set(false);
        }
    }

    /** The synthetic name used before the server sends a display name. */
    @Unique
    private Text mvp$fallback(String name) {
        Text fallback = mvp$fallbackName;
        if (fallback == null || !fallback.getString().equals(name)) {
            fallback = Text.literal(name == null ? "" : name);
            mvp$fallbackName = fallback;
        }
        return fallback;
    }
}
