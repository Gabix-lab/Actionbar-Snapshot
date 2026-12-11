package me.Gabix.hud.mixin;

import me.Gabix.developer.DevAccess;
import me.Gabix.developer.MotdClipboard;
import me.Gabix.hud.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerServerListWidget;
import net.minecraft.client.network.ServerInfo;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fejlesztői módban egy kis "MOTD" gombot rajzol a szerverlista minden elemére,
 * ami a szerver MOTD-jét a színezésével együtt a vágólapra másolja.
 *
 * <p>A gomb csak akkor jelenik meg és csak akkor kattintható, ha a
 * developer settings be van kapcsolva ({@link DevAccess#isToolsEnabled()}).</p>
 */
@Mixin(MultiplayerServerListWidget.ServerEntry.class)
public abstract class ServerEntryMixin {

    @Unique
    private static final int MVP_BUTTON_WIDTH = 34;
    @Unique
    private static final int MVP_BUTTON_HEIGHT = 11;
    @Unique
    private static final long MVP_COPY_FEEDBACK_MS = 1500L;

    @Unique
    private static long mvp$copiedAt;
    @Unique
    private static String mvp$copiedAddress = "";

    @Unique
    private int mvp$buttonX;
    @Unique
    private int mvp$buttonY;
    @Unique
    private boolean mvp$buttonVisible;

    @Shadow
    public abstract ServerInfo getServer();

    //? if >=1.20 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void mvp$drawCopyButton(DrawContext context, int index, int y, int x, int entryWidth, int entryHeight,
                                    int mouseX, int mouseY, boolean hovered, float tickDelta, CallbackInfo ci) {
        if (!mvp$updateButton(x, y, entryWidth, entryHeight)) return;

        boolean isHovered = mvp$isHovering(mouseX, mouseY);
        boolean isCopied = mvp$isCopied(getServer());
        GuiCompat.fill(context, mvp$buttonX - 1, mvp$buttonY - 1,
                mvp$buttonX + MVP_BUTTON_WIDTH + 1, mvp$buttonY + MVP_BUTTON_HEIGHT + 1,
                mvp$borderColor(isHovered, isCopied));
        GuiCompat.fill(context, mvp$buttonX, mvp$buttonY,
                mvp$buttonX + MVP_BUTTON_WIDTH, mvp$buttonY + MVP_BUTTON_HEIGHT,
                mvp$backgroundColor(isHovered, isCopied));
        GuiCompat.drawCenteredText(MinecraftClient.getInstance().textRenderer, context,
                isCopied ? "✓" : "MOTD",
                mvp$buttonX + MVP_BUTTON_WIDTH / 2, mvp$buttonY + 2, 0xFFFFFFFF);
    }
    *///?} else {
    @Inject(method = "render", at = @At("TAIL"))
    private void mvp$drawCopyButton(MatrixStack matrices, int index, int y, int x, int entryWidth, int entryHeight,
                                    int mouseX, int mouseY, boolean hovered, float tickDelta, CallbackInfo ci) {
        if (!mvp$updateButton(x, y, entryWidth, entryHeight)) return;

        boolean isHovered = mvp$isHovering(mouseX, mouseY);
        boolean isCopied = mvp$isCopied(getServer());
        GuiCompat.fill(matrices, mvp$buttonX - 1, mvp$buttonY - 1,
                mvp$buttonX + MVP_BUTTON_WIDTH + 1, mvp$buttonY + MVP_BUTTON_HEIGHT + 1,
                mvp$borderColor(isHovered, isCopied));
        GuiCompat.fill(matrices, mvp$buttonX, mvp$buttonY,
                mvp$buttonX + MVP_BUTTON_WIDTH, mvp$buttonY + MVP_BUTTON_HEIGHT,
                mvp$backgroundColor(isHovered, isCopied));
        GuiCompat.drawCenteredText(MinecraftClient.getInstance().textRenderer, matrices,
                isCopied ? "✓" : "MOTD",
                mvp$buttonX + MVP_BUTTON_WIDTH / 2, mvp$buttonY + 2, 0xFFFFFFFF);
    }
    //?}

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void mvp$copyMotdOnClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (!DevAccess.isToolsEnabled() || !mvp$buttonVisible || button != 0) return;
        if (!mvp$isHovering(mouseX, mouseY)) return;

        ServerInfo server = getServer();
        if (server == null) return;

        MotdClipboard.copy(MinecraftClient.getInstance(), server);
        mvp$copiedAt = System.currentTimeMillis();
        mvp$copiedAddress = server.address;
        cir.setReturnValue(true);
    }

    /** Frissíti a gomb helyét; hamis, ha a gomb nem látható. */
    @Unique
    private boolean mvp$updateButton(int x, int y, int entryWidth, int entryHeight) {
        mvp$buttonVisible = false;
        if (!DevAccess.isToolsEnabled() || getServer() == null) return false;

        mvp$buttonX = x + entryWidth - MVP_BUTTON_WIDTH - 4;
        mvp$buttonY = y + entryHeight - MVP_BUTTON_HEIGHT - 2;
        mvp$buttonVisible = true;
        return true;
    }

    @Unique
    private boolean mvp$isHovering(double mouseX, double mouseY) {
        return mouseX >= mvp$buttonX && mouseX < mvp$buttonX + MVP_BUTTON_WIDTH
                && mouseY >= mvp$buttonY && mouseY < mvp$buttonY + MVP_BUTTON_HEIGHT;
    }

    @Unique
    private boolean mvp$isCopied(ServerInfo server) {
        return server != null
                && System.currentTimeMillis() - mvp$copiedAt < MVP_COPY_FEEDBACK_MS
                && mvp$copiedAddress.equals(server.address);
    }

    @Unique
    private static int mvp$backgroundColor(boolean hovered, boolean copied) {
        if (copied) return 0xE01E5F2A;
        return hovered ? 0xE02B2B2B : 0xB0101010;
    }

    @Unique
    private static int mvp$borderColor(boolean hovered, boolean copied) {
        if (copied) return 0xFF7CFC8A;
        return hovered ? 0xFFFFFFFF : 0x66FFFFFF;
    }
}
