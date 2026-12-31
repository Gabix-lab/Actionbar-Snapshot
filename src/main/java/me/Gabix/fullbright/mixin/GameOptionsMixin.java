package me.Gabix.fullbright.mixin;

import me.Gabix.fullbright.event.ToggleEvent;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lifts the "options are being saved" flag around {@code GameOptions.write}.
 *
 * <p>Writing reads every option through the same getter the renderer uses, so
 * without the flag the forced gamma would be persisted and would stay on disk
 * after fullbright is switched off. The flag is only raised for the duration of
 * the write, so the renderer keeps seeing the bright value.</p>
 */
@Mixin(GameOptions.class)
public class GameOptionsMixin {

    @Inject(method = "write", at = @At("HEAD"))
    private void onWriteHead(CallbackInfo ci) {
        ToggleEvent.isSaving = true;
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void onWriteReturn(CallbackInfo ci) {
        ToggleEvent.isSaving = false;
    }
}
