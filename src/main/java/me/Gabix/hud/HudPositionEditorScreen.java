package me.Gabix.hud;

import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import me.Gabix.core.Translation;
import me.Gabix.ui.ThemeScreen;
import me.Gabix.ui.UiButton;
import me.Gabix.ui.UiDraw;
import me.Gabix.ui.UiFont;
import me.Gabix.ui.UiTheme;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Free placement of the HUD elements: drag to move, scroll to resize, arrow
 * keys to nudge.
 *
 * <p>The elements are drawn at their live HUD coordinates and with their real
 * in-game plate sizes, so what is on this screen is exactly where and how big
 * the element will appear in game. The chrome is a single floating dock at the
 * bottom: the top edge of the screen - where most elements start by default -
 * stays completely clear, so nothing hangs under a title bar.</p>
 *
 * <p>Clicking an element selects it. The dock then names it with its position
 * and size, and the element gets an accent outline with corner handles. While
 * dragging, both axes snap to the screen edges, the screen centre and every
 * other element; the snapped axis gets a thin accent guide line.</p>
 */
public class HudPositionEditorScreen extends Screen {
    private final StorageConfig config;
    private final Screen parent;

    private DragTarget draggingTarget = null;
    private int draggedSlotIndex = -1;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    private DragTarget selectedTarget = null;
    private int selectedSlotIndex = -1;

    /** Screen coordinate of the snapped edge while dragging, or -1. */
    private int guideX = -1;
    private int guideY = -1;

    private static final int SNAP_THRESHOLD = 5;
    private static final int DOCK_MARGIN = 8;
    private static final int DOCK_H = 52;
    private static final float MIN_SCALE = 0.5f;
    private static final float MAX_SCALE = 3.0f;

    /** Dock geometry, computed in {@link #init()} and shared with the mouse code. */
    private int dockX = 0;
    private int dockY = 0;
    private int dockW = 0;
    private int buttonsLeft = 0;

    /** True while the dock is folded to a small bottom-centre handle. */
    private boolean dockMinimized = false;
    /** True when the fold was automatic, so it can reopen on its own. */
    private boolean dockAutoCollapsed = false;
    private UiButton dockToggle;
    private final List<UiButton> dockActions = new ArrayList<>();

    /** Section tints, used for the stripe and the border of each element. */
    private static final int TINT_FPS = 0xFF59D96B;
    private static final int TINT_CPS = 0xFF4DA3FF;
    private static final int TINT_OFFHAND = 0xFFFFC24B;
    private static final int TINT_ARROW = 0xFF2BD9C4;
    private static final int TINT_TOTEM = 0xFFFF5C7A;
    private static final int TINT_LIDERC = 0xFF9B8CFF;
    private static final int TINT_MANA = 0xFF3FD4FF;
    private static final int TINT_DAMAGE = 0xFFFF6B5C;
    private static final int TINT_SLOT = UiTheme.DEFAULT_ACCENT;

    private enum DragTarget {
        SLOT, FPS, CPS, OFFHAND, ARROW, TOTEM, LIDERC, MANA, DAMAGE
    }

    private static class BoxBounds {
        final int x, y, w, h;

        BoxBounds(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    public HudPositionEditorScreen(StorageConfig config, Screen parent) {
        super(Text.literal(Translation.tr("HUD Szerkesztő")));
        this.config = config;
        this.parent = parent;
    }

    @Override
    protected void init() {
        // Coming back from the theme screen calls init again on this instance.
        this.clearChildren();

        this.dockX = DOCK_MARGIN;
        this.dockW = Math.max(160, width - DOCK_MARGIN * 2);
        this.dockY = height - DOCK_H - DOCK_MARGIN;

        int rowY = dockY + 25;
        int doneW = clamp(width / 5, 78, 112);
        int themeW = clamp(width / 6, 66, 96);
        int resetW = clamp(width / 6, 68, 100);
        int gap = 6;
        int doneX = dockX + dockW - 12 - doneW;
        int themeX = doneX - gap - themeW;
        int resetX = themeX - gap - resetW;
        this.buttonsLeft = resetX;

        dockActions.clear();
        UiButton doneBtn = UiButton.of(doneX, rowY, doneW, 20,
                Translation.tr("Kész & Mentés"), this::finish).primary(true);
        UiButton resetBtn = UiButton.of(resetX, rowY, resetW, 20,
                Translation.tr("Alaphelyzet"), this::resetLayout);
        UiButton themeBtn = UiButton.of(themeX, rowY, themeW, 20,
                Translation.tr("Megjelenés"), () -> {
                    if (client != null) client.setScreen(new ThemeScreen(config, this));
                });
        addDrawableChild(doneBtn);
        addDrawableChild(resetBtn);
        addDrawableChild(themeBtn);
        dockActions.add(doneBtn);
        dockActions.add(resetBtn);
        dockActions.add(themeBtn);

        dockToggle = UiButton.of(0, 0, 18, 18, "▼", this::toggleDock);
        addDrawableChild(dockToggle);

        // Keep everything reachable: an old layout (or a resized window) may
        // have left an element under the dock or past the edge.
        clampAllIntoCanvas();
        updateDockFold();
        applyDockState();
    }

    /** Folds or unfolds the dock with the small handle in its corner. */
    private void toggleDock() {
        dockMinimized = !dockMinimized;
        dockAutoCollapsed = false;
        applyDockState();
    }

    /**
     * Places the dock controls: the full bottom bar while open, or the single
     * bottom-centre handle while folded. The fold button always stays on top.
     */
    private void applyDockState() {
        if (dockToggle == null) return;
        for (UiButton b : dockActions) b.visible = !dockMinimized;
        if (dockMinimized) {
            String label = "▲ " + Translation.tr("HUD Szerkesztő");
            int w = Math.min(width - 16,
                    Math.max(72, UiFont.width(this.textRenderer, label) + 22));
            dockToggle.setWidth(w);
            dockToggle.setX((width - w) / 2);
            dockToggle.setY(height - 18 - 2);
            dockToggle.label(label);
        } else {
            dockToggle.setWidth(18);
            dockToggle.setX(dockX + dockW - 12 - 18);
            dockToggle.setY(dockY + 4);
            dockToggle.label("▼");
        }
        dockToggle.visible = true;
        dockToggle.active = true;
    }

    /** True when any element's plate intersects the open dock bar. */
    private boolean anyElementOverlapsDock() {
        int left = dockX, right = dockX + dockW;
        int top = dockY, bottom = dockY + DOCK_H;
        for (DragTarget t : new DragTarget[]{DragTarget.FPS, DragTarget.CPS, DragTarget.OFFHAND,
                DragTarget.ARROW, DragTarget.TOTEM, DragTarget.LIDERC,
                DragTarget.MANA, DragTarget.DAMAGE}) {
            if (overlapsDock(xOf(t, -1), yOf(t, -1), wOf(t, -1), hOf(t, -1),
                    left, top, right, bottom)) return true;
        }
        for (int i = 0; i < 9; i++) {
            if (overlapsDock(xOf(DragTarget.SLOT, i), yOf(DragTarget.SLOT, i),
                    wOf(DragTarget.SLOT, i), hOf(DragTarget.SLOT, i),
                    left, top, right, bottom)) return true;
        }
        return false;
    }

    private static boolean overlapsDock(int x, int y, int w, int h,
                                        int left, int top, int right, int bottom) {
        return x < right && x + w > left && y < bottom && y + h > top;
    }

    /**
     * Folds the dock as soon as an element enters its band, so the bottom
     * corners stay usable; an auto-folded dock reopens when the way is clear.
     */
    private void updateDockFold() {
        boolean overlap = anyElementOverlapsDock();
        if (!dockMinimized && overlap) {
            dockMinimized = true;
            dockAutoCollapsed = true;
            applyDockState();
        } else if (dockMinimized && dockAutoCollapsed && !overlap) {
            dockMinimized = false;
            dockAutoCollapsed = false;
            applyDockState();
        }
    }

    private void finish() {
        StorageConfigSaver.saveNow(this.config);
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    /**
     * Puts every box back to its default position and size.
     *
     * <p>Only the geometry is restored: whether an element is switched on at all
     * belongs to the config list, and clearing it from here would quietly change
     * what the player sees in game. The default instance is read-only, so the
     * values are copied out of it.</p>
     */
    private void resetLayout() {
        for (DragTarget t : new DragTarget[]{DragTarget.FPS, DragTarget.CPS, DragTarget.OFFHAND,
                DragTarget.ARROW, DragTarget.TOTEM, DragTarget.LIDERC,
                DragTarget.MANA, DragTarget.DAMAGE}) {
            resetElement(t, -1);
        }
        for (int i = 0; i < 9; i++) resetElement(DragTarget.SLOT, i);
        updateDockFold();
    }

    /** Restores one element's position and size; the enabled flags stay. */
    private void resetElement(DragTarget target, int slot) {
        StorageConfig d = StorageConfig.defaults();
        switch (target) {
            case FPS -> {
                config.fpsX = d.fpsX; config.fpsY = d.fpsY; config.fpsScale = d.fpsScale;
            }
            case CPS -> {
                config.cpsX = d.cpsX; config.cpsY = d.cpsY; config.cpsScale = d.cpsScale;
            }
            case OFFHAND -> {
                config.offhandX = d.offhandX; config.offhandY = d.offhandY;
                config.offhandScale = d.offhandScale;
            }
            case ARROW -> {
                config.arrowX = d.arrowX; config.arrowY = d.arrowY; config.arrowScale = d.arrowScale;
            }
            case TOTEM -> {
                config.totemX = d.totemX; config.totemY = d.totemY; config.totemScale = d.totemScale;
            }
            case LIDERC -> {
                config.lidercTimerX = d.lidercTimerX;
                config.lidercTimerY = d.lidercTimerY;
                config.lidercTimerScale = d.lidercTimerScale;
            }
            case MANA -> {
                config.manaX = d.manaX; config.manaY = d.manaY; config.manaScale = d.manaScale;
            }
            case DAMAGE -> {
                config.damageX = d.damageX; config.damageY = d.damageY;
                config.damageScale = d.damageScale;
            }
            case SLOT -> {
                if (slot >= 0 && slot < 9) {
                    config.hudSlotsX[slot] = d.hudSlotsX[slot];
                    config.hudSlotsY[slot] = d.hudSlotsY[slot];
                    config.hudSlotsScale[slot] = d.hudSlotsScale[slot];
                }
            }
        }
    }

    @Override
    public void close() {
        finish();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Buttons first: a click on the dock must never be swallowed by an
        // element sitting behind it.
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        // Clicks on the open dock's plate must not reach a hidden element.
        if (button == 0 && !dockMinimized
                && mouseX >= dockX && mouseX < dockX + dockW
                && mouseY >= dockY && mouseY < dockY + DOCK_H) {
            return true;
        }

        if (button == 0) {
            int[] slot = {-1};
            DragTarget hit = hitTest(mouseX, mouseY, slot);
            if (hit == null) {
                selectedTarget = null;
                selectedSlotIndex = -1;
                return false;
            }
            selectedTarget = hit;
            selectedSlotIndex = hit == DragTarget.SLOT ? slot[0] : -1;
            draggingTarget = hit;
            draggedSlotIndex = selectedSlotIndex;
            dragOffsetX = (int) mouseX - xOf(hit, selectedSlotIndex);
            dragOffsetY = (int) mouseY - yOf(hit, selectedSlotIndex);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingTarget != null) {
            int targetW = wOf(draggingTarget, draggedSlotIndex);
            int targetH = hOf(draggingTarget, draggedSlotIndex);
            int rawX = (int) Math.round(mouseX) - dragOffsetX;
            int rawY = (int) Math.round(mouseY) - dragOffsetY;

            int[] gx = {-1};
            int[] gy = {-1};
            int snappedX = snapX(rawX, targetW, draggingTarget, draggedSlotIndex, gx);
            int snappedY = snapY(rawY, targetH, draggingTarget, draggedSlotIndex, gy);

            int finalX = clamp(snappedX, 0, Math.max(0, width - targetW));
            int finalY = clamp(snappedY, 0, Math.max(0, canvasBottom() - targetH));

            // A guide line is only drawn on the axis that actually snapped,
            // otherwise every drag would light up both axes.
            guideX = snappedX != rawX && finalX == snappedX ? gx[0] : -1;
            guideY = snappedY != rawY && finalY == snappedY ? gy[0] : -1;

            setX(draggingTarget, draggedSlotIndex, finalX);
            setY(draggingTarget, draggedSlotIndex, finalY);
            updateDockFold();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int[] slot = {-1};
        DragTarget hit = hitTest(mouseX, mouseY, slot);
        if (hit != null) {
            int s = hit == DragTarget.SLOT ? slot[0] : -1;
            float oldScale = scaleOf(hit, s);
            float next = clampScale(oldScale + (amount > 0 ? 0.1f : -0.1f));
            if (next != oldScale) {
                setScale(hit, s, next);
                keepInside(hit, s);
                updateDockFold();
            }
            selectedTarget = hit;
            selectedSlotIndex = s;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingTarget = null;
        draggedSlotIndex = -1;
        guideX = -1;
        guideY = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (selectedTarget != null) {
            int step = hasShiftDown() ? 5 : 1;
            int dx = 0;
            int dy = 0;
            if (keyCode == GLFW.GLFW_KEY_LEFT) dx = -step;
            else if (keyCode == GLFW.GLFW_KEY_RIGHT) dx = step;
            else if (keyCode == GLFW.GLFW_KEY_UP) dy = -step;
            else if (keyCode == GLFW.GLFW_KEY_DOWN) dy = step;

            if (dx != 0 || dy != 0) {
                setX(selectedTarget, selectedSlotIndex, xOf(selectedTarget, selectedSlotIndex) + dx);
                setY(selectedTarget, selectedSlotIndex, yOf(selectedTarget, selectedSlotIndex) + dy);
                keepInside(selectedTarget, selectedSlotIndex);
                updateDockFold();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_R) {
                resetElement(selectedTarget, selectedSlotIndex);
                updateDockFold();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    //? if >=1.20 {
    /*@Override
    public void renderBackground(DrawContext m) {
        // Painted from render(); nothing to draw here.
    }

    @Override
    public void render(DrawContext m, int mouseX, int mouseY, float delta) {
    *///?} else {
    @Override
    public void renderBackground(MatrixStack m) {
        // Painted from render(); nothing to draw here.
    }

    @Override
    public void render(MatrixStack m, int mouseX, int mouseY, float delta) {
    //?}
        // The backdrop is painted here instead of in renderBackground: on 1.20
        // the game calls renderBackground before this method, and the chrome
        // must land after the scrim in the same order on both versions.
        UiDraw.gradient(m, 0, 0, width, height, 0x990A0C12, 0xB8000000);

        drawStage(m, mouseX, mouseY);
        drawDock(m);
        // On 1.20 the fills and texts above are buffered; submit them before the
        // widgets run so the buttons land on top of the dock card.
        GuiCompat.flush(m);

        super.render(m, mouseX, mouseY, delta);
        GuiCompat.flush(m);
    }

    /** Grid, element previews, selection outlines and snap guides. */
    //? if >=1.20 {
    /*private void drawStage(DrawContext m, int mouseX, int mouseY) {
    *///?} else {
    private void drawStage(MatrixStack m, int mouseX, int mouseY) {
    //?}
        int canvasBottom = canvasBottom();

        // Subtle grid so positions can be read at a glance; the centre lines
        // mark the middle of the in-game HUD coordinate space.
        for (int gx = 20; gx < width; gx += 20) {
            if (gx == width / 2) continue;
            GuiCompat.fill(m, gx, 0, gx + 1, canvasBottom, 0x0DFFFFFF);
        }
        for (int gy = 20; gy < canvasBottom; gy += 20) {
            if (gy == height / 2) continue;
            GuiCompat.fill(m, 0, gy, width, gy + 1, 0x0DFFFFFF);
        }
        if (width / 2 > 0 && width / 2 < width) {
            GuiCompat.fill(m, width / 2, 0, width / 2 + 1, canvasBottom, 0x1AFFFFFF);
        }
        if (height / 2 > 0 && height / 2 < canvasBottom) {
            GuiCompat.fill(m, 0, height / 2, width, height / 2 + 1, 0x1AFFFFFF);
        }

        int[] hoverSlot = {-1};
        DragTarget hovered = hitTest(mouseX, mouseY, hoverSlot);
        int hoveredSlot = hoverSlot[0];

        // Same z-order as the HUD: stat panels first, then the slots, then the
        // offhand; the hit test walks the opposite order.
        renderElement(m, DragTarget.FPS, -1, hovered == DragTarget.FPS);
        renderElement(m, DragTarget.CPS, -1, hovered == DragTarget.CPS);
        renderElement(m, DragTarget.ARROW, -1, hovered == DragTarget.ARROW);
        renderElement(m, DragTarget.TOTEM, -1, hovered == DragTarget.TOTEM);
        renderElement(m, DragTarget.LIDERC, -1, hovered == DragTarget.LIDERC);
        renderElement(m, DragTarget.MANA, -1, hovered == DragTarget.MANA);
        renderElement(m, DragTarget.DAMAGE, -1, hovered == DragTarget.DAMAGE);
        for (int i = 0; i < 9; i++) {
            renderElement(m, DragTarget.SLOT, i,
                    hovered == DragTarget.SLOT && hoveredSlot == i);
        }
        renderElement(m, DragTarget.OFFHAND, -1, hovered == DragTarget.OFFHAND);

        if (guideX >= 0) {
            int gx = clamp(guideX, 0, Math.max(0, width - 1));
            GuiCompat.fill(m, gx, 0, gx + 1, height, UiTheme.accentAlpha(0x99));
        }
        if (guideY >= 0) {
            int gy = clamp(guideY, 0, Math.max(0, height - 1));
            GuiCompat.fill(m, 0, gy, width, gy + 1, UiTheme.accentAlpha(0x99));
        }
    }

    /**
     * One element at its live HUD position, with the same plate size it will
     * have in game. The border, stripe, selection outline and handles are
     * editor chrome drawn inside or over the plate, never around it, so the
     * hit area and the visible box stay identical.
     */
    //? if >=1.20 {
    /*private void renderElement(DrawContext m, DragTarget target, int slot, boolean hovered) {
    *///?} else {
    private void renderElement(MatrixStack m, DragTarget target, int slot, boolean hovered) {
    //?}
        boolean enabled = enabledOf(target, slot);
        boolean selected = isSelected(target, slot);
        int tint = tintOf(target);
        int x = xOf(target, slot);
        int y = yOf(target, slot);
        int w = wOf(target, slot);
        int h = hOf(target, slot);

        // Real in-game plate colour, so the preview doubles as a size check.
        GuiCompat.fill(m, x, y, x + w, y + h, enabled ? 0x80000000 : 0x44000000);

        int border = enabled
                ? UiTheme.withAlpha(tint & 0xFFFFFF, hovered ? 0xE6 : 0x80)
                : 0x664A5364;
        GuiCompat.fill(m, x, y, x + w, y + 1, border);
        GuiCompat.fill(m, x, y + h - 1, x + w, y + h, border);
        GuiCompat.fill(m, x, y, x + 1, y + h, border);
        GuiCompat.fill(m, x + w - 1, y, x + w, y + h, border);

        int stripe = enabled ? UiTheme.withAlpha(tint & 0xFFFFFF, 0xE0) : 0x804A5364;
        GuiCompat.fill(m, x, y, x + 2, y + h, stripe);

        float scale = scaleOf(target, slot);
        float cx = x + w / 2.0f;
        float cy = y + h / 2.0f;
        if (target == DragTarget.SLOT) {
            drawPreviewText(m, String.valueOf(slot + 1), cx, cy,
                    enabled ? 0xFFFFFFFF : UiTheme.textMuted(), scale);
        } else if (target == DragTarget.OFFHAND) {
            if (Math.min(w, h) >= 14) {
                drawPreviewText(m, "OH", cx, cy,
                        enabled ? 0xFFFFFFFF : UiTheme.textMuted(), scale);
            }
        } else {
            String sample = enabled ? sampleText(target) : plainSample(target);
            drawPreviewText(m, sample, cx, cy,
                    enabled ? 0xFFFFFF : UiTheme.textMuted(), scale);
        }

        if (selected) {
            // Inside outline and corner handles: an element at 0,0 still shows
            // its full selection instead of being clipped by the screen edge.
            int accent = UiTheme.accent();
            GuiCompat.fill(m, x, y, x + w, y + 1, accent);
            GuiCompat.fill(m, x, y + h - 1, x + w, y + h, accent);
            GuiCompat.fill(m, x, y, x + 1, y + h, accent);
            GuiCompat.fill(m, x + w - 1, y, x + w, y + h, accent);
            int hs = Math.min(3, Math.min(w, h) / 2);
            GuiCompat.fill(m, x, y, x + hs, y + hs, accent);
            GuiCompat.fill(m, x + w - hs, y, x + w, y + hs, accent);
            GuiCompat.fill(m, x, y + h - hs, x + hs, y + h, accent);
            GuiCompat.fill(m, x + w - hs, y + h - hs, x + w, y + h, accent);
        } else if (hovered) {
            int accent = UiTheme.accentAlpha(0xB0);
            GuiCompat.fill(m, x, y, x + w, y + 1, accent);
            GuiCompat.fill(m, x, y + h - 1, x + w, y + h, accent);
            GuiCompat.fill(m, x, y, x + 1, y + h, accent);
            GuiCompat.fill(m, x + w - 1, y, x + w, y + h, accent);
        }
    }

    /** Scaled, centred preview text in the same size the HUD will use. */
    //? if >=1.20 {
    /*private void drawPreviewText(DrawContext m, String text, float cx, float cy, int color, float scale) {
    *///?} else {
    private void drawPreviewText(MatrixStack m, String text, float cx, float cy, int color, float scale) {
    //?}
        GuiCompat.drawCenteredFlat(this.textRenderer, m, Text.literal(text), cx, cy, color, scale);
    }

    /**
     * The floating bottom dock: title, hint, snap state and the selected
     * element's readout on the top row, the three actions on the bottom row.
     * Keeping the chrome here leaves the whole top edge of the screen free.
     */
    //? if >=1.20 {
    /*private void drawDock(DrawContext m) {
    *///?} else {
    private void drawDock(MatrixStack m) {
    //?}
        if (dockMinimized) return;
        UiDraw.shadow(m, dockX, dockY, dockW, DOCK_H, UiTheme.RADIUS_WINDOW, 3);
        UiDraw.panel(m, dockX, dockY, dockW, DOCK_H, UiTheme.RADIUS_WINDOW,
                UiTheme.withAlpha(UiTheme.window(), 0xF4));
        // The same accent wash as the settings hero card, so the two screens
        // read as one family.
        UiDraw.hgradientRounded(m, dockX, dockY, Math.min(200, dockW), DOCK_H,
                UiTheme.RADIUS_WINDOW, UiTheme.accentSoft(0x24), UiTheme.accentSoft(0));
        UiDraw.outline(m, dockX, dockY, dockW, DOCK_H, UiTheme.RADIUS_WINDOW,
                UiTheme.panelBorder());
        GuiCompat.fill(m, dockX + UiTheme.RADIUS_WINDOW, dockY,
                dockX + dockW - UiTheme.RADIUS_WINDOW, dockY + 1, UiTheme.accentAlpha(0xCC));

        int titleY = dockY + 9;
        UiDraw.panel(m, dockX + 12, titleY, 3, 10, 1, UiTheme.accent());
        String title = Translation.tr("HUD Szerkesztő");
        GuiCompat.drawText(this.textRenderer, m, Text.literal(title),
                dockX + 19, titleY, UiTheme.textPrimary());
        int titleEnd = dockX + 19 + UiFont.width(this.textRenderer, title) + 12;

        String status = Translation.tr("Mágneses igazítás: 5 px");
        int statusW = UiFont.width(this.textRenderer, status);
        // Leave room for the fold button in the top-right corner.
        int statusRight = dockX + dockW - 12 - 18 - 6;
        int statusX = statusRight - statusW;
        boolean showStatus = statusX >= titleEnd;
        if (showStatus) {
            GuiCompat.drawText(this.textRenderer, m, Text.literal(status),
                    statusX, titleY, UiTheme.textMuted());
        }

        boolean hasSelection = selectedTarget != null;
        String hint = Translation.tr(hasSelection
                ? "Nyilak: mozgatás · Görgő: méret · R: alaphelyzet"
                : "Húzás: mozgatás · Görgő: méret");
        int hintW = UiFont.width(this.textRenderer, hint);
        int hintLimit = (showStatus ? statusX : statusRight) - 10;
        if (titleEnd + hintW <= hintLimit) {
            GuiCompat.drawText(this.textRenderer, m, Text.literal(hint),
                    titleEnd, titleY, UiTheme.textMuted());
        }

        int infoY = dockY + 31;
        int infoX = dockX + 12;
        int infoLimit = buttonsLeft - 10;
        if (hasSelection) {
            String name = elementName(selectedTarget, selectedSlotIndex);
            String rest = "  ·  X " + xOf(selectedTarget, selectedSlotIndex)
                    + "  ·  Y " + yOf(selectedTarget, selectedSlotIndex)
                    + "  ·  " + percent(scaleOf(selectedTarget, selectedSlotIndex));
            if (!enabledOf(selectedTarget, selectedSlotIndex)) {
                rest += "  ·  " + Translation.tr("Kikapcsolva");
            }
            int nameW = UiFont.width(this.textRenderer, name);
            int restW = UiFont.width(this.textRenderer, rest);
            if (infoX + nameW + restW <= infoLimit) {
                GuiCompat.drawText(this.textRenderer, m, Text.literal(name),
                        infoX, infoY, UiTheme.accent());
                GuiCompat.drawText(this.textRenderer, m, Text.literal(rest),
                        infoX + nameW, infoY, UiTheme.textSecondary());
            } else if (infoX + nameW <= infoLimit) {
                GuiCompat.drawText(this.textRenderer, m, Text.literal(name),
                        infoX, infoY, UiTheme.accent());
            }
        } else {
            String empty = Translation.tr("Kattints egy elemre a kijelöléshez");
            if (infoX + UiFont.width(this.textRenderer, empty) <= infoLimit) {
                GuiCompat.drawText(this.textRenderer, m, Text.literal(empty),
                        infoX, infoY, UiTheme.textMuted());
            }
        }
    }

    // ------------------------------------------------------------------
    // Element geometry
    // ------------------------------------------------------------------

    /**
     * Bottom of the canvas: the whole screen. The dock floats over it and
     * folds away whenever an element enters its band, so elements can also
     * live in the bottom corners.
     */
    private int canvasBottom() {
        return height;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clampScale(float value) {
        float clamped = Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
        return Math.round(clamped * 10f) / 10f;
    }

    private int baseW(DragTarget t) {
        return switch (t) {
            case FPS -> 60;
            case CPS, ARROW, TOTEM, LIDERC, MANA, DAMAGE -> 80;
            case OFFHAND, SLOT -> 18;
        };
    }

    private int baseH(DragTarget t) {
        return switch (t) {
            case OFFHAND, SLOT -> 18;
            default -> 16;
        };
    }

    /**
     * Unscaled plate width of a stat box: the renderer widens the base width
     * when the text would not fit with its 8 px padding on both sides.
     */
    private int panelW(DragTarget t) {
        int w = baseW(t);
        if (t == DragTarget.SLOT || t == DragTarget.OFFHAND) return w;
        int textW = this.textRenderer.getWidth(sampleText(t));
        return Math.max(w, textW + 16);
    }

    private int wOf(DragTarget t, int slot) {
        return Math.round(panelW(t) * scaleOf(t, slot));
    }

    private int hOf(DragTarget t, int slot) {
        return Math.round(baseH(t) * scaleOf(t, slot));
    }

    /** Example text matching what the HUD renders for that element. */
    private static String sampleText(DragTarget t) {
        return switch (t) {
            case FPS -> "120 FPS";
            case CPS -> "12 | 4 CPS";
            case ARROW -> Translation.tr("§e12 §fNyíl/mp");
            case TOTEM -> Translation.tr("§d3 §fTotem");
            case LIDERC -> Translation.tr("§dLidérc: §e12.3s");
            case MANA -> Translation.tr("§bMana: 120");
            case DAMAGE -> Translation.tr("§fSebzés: §a150 §7/ §e500");
            default -> "";
        };
    }

    /** Same sample without the colour codes, for dimmed disabled previews. */
    private static String plainSample(DragTarget t) {
        String s = sampleText(t);
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7') {
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private String elementName(DragTarget t, int slot) {
        return switch (t) {
            case FPS -> "FPS";
            case CPS -> "CPS";
            case OFFHAND -> Translation.tr("Offhand");
            case ARROW -> Translation.tr("Nyíl/mp");
            case TOTEM -> Translation.tr("Totem");
            case LIDERC -> Translation.tr("Lidérc");
            case MANA -> Translation.tr("Mana");
            case DAMAGE -> Translation.tr("Sebzés");
            case SLOT -> Translation.tr("Slot") + " " + (slot + 1);
        };
    }

    private static int tintOf(DragTarget t) {
        return switch (t) {
            case FPS -> TINT_FPS;
            case CPS -> TINT_CPS;
            case OFFHAND -> TINT_OFFHAND;
            case ARROW -> TINT_ARROW;
            case TOTEM -> TINT_TOTEM;
            case LIDERC -> TINT_LIDERC;
            case MANA -> TINT_MANA;
            case DAMAGE -> TINT_DAMAGE;
            case SLOT -> TINT_SLOT;
        };
    }

    private boolean enabledOf(DragTarget t, int slot) {
        return switch (t) {
            case FPS -> config.showFps();
            case CPS -> config.showCps();
            case OFFHAND -> config.isOffhandEnabled();
            case ARROW -> config.showArrowAps();
            case TOTEM -> config.showTotems();
            case LIDERC -> config.showLidercTimer();
            case MANA -> config.showMana();
            case DAMAGE -> config.showDamage();
            case SLOT -> config.isHudSlotEnabled(slot);
        };
    }

    private boolean isSelected(DragTarget t, int slot) {
        if (selectedTarget != t) return false;
        return t != DragTarget.SLOT || selectedSlotIndex == slot;
    }

    private int xOf(DragTarget t, int slot) {
        return switch (t) {
            case FPS -> config.fpsX;
            case CPS -> config.cpsX;
            case OFFHAND -> config.offhandX;
            case ARROW -> config.arrowX;
            case TOTEM -> config.totemX;
            case LIDERC -> config.lidercTimerX;
            case MANA -> config.manaX;
            case DAMAGE -> config.damageX;
            case SLOT -> config.hudSlotsX[slot];
        };
    }

    private int yOf(DragTarget t, int slot) {
        return switch (t) {
            case FPS -> config.fpsY;
            case CPS -> config.cpsY;
            case OFFHAND -> config.offhandY;
            case ARROW -> config.arrowY;
            case TOTEM -> config.totemY;
            case LIDERC -> config.lidercTimerY;
            case MANA -> config.manaY;
            case DAMAGE -> config.damageY;
            case SLOT -> config.hudSlotsY[slot];
        };
    }

    private void setX(DragTarget t, int slot, int value) {
        switch (t) {
            case FPS -> config.fpsX = value;
            case CPS -> config.cpsX = value;
            case OFFHAND -> config.offhandX = value;
            case ARROW -> config.arrowX = value;
            case TOTEM -> config.totemX = value;
            case LIDERC -> config.lidercTimerX = value;
            case MANA -> config.manaX = value;
            case DAMAGE -> config.damageX = value;
            case SLOT -> config.hudSlotsX[slot] = value;
        }
    }

    private void setY(DragTarget t, int slot, int value) {
        switch (t) {
            case FPS -> config.fpsY = value;
            case CPS -> config.cpsY = value;
            case OFFHAND -> config.offhandY = value;
            case ARROW -> config.arrowY = value;
            case TOTEM -> config.totemY = value;
            case LIDERC -> config.lidercTimerY = value;
            case MANA -> config.manaY = value;
            case DAMAGE -> config.damageY = value;
            case SLOT -> config.hudSlotsY[slot] = value;
        }
    }

    private float scaleOf(DragTarget t, int slot) {
        return switch (t) {
            case FPS -> config.fpsScale;
            case CPS -> config.cpsScale;
            case OFFHAND -> config.offhandScale;
            case ARROW -> config.arrowScale;
            case TOTEM -> config.totemScale;
            case LIDERC -> config.lidercTimerScale;
            case MANA -> config.manaScale;
            case DAMAGE -> config.damageScale;
            case SLOT -> config.hudSlotsScale[slot];
        };
    }

    private void setScale(DragTarget t, int slot, float value) {
        switch (t) {
            case FPS -> config.fpsScale = value;
            case CPS -> config.cpsScale = value;
            case OFFHAND -> config.offhandScale = value;
            case ARROW -> config.arrowScale = value;
            case TOTEM -> config.totemScale = value;
            case LIDERC -> config.lidercTimerScale = value;
            case MANA -> config.manaScale = value;
            case DAMAGE -> config.damageScale = value;
            case SLOT -> config.hudSlotsScale[slot] = value;
        }
    }

    private void keepInside(DragTarget t, int slot) {
        if (t == DragTarget.SLOT && (slot < 0 || slot >= 9)) return;
        int w = wOf(t, slot);
        int h = hOf(t, slot);
        int x = xOf(t, slot);
        int y = yOf(t, slot);
        int nx = clamp(x, 0, Math.max(0, width - w));
        int ny = clamp(y, 0, Math.max(0, canvasBottom() - h));
        if (nx != x) setX(t, slot, nx);
        if (ny != y) setY(t, slot, ny);
    }

    private void clampAllIntoCanvas() {
        for (DragTarget t : new DragTarget[]{DragTarget.FPS, DragTarget.CPS, DragTarget.OFFHAND,
                DragTarget.ARROW, DragTarget.TOTEM, DragTarget.LIDERC,
                DragTarget.MANA, DragTarget.DAMAGE}) {
            keepInside(t, -1);
        }
        for (int i = 0; i < 9; i++) keepInside(DragTarget.SLOT, i);
    }

    private static String percent(float scale) {
        return Math.round(scale * 100) + "%";
    }

    // ------------------------------------------------------------------
    // Hit testing and snapping
    // ------------------------------------------------------------------

    /** Topmost element under the cursor, in the reverse of the draw order. */
    private DragTarget hitTest(double mouseX, double mouseY, int[] slotOut) {
        slotOut[0] = -1;
        if (hitOne(DragTarget.OFFHAND, -1, mouseX, mouseY)) return DragTarget.OFFHAND;
        for (int i = 8; i >= 0; i--) {
            if (hitOne(DragTarget.SLOT, i, mouseX, mouseY)) {
                slotOut[0] = i;
                return DragTarget.SLOT;
            }
        }
        if (hitOne(DragTarget.DAMAGE, -1, mouseX, mouseY)) return DragTarget.DAMAGE;
        if (hitOne(DragTarget.MANA, -1, mouseX, mouseY)) return DragTarget.MANA;
        if (hitOne(DragTarget.LIDERC, -1, mouseX, mouseY)) return DragTarget.LIDERC;
        if (hitOne(DragTarget.TOTEM, -1, mouseX, mouseY)) return DragTarget.TOTEM;
        if (hitOne(DragTarget.ARROW, -1, mouseX, mouseY)) return DragTarget.ARROW;
        if (hitOne(DragTarget.CPS, -1, mouseX, mouseY)) return DragTarget.CPS;
        if (hitOne(DragTarget.FPS, -1, mouseX, mouseY)) return DragTarget.FPS;
        return null;
    }

    private boolean hitOne(DragTarget t, int slot, double mouseX, double mouseY) {
        int x = xOf(t, slot);
        int y = yOf(t, slot);
        int w = wOf(t, slot);
        int h = hOf(t, slot);
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    private int snapX(int rawX, int w, DragTarget ignore, int ignoreSlot, int[] guideOut) {
        List<Integer> targets = new ArrayList<>();
        targets.add(0);
        targets.add(width / 2);
        targets.add(width);
        for (BoxBounds b : getAllOtherBoxes(ignore, ignoreSlot)) {
            targets.add(b.x);
            targets.add(b.x + b.w / 2);
            targets.add(b.x + b.w);
        }
        return snapAxis(rawX, w, targets, guideOut);
    }

    private int snapY(int rawY, int h, DragTarget ignore, int ignoreSlot, int[] guideOut) {
        List<Integer> targets = new ArrayList<>();
        targets.add(0);
        targets.add(height / 2);
        targets.add(canvasBottom());
        for (BoxBounds b : getAllOtherBoxes(ignore, ignoreSlot)) {
            targets.add(b.y);
            targets.add(b.y + b.h / 2);
            targets.add(b.y + b.h);
        }
        return snapAxis(rawY, h, targets, guideOut);
    }

    /**
     * Aligns the box's leading edge, centre or trailing edge to the nearest
     * target within the threshold, and reports the target for the guide line.
     */
    private static int snapAxis(int raw, int size, List<Integer> targets, int[] guideOut) {
        int best = raw;
        int guide = -1;
        int bestDelta = SNAP_THRESHOLD;
        for (int tx : targets) {
            int[] candidates = {tx, tx - size / 2, tx - size};
            for (int candidate : candidates) {
                int delta = Math.abs(candidate - raw);
                if (delta < bestDelta) {
                    bestDelta = delta;
                    best = candidate;
                    guide = tx;
                }
            }
        }
        guideOut[0] = guide;
        return best;
    }

    private List<BoxBounds> getAllOtherBoxes(DragTarget ignoreTarget, int ignoreSlotIndex) {
        List<BoxBounds> list = new ArrayList<>();
        for (DragTarget t : new DragTarget[]{DragTarget.FPS, DragTarget.CPS, DragTarget.OFFHAND,
                DragTarget.ARROW, DragTarget.TOTEM, DragTarget.LIDERC,
                DragTarget.MANA, DragTarget.DAMAGE}) {
            if (t == ignoreTarget) continue;
            list.add(new BoxBounds(xOf(t, -1), yOf(t, -1), wOf(t, -1), hOf(t, -1)));
        }
        for (int i = 0; i < 9; i++) {
            if (ignoreTarget == DragTarget.SLOT && ignoreSlotIndex == i) continue;
            list.add(new BoxBounds(xOf(DragTarget.SLOT, i), yOf(DragTarget.SLOT, i),
                    wOf(DragTarget.SLOT, i), hOf(DragTarget.SLOT, i)));
        }
        return list;
    }
}
