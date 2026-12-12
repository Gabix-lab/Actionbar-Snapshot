package me.Gabix.hud.mixin;

import me.Gabix.developer.HoverCopy;
import net.minecraft.client.MinecraftClient;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fejlesztői módban a konténer-képernyőkön (láda, hátizsák, saját inventár)
 * az egér alá kerülő tárgy adatait a vágólapra másolja, ha az egér legalább
 * fél másodpercig ugyanazon a tárgyon marad.
 *
 * <p>A hoverelt slotot a vanilla {@code focusedSlot} mező adja, amit a
 * {@code HandledScreen} a kirajzolás elején állít be, ezért a render végén
 * olvassuk. Az időzítést a {@link HoverCopy} végzi.</p>
 */
@Mixin(HandledScreen.class)
public abstract class ContainerHoverMixin {

    @Shadow
    protected Slot focusedSlot;

    //? if >=1.20 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void mvp$copyHoveredItem(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        mvp$updateHoveredItem();
    }
    *///?} else {
    @Inject(method = "render", at = @At("TAIL"))
    private void mvp$copyHoveredItem(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        mvp$updateHoveredItem();
    }
    //?}

    /** Képernyő bezárásakor nullázza a hover-állapotot. */
    @Inject(method = "removed", at = @At("TAIL"))
    private void mvp$resetHoverState(CallbackInfo ci) {
        HoverCopy.reset();
    }

    @Unique
    private void mvp$updateHoveredItem() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        Slot slot = this.focusedSlot;
        HoverCopy.onHovered(client, slot == null ? ItemStack.EMPTY : slot.getStack());
    }
}
