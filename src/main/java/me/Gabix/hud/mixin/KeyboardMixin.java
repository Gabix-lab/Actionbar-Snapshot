package me.Gabix.hud.mixin;

import me.Gabix.core.ActionbarStorageClient;
import me.Gabix.hud.StorageConfigScreen;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A beállítások menüjét a főmenüben és minden más képernyőn is megnyitja a
 * beállított gombbal.
 *
 * <p>A vanilla {@link KeyBinding} állapota csak akkor frissül, ha nincs nyitva
 * képernyő (vagy a képernyő átengedi az eseményeket), ezért itt a nyers
 * billentyű-eseményt figyeljük. A gomb a vezérlőkben átállítható marad.</p>
 */
@Mixin(Keyboard.class)
public class KeyboardMixin {

    @Inject(method = "onKey", at = @At("HEAD"))
    private void mvp$openConfigEverywhere(long window, int key, int scancode, int action, int modifiers,
                                          CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return;
        if (window != client.getWindow().getHandle()) return;
        if (client.currentScreen instanceof StorageConfigScreen) return;

        KeyBinding binding = ActionbarStorageClient.getConfigKeyBinding();
        if (binding == null) return;

        InputUtil.Key bound;
        try {
            bound = InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
        } catch (RuntimeException e) {
            return;
        }
        if (bound.getCategory() != InputUtil.Type.KEYSYM || bound.getCode() != key) return;

        client.setScreen(new StorageConfigScreen(ActionbarStorageClient.getConfig(), client.currentScreen));
    }
}
