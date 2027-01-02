package net.igobyjake.hobbycrossstitch.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** A screen that looks like a sewing box: see {@link SewingBox}. Its buttons are the game's own, painted by the box. */
public abstract class SewingScreen extends HobbyScreen {
    private static final int KEY_TAB = key("tab");
    /** How long the mouse has to rest on a button before its explanation shows, in milliseconds. */
    private static final long TOOLTIP_DELAY = 450;

    /** A button and how it is painted. */
    protected static final class Tile {
        final Button button;
        private final @Nullable String icon;
        private final @Nullable String tooltip;
        private SewingBox.Look look = SewingBox.Look.WOODEN;
        private @Nullable BooleanSupplier chosen;
        private boolean painted = true, named, shown = true;
        private @Nullable String under;

        private Tile(Button button, @Nullable String icon, @Nullable String tooltip) {
            this.button = button;
            this.icon = icon;
            this.tooltip = tooltip;
        }

        Tile look(SewingBox.Look newLook) {
            look = newLook;
            return this;
        }

        /** Painted in linen while this is true: the one that is switched on. */
        Tile chosenWhen(BooleanSupplier when) {
            chosen = when;
            return this;
        }

        /** With the picture there is the name too. */
        Tile named() {
            named = true;
            return this;
        }

        /** With the name under it. */
        Tile under(String name) {
            under = name;
            return this;
        }

        /** The screen draws this one itself. */
        Tile unpainted() {
            painted = false;
            return this;
        }

        Tile active(boolean active) {
            button.active = active;
            return this;
        }

        boolean shown() {
            return shown;
        }

        private boolean over(double x, double y) {
            return shown && x >= button.getX() && y >= button.getY() && x < button.getX() + button.getWidth() && y < button.getY() + button.getHeight();
        }
    }

    private final String boxName;
    protected @Nullable SewingBox box;
    /** True when the box has to be painted again. */
    protected boolean stale = true;
    private final List<Tile> tiles = new ArrayList<>();
    private @Nullable Tile hovered;
    private long hoveredSince;
    private boolean byKeys;
    private int lastMouseX, lastMouseY;

    protected SewingScreen(Component title, String boxName) {
        super(title);
        this.boxName = boxName;
    }

    /** Paints everything that is not a button. */
    protected abstract void paint(SewingBox box);

    @Override
    protected void init() {
        tiles.clear();
        hovered = null;
        stale = true;
        if (box != null && (box.width != this.width || box.height != this.height)) closeBox();
        if (box == null) box = new SewingBox(boxName, this.width, this.height);
    }

    protected final void closeBox() {
        if (box != null) box.close();
        box = null;
    }

    /** Adds a button. With a picture, the label is only read out (unless {@link Tile#named}). {@code tooltip} is a language key. */
    protected final Tile tile(Component label, @Nullable String icon, int x, int y, int width, int height, @Nullable String tooltip, Runnable action) {
        Button button = Button.builder(label, pressed -> {
            action.run();
            stale = true;
        }).bounds(x, y, width, height).build();
        // (not "renderable": the game would paint its own button)
        this.addWidget(button);
        Tile tile = new Tile(button, icon, tooltip == null ? null : Component.translatable(tooltip).getString());
        tiles.add(tile);
        return tile;
    }

    protected final void show(@Nullable Tile tile, boolean shown) {
        if (tile == null || tile.shown == shown) return;
        tile.shown = shown;
        Draw.show(tile.button, shown);
        stale = true;
    }

    protected final void drawBox(GuiGraphicsExtractor graphics) {
        if (box == null) return;
        if (stale) {
            stale = false;
            box.clear();
            paint(box);
            for (Tile tile : tiles) {
                if (!tile.shown || !tile.painted) continue;
                boolean chosen = tile.chosen != null && tile.chosen.getAsBoolean();
                Button b = tile.button;
                box.button(this.font, b.getX(), b.getY(), b.getWidth(), b.getHeight(), chosen ? SewingBox.Look.CHOSEN : tile.look, tile.icon,
                        tile.icon == null || tile.named ? b.getMessage().getString() : "", b.active);
                if (tile.under != null) box.centred(this.font, tile.under, b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() + 2, chosen ? SewingBox.LIT : SewingBox.CREAM);
            }
        }
        box.draw(graphics, this.font);
    }

    /** The bright edge of the button under the mouse, and after a moment what it does. Goes last, over everything. */
    protected final void drawHovered(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (mouseX != lastMouseX || mouseY != lastMouseY) byKeys = false;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        Tile now = null;
        for (Tile tile : tiles) if (tile.over(mouseX, mouseY)) now = tile;
        if (now != hovered) {
            hovered = now;
            hoveredSince = System.currentTimeMillis();
        }
        for (Tile tile : tiles) {
            if (!tile.shown || !tile.button.active || !(tile == now || byKeys && tile.button.isFocused())) continue;
            Button b = tile.button;
            Draw.outline(graphics, b.getX(), b.getY(), b.getWidth(), b.getHeight(), 0xFFFFF7E0);
        }
        if (now != null && now.tooltip != null && System.currentTimeMillis() - hoveredSince > TOOLTIP_DELAY) Draw.tooltip(graphics, this, now.tooltip, mouseX, mouseY);
    }

    @Override
    protected boolean typed(int key, boolean shift, boolean control) {
        if (key == KEY_TAB) byKeys = true;
        return false;
    }
}
