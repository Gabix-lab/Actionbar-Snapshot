package me.Gabix.hud.mixin;

import me.Gabix.core.Translation;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Translates widget labels at the moment they are set.
 *
 * <p>Buttons and sliders draw their own message through vanilla code, so text
 * passed through {@code GuiCompat} never reaches them. Translating the message
 * here covers every widget the mod creates, including the sliders whose labels
 * are built from runtime values such as the motion blur strength.</p>
 *
 * <p>Only Hungarian phrases are rewritten, so vanilla screens keep their own
 * text untouched.</p>
 */
@Mixin(ClickableWidget.class)
public class ClickableWidgetMixin {

    @ModifyVariable(method = "setMessage", at = @At("HEAD"), argsOnly = true)
    private Text mvp$translateMessage(Text message) {
        if (message == null) return null;
        String raw = message.getString();
        String translated = Translation.tr(raw);
        return translated.equals(raw) ? message : Text.literal(translated);
    }
}
