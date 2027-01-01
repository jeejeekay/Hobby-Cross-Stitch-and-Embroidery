package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * What the mod's screens are built on: the same few methods on every Minecraft version, which has changed how a
 * screen is drawn and told about the mouse and keys several times. Nothing pauses the game.
 */
public abstract class HobbyScreen extends Screen {
    protected static final int KEY_LEFT = key("left"), KEY_RIGHT = key("right"), KEY_UP = key("up"), KEY_DOWN = key("down");

    protected HobbyScreen(Component title) {
        super(title);
    }

    protected static int key(String name) {
        return InputConstants.getKey("key.keyboard." + name).getValue();
    }

    /** Draws the screen over the darkened world. Calls {@link #drawWidgets} where the buttons and boxes should go. */
    protected abstract void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    /** A click that no button or box took. */
    protected boolean pressed(double x, double y, int button) {
        return false;
    }

    /** The mouse moved with a button held down; true keeps it from the buttons and boxes. */
    protected boolean dragged(double x, double y, double dx, double dy) {
        return false;
    }

    protected void released(double x, double y) {}

    protected boolean scrolled(double x, double y, double scrollX, double scrollY) {
        return false;
    }

    /** A key; true keeps it from the buttons and boxes. */
    protected boolean typed(int key, boolean shift, boolean control) {
        return false;
    }

    private float partialTicks;

    protected final void drawWidgets(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        this.partialTicks = partialTicks;
        draw(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return super.mouseClicked(event, doubleClick) || pressed(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return dragged(event.x(), event.y(), dragX, dragY) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        released(event.x(), event.y());
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return typed(event.key(), event.hasShiftDown(), event.hasControlDown()) || super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return scrolled(x, y, scrollX, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
