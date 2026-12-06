package me.Gabix.hud;

import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class HudPositionEditorScreen extends Screen {
    private final StorageConfig config;
    private final Screen parent;

    private DragTarget draggingTarget = null;
    private int draggedSlotIndex = -1;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    private static final int SNAP_THRESHOLD = 5;

    private enum DragTarget {
        MANA, DAMAGE, SLOT, FPS, CPS, OFFHAND, ARROW, TOTEM, LIDERC
    }

    private static class BoxBounds {
        int x, y, w, h;
        DragTarget target;
        int slotIndex;

        BoxBounds(int x, int y, int w, int h, DragTarget target, int slotIndex) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.target = target;
            this.slotIndex = slotIndex;
        }
    }

    public HudPositionEditorScreen(StorageConfig config, Screen parent) {
        super(Text.literal(me.Gabix.core.Translation.tr("HUD Szerkesztő")));
        this.config = config;
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(me.Gabix.core.Translation.tr("Kész & Mentés")), button -> {
            StorageConfigSaver.saveNow(this.config);
            if (this.client != null) {
                this.client.setScreen(this.parent);
            }
        }).dimensions(this.width / 2 - 75, this.height - 28, 150, 20).build());
    }

    @Override
    public void close() {
        StorageConfigSaver.saveNow(this.config);
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int manaW = (int) (80 * config.manaScale);
            int manaH = (int) (16 * config.manaScale);
            if (isHovered(config.manaX, config.manaY, manaW, manaH, mouseX, mouseY)) {
                draggingTarget = DragTarget.MANA;
                dragOffsetX = (int) mouseX - config.manaX;
                dragOffsetY = (int) mouseY - config.manaY;
                return true;
            }

            int dmgW = (int) (80 * config.damageScale);
            int dmgH = (int) (16 * config.damageScale);
            if (isHovered(config.damageX, config.damageY, dmgW, dmgH, mouseX, mouseY)) {
                draggingTarget = DragTarget.DAMAGE;
                dragOffsetX = (int) mouseX - config.damageX;
                dragOffsetY = (int) mouseY - config.damageY;
                return true;
            }

            int fpsW = (int) (60 * config.fpsScale);
            int fpsH = (int) (16 * config.fpsScale);
            if (isHovered(config.fpsX, config.fpsY, fpsW, fpsH, mouseX, mouseY)) {
                draggingTarget = DragTarget.FPS;
                dragOffsetX = (int) mouseX - config.fpsX;
                dragOffsetY = (int) mouseY - config.fpsY;
                return true;
            }

            int cpsW = (int) (80 * config.cpsScale);
            int cpsH = (int) (16 * config.cpsScale);
            if (isHovered(config.cpsX, config.cpsY, cpsW, cpsH, mouseX, mouseY)) {
                draggingTarget = DragTarget.CPS;
                dragOffsetX = (int) mouseX - config.cpsX;
                dragOffsetY = (int) mouseY - config.cpsY;
                return true;
            }

            int offhandW = (int) (18 * config.offhandScale);
            int offhandH = (int) (18 * config.offhandScale);
            if (isHovered(config.offhandX, config.offhandY, offhandW, offhandH, mouseX, mouseY)) {
                draggingTarget = DragTarget.OFFHAND;
                draggedSlotIndex = -1;
                dragOffsetX = (int) mouseX - config.offhandX;
                dragOffsetY = (int) mouseY - config.offhandY;
                return true;
            }

            int arrowW = (int) (80 * config.arrowScale);
            int arrowH = (int) (16 * config.arrowScale);
            if (isHovered(config.arrowX, config.arrowY, arrowW, arrowH, mouseX, mouseY)) {
                draggingTarget = DragTarget.ARROW;
                draggedSlotIndex = -1;
                dragOffsetX = (int) mouseX - config.arrowX;
                dragOffsetY = (int) mouseY - config.arrowY;
                return true;
            }

            int totemW = (int) (80 * config.totemScale);
            int totemH = (int) (16 * config.totemScale);
            if (isHovered(config.totemX, config.totemY, totemW, totemH, mouseX, mouseY)) {
                draggingTarget = DragTarget.TOTEM;
                draggedSlotIndex = -1;
                dragOffsetX = (int) mouseX - config.totemX;
                dragOffsetY = (int) mouseY - config.totemY;
                return true;
            }

            int lidercW = (int) (80 * config.lidercTimerScale);
            int lidercH = (int) (16 * config.lidercTimerScale);
            if (isHovered(config.lidercTimerX, config.lidercTimerY, lidercW, lidercH, mouseX, mouseY)) {
                draggingTarget = DragTarget.LIDERC;
                draggedSlotIndex = -1;
                dragOffsetX = (int) mouseX - config.lidercTimerX;
                dragOffsetY = (int) mouseY - config.lidercTimerY;
                return true;
            }

            for (int i = 0; i < 9; i++) {
                int slotW = (int) (18 * config.hudSlotsScale[i]);
                int slotH = (int) (18 * config.hudSlotsScale[i]);
                if (isHovered(config.hudSlotsX[i], config.hudSlotsY[i], slotW, slotH, mouseX, mouseY)) {
                    draggingTarget = DragTarget.SLOT;
                    draggedSlotIndex = i;
                    dragOffsetX = (int) mouseX - config.hudSlotsX[i];
                    dragOffsetY = (int) mouseY - config.hudSlotsY[i];
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingTarget != null) {
            int rawX = (int) mouseX - dragOffsetX;
            int rawY = (int) mouseY - dragOffsetY;

            int targetW = getTargetWidth(draggingTarget, draggedSlotIndex);
            int targetH = getTargetHeight(draggingTarget, draggedSlotIndex);

            int snappedX = applySnapX(rawX, targetW, draggingTarget, draggedSlotIndex);
            int snappedY = applySnapY(rawY, targetH, draggingTarget, draggedSlotIndex);

            snappedX = Math.max(0, Math.min(this.width - targetW, snappedX));
            snappedY = Math.max(0, Math.min(this.height - targetH, snappedY));

            switch (draggingTarget) {
                case MANA -> { config.manaX = snappedX; config.manaY = snappedY; }
                case DAMAGE -> { config.damageX = snappedX; config.damageY = snappedY; }
                case FPS -> { config.fpsX = snappedX; config.fpsY = snappedY; }
                case CPS -> { config.cpsX = snappedX; config.cpsY = snappedY; }
                case OFFHAND -> { config.offhandX = snappedX; config.offhandY = snappedY; }
                case ARROW -> { config.arrowX = snappedX; config.arrowY = snappedY; }
                case TOTEM -> { config.totemX = snappedX; config.totemY = snappedY; }
                case LIDERC -> { config.lidercTimerX = snappedX; config.lidercTimerY = snappedY; }
                case SLOT -> {
                    if (draggedSlotIndex >= 0 && draggedSlotIndex < 9) {
                        config.hudSlotsX[draggedSlotIndex] = snappedX;
                        config.hudSlotsY[draggedSlotIndex] = snappedY;
                    }
                }
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        float delta = amount > 0 ? 0.1f : -0.1f;

        int manaW = (int) (80 * config.manaScale);
        int manaH = (int) (16 * config.manaScale);
        if (isHovered(config.manaX, config.manaY, manaW, manaH, mouseX, mouseY)) {
            config.manaScale = Math.max(0.5f, Math.min(3.0f, config.manaScale + delta));
            return true;
        }

        int dmgW = (int) (80 * config.damageScale);
        int dmgH = (int) (16 * config.damageScale);
        if (isHovered(config.damageX, config.damageY, dmgW, dmgH, mouseX, mouseY)) {
            config.damageScale = Math.max(0.5f, Math.min(3.0f, config.damageScale + delta));
            return true;
        }

        int fpsW = (int) (60 * config.fpsScale);
        int fpsH = (int) (16 * config.fpsScale);
        if (isHovered(config.fpsX, config.fpsY, fpsW, fpsH, mouseX, mouseY)) {
            config.fpsScale = Math.max(0.5f, Math.min(3.0f, config.fpsScale + delta));
            return true;
        }

        int cpsW = (int) (80 * config.cpsScale);
        int cpsH = (int) (16 * config.cpsScale);
        if (isHovered(config.cpsX, config.cpsY, cpsW, cpsH, mouseX, mouseY)) {
            config.cpsScale = Math.max(0.5f, Math.min(3.0f, config.cpsScale + delta));
            return true;
        }

        int offhandW = (int) (18 * config.offhandScale);
        int offhandH = (int) (18 * config.offhandScale);
        if (isHovered(config.offhandX, config.offhandY, offhandW, offhandH, mouseX, mouseY)) {
            config.offhandScale = Math.max(0.5f, Math.min(3.0f, config.offhandScale + delta));
            return true;
        }

        int arrowW = (int) (80 * config.arrowScale);
        int arrowH = (int) (16 * config.arrowScale);
        if (isHovered(config.arrowX, config.arrowY, arrowW, arrowH, mouseX, mouseY)) {
            config.arrowScale = Math.max(0.5f, Math.min(3.0f, config.arrowScale + delta));
            return true;
        }

        int totemW = (int) (80 * config.totemScale);
        int totemH = (int) (16 * config.totemScale);
        if (isHovered(config.totemX, config.totemY, totemW, totemH, mouseX, mouseY)) {
            config.totemScale = Math.max(0.5f, Math.min(3.0f, config.totemScale + delta));
            return true;
        }

        int lidercW = (int) (80 * config.lidercTimerScale);
        int lidercH = (int) (16 * config.lidercTimerScale);
        if (isHovered(config.lidercTimerX, config.lidercTimerY, lidercW, lidercH, mouseX, mouseY)) {
            config.lidercTimerScale = Math.max(0.5f, Math.min(3.0f, config.lidercTimerScale + delta));
            return true;
        }

        for (int i = 0; i < 9; i++) {
            int slotW = (int) (18 * config.hudSlotsScale[i]);
            int slotH = (int) (18 * config.hudSlotsScale[i]);
            if (isHovered(config.hudSlotsX[i], config.hudSlotsY[i], slotW, slotH, mouseX, mouseY)) {
                config.hudSlotsScale[i] = Math.max(0.5f, Math.min(3.0f, config.hudSlotsScale[i] + delta));
                return true;
            }
        }

        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingTarget = null;
        draggedSlotIndex = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    //? if >=1.20 {
    /*@Override
    public void render(DrawContext matrices, int mouseX, int mouseY, float delta) {
    *///?} else {
    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
    //?}
        this.renderBackground(matrices);

        GuiCompat.drawCenteredText(this.textRenderer, matrices, "Húzás = Mozgatás | Görgő = Méretezés | Mágneses igazítás bekapcsolva", this.width / 2, 8, 0xFFFF55);

        int manaW = (int) (80 * config.manaScale);
        int manaH = (int) (16 * config.manaScale);
        renderBox(matrices, config.manaX, config.manaY, manaW, manaH, "§bMana", config.showMana, mouseX, mouseY);

        int dmgW = (int) (80 * config.damageScale);
        int dmgH = (int) (16 * config.damageScale);
        renderBox(matrices, config.damageX, config.damageY, dmgW, dmgH, "§cSebzés", config.showDamage, mouseX, mouseY);

        int fpsW = (int) (60 * config.fpsScale);
        int fpsH = (int) (16 * config.fpsScale);
        renderBox(matrices, config.fpsX, config.fpsY, fpsW, fpsH, "§aFPS", config.showFps, mouseX, mouseY);

        int cpsW = (int) (80 * config.cpsScale);
        int cpsH = (int) (16 * config.cpsScale);
        renderBox(matrices, config.cpsX, config.cpsY, cpsW, cpsH, "§bCPS", config.showCps, mouseX, mouseY);

        int offhandSize = (int) (18 * config.offhandScale);
        renderBox(matrices, config.offhandX, config.offhandY, offhandSize, offhandSize, "§6Offhand", config.offhandSlotEnabled, mouseX, mouseY);

        int arrowW = (int) (80 * config.arrowScale);
        int arrowH = (int) (16 * config.arrowScale);
        renderBox(matrices, config.arrowX, config.arrowY, arrowW, arrowH, "§eNyíl/mp", config.showArrowAps, mouseX, mouseY);

        int totemW = (int) (80 * config.totemScale);
        int totemH = (int) (16 * config.totemScale);
        renderBox(matrices, config.totemX, config.totemY, totemW, totemH, "§dTotem", config.showTotems, mouseX, mouseY);

        int lidercW = (int) (80 * config.lidercTimerScale);
        int lidercH = (int) (16 * config.lidercTimerScale);
        renderBox(matrices, config.lidercTimerX, config.lidercTimerY, lidercW, lidercH, "§dLidérc", config.showLidercTimer, mouseX, mouseY);

        for (int i = 0; i < 9; i++) {
            boolean enabled = config.hudSlotsEnabled[i];
            int slotSize = (int) (18 * config.hudSlotsScale[i]);
            int sx = config.hudSlotsX[i];
            int sy = config.hudSlotsY[i];
            boolean hovered = isHovered(sx, sy, slotSize, slotSize, mouseX, mouseY);

            int bgColor = hovered ? 0xAA00FF00 : (enabled ? 0x8822AA22 : 0x88AA2222);
            GuiCompat.fill(matrices, sx, sy, sx + slotSize, sy + slotSize, bgColor);
            drawCustomBorder(matrices, sx, sy, slotSize, slotSize, hovered ? 0xFF00FF00 : 0xFFFFFFFF);

            String label = String.valueOf(i + 1);
            GuiCompat.drawText(this.textRenderer, matrices, label, sx + slotSize / 2 - 3, sy + slotSize / 2 - 4, 0xFFFFFF);
        }

        super.render(matrices, mouseX, mouseY, delta);
    }

    private int applySnapX(int x, int width, DragTarget currentTarget, int currentSlotIndex) {
        for (BoxBounds b : getAllOtherBoxes(currentTarget, currentSlotIndex)) {
            if (Math.abs(x - b.x) < SNAP_THRESHOLD) return b.x;
            if (Math.abs((x + width) - b.x) < SNAP_THRESHOLD) return b.x - width;
            if (Math.abs(x - (b.x + b.w)) < SNAP_THRESHOLD) return b.x + b.w;
            if (Math.abs((x + width) - (b.x + b.w)) < SNAP_THRESHOLD) return b.x + b.w - width;
        }
        return x;
    }

    private int applySnapY(int y, int height, DragTarget currentTarget, int currentSlotIndex) {
        for (BoxBounds b : getAllOtherBoxes(currentTarget, currentSlotIndex)) {
            if (Math.abs(y - b.y) < SNAP_THRESHOLD) return b.y;
            if (Math.abs((y + height) - b.y) < SNAP_THRESHOLD) return b.y - height;
            if (Math.abs(y - (b.y + b.h)) < SNAP_THRESHOLD) return b.y + b.h;
            if (Math.abs((y + height) - (b.y + b.h)) < SNAP_THRESHOLD) return b.y + b.h - height;
        }
        return y;
    }

    private List<BoxBounds> getAllOtherBoxes(DragTarget ignoreTarget, int ignoreSlotIndex) {
        List<BoxBounds> list = new ArrayList<>();
        if (ignoreTarget != DragTarget.MANA)
            list.add(new BoxBounds(config.manaX, config.manaY, (int)(80 * config.manaScale), (int)(16 * config.manaScale), DragTarget.MANA, -1));
        if (ignoreTarget != DragTarget.DAMAGE)
            list.add(new BoxBounds(config.damageX, config.damageY, (int)(80 * config.damageScale), (int)(16 * config.damageScale), DragTarget.DAMAGE, -1));
        if (ignoreTarget != DragTarget.FPS)
            list.add(new BoxBounds(config.fpsX, config.fpsY, (int)(60 * config.fpsScale), (int)(16 * config.fpsScale), DragTarget.FPS, -1));
        if (ignoreTarget != DragTarget.CPS)
            list.add(new BoxBounds(config.cpsX, config.cpsY, (int)(80 * config.cpsScale), (int)(16 * config.cpsScale), DragTarget.CPS, -1));
        if (ignoreTarget != DragTarget.OFFHAND) {
            int offhandSize = (int)(18 * config.offhandScale);
            list.add(new BoxBounds(config.offhandX, config.offhandY, offhandSize, offhandSize, DragTarget.OFFHAND, -1));
        }
        if (ignoreTarget != DragTarget.ARROW)
            list.add(new BoxBounds(config.arrowX, config.arrowY, (int)(80 * config.arrowScale), (int)(16 * config.arrowScale), DragTarget.ARROW, -1));
        if (ignoreTarget != DragTarget.TOTEM)
            list.add(new BoxBounds(config.totemX, config.totemY, (int)(80 * config.totemScale), (int)(16 * config.totemScale), DragTarget.TOTEM, -1));
        if (ignoreTarget != DragTarget.LIDERC)
            list.add(new BoxBounds(config.lidercTimerX, config.lidercTimerY, (int)(80 * config.lidercTimerScale), (int)(16 * config.lidercTimerScale), DragTarget.LIDERC, -1));

        for (int i = 0; i < 9; i++) {
            if (ignoreTarget == DragTarget.SLOT && ignoreSlotIndex == i) continue;
            int slotSize = (int)(18 * config.hudSlotsScale[i]);
            list.add(new BoxBounds(config.hudSlotsX[i], config.hudSlotsY[i], slotSize, slotSize, DragTarget.SLOT, i));
        }
        return list;
    }

    private int getTargetWidth(DragTarget target, int slotIndex) {
        return switch (target) {
            case MANA -> (int) (80 * config.manaScale);
            case DAMAGE -> (int) (80 * config.damageScale);
            case FPS -> (int) (60 * config.fpsScale);
            case CPS -> (int) (80 * config.cpsScale);
            case ARROW -> (int) (80 * config.arrowScale);
            case TOTEM -> (int) (80 * config.totemScale);
            case OFFHAND -> (int) (18 * config.offhandScale);
            case LIDERC -> (int) (80 * config.lidercTimerScale);
            case SLOT -> (int) (18 * config.hudSlotsScale[slotIndex]);
        };
    }

    private int getTargetHeight(DragTarget target, int slotIndex) {
        return switch (target) {
            case MANA -> (int) (16 * config.manaScale);
            case DAMAGE -> (int) (16 * config.damageScale);
            case FPS -> (int) (16 * config.fpsScale);
            case CPS -> (int) (16 * config.cpsScale);
            case ARROW -> (int) (16 * config.arrowScale);
            case TOTEM -> (int) (16 * config.totemScale);
            case OFFHAND -> (int) (18 * config.offhandScale);
            case LIDERC -> (int) (16 * config.lidercTimerScale);
            case SLOT -> (int) (18 * config.hudSlotsScale[slotIndex]);
        };
    }

    //? if >=1.20 {
    /*private void renderBox(DrawContext matrices, int x, int y, int w, int h, String text, boolean isEnabledInConfig, int mouseX, int mouseY) {
    *///?} else {
    private void renderBox(MatrixStack matrices, int x, int y, int w, int h, String text, boolean isEnabledInConfig, int mouseX, int mouseY) {
    //?}
        boolean hovered = isHovered(x, y, w, h, mouseX, mouseY);
        int bgColor = hovered ? 0xAA00FF00 : (isEnabledInConfig ? 0x77000000 : 0x77AA0000);
        GuiCompat.fill(matrices, x, y, x + w, y + h, bgColor);
        drawCustomBorder(matrices, x, y, w, h, hovered ? 0xFF00FF00 : (isEnabledInConfig ? 0xFFFFFFFF : 0xFFFF5555));
        String fullText = text + (isEnabledInConfig ? "" : " §c(KI)");
        int textX = x + 4;
        int textY = y + h / 2 - 4;
        GuiCompat.drawText(this.textRenderer, matrices, fullText, textX, textY, 0xFFFFFF);
    }

    //? if >=1.20 {
    /*private void drawCustomBorder(DrawContext matrices, int x, int y, int w, int h, int color) {
    *///?} else {
    private void drawCustomBorder(MatrixStack matrices, int x, int y, int w, int h, int color) {
    //?}
        GuiCompat.fill(matrices, x, y, x + w, y + 1, color);
        GuiCompat.fill(matrices, x, y + h - 1, x + w, y + h, color);
        GuiCompat.fill(matrices, x, y, x + 1, y + h, color);
        GuiCompat.fill(matrices, x + w - 1, y, x + w, y + h, color);
    }

    private boolean isHovered(int x, int y, int w, int h, double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }
}