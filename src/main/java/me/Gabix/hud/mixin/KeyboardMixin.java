package me.Gabix.hud.mixin;

import me.Gabix.core.ActionbarStorageClient;
import me.Gabix.fireoverlay.screen.FireOverlayConfigScreen;
import me.Gabix.hud.HudPositionEditorScreen;
import me.Gabix.hud.StorageConfigScreen;
import me.Gabix.optimizer.OptimizerConfigScreen;
import me.Gabix.ui.ThemeScreen;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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
 *
 * <p>Gépelés közben (chat, parancs, szövegmező) nem nyílik meg, mert ott a
 * Shift a szövegkijelöléshez kell.</p>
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
        // A saját menü és bármelyik almenüje nyitva van: a gombbal ne nyíljon
        // újabb példány a tetejére.
        if (mvp$isOwnMenu(client.currentScreen)) return;
        // Ne zavarjon gépelés közben: a chatben és minden szövegmezős
        // képernyőn a Shift mást jelent (kijelölés), ezért ott nem nyitunk menüt.
        if (mvp$isTyping(client.currentScreen)) return;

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

    /** Igaz, ha a saját beállításmenünk vagy annak egy almenüje van nyitva. */
    @Unique
    private static boolean mvp$isOwnMenu(Screen screen) {
        return screen instanceof StorageConfigScreen
                || screen instanceof HudPositionEditorScreen
                || screen instanceof ThemeScreen
                || screen instanceof OptimizerConfigScreen
                || screen instanceof FireOverlayConfigScreen;
    }

    /** Igaz, ha a képernyőn éppen szöveget írunk (chat, parancs, szövegmező). */
    @Unique
    private static boolean mvp$isTyping(Screen screen) {
        if (screen == null) return false;
        if (screen instanceof ChatScreen) return true;
        return screen.getFocused() instanceof TextFieldWidget;
    }
}
