package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//#if MC >= 1.21.9
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif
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
        //#if MC >= 26.4
        super.extractRenderState(graphics);
        //#elif MC >= 26.1
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        //#else
        super.render(graphics, mouseX, mouseY, partialTicks);
        //#endif
    }

    //#if MC >= 26.4
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        draw(graphics, graphics.mouseX(), graphics.mouseY());
    }
    //#elif MC >= 26.1
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        this.partialTicks = partialTicks;
        draw(graphics, mouseX, mouseY);
    }
    //#else
    @Override
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        this.partialTicks = partialTicks;
        //#if MC < 1.20.2
        this.renderBackground(graphics);
        //#elif MC < 1.21.6
        super.renderBackground(graphics, mouseX, mouseY, partialTicks);
        //#endif
        draw(graphics, mouseX, mouseY);
    }

    //#if MC >= 1.20.2 and MC < 1.21.6
    // the game draws this together with the buttons, which would cover what the screen has drawn by then
    @Override
    public void renderBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {}
    //#endif
    //#endif

    //#if MC >= 1.21.9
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
    //#else
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(x, y, button) || pressed(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        return dragged(x, y, dragX, dragY) || super.mouseDragged(x, y, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        released(x, y);
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        return typed(key, hasShiftDown(), hasControlDown()) || super.keyPressed(key, scanCode, modifiers);
    }
    //#endif

    //#if MC >= 1.20.2
    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return scrolled(x, y, scrollX, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
    }
    //#else
    @Override
    public boolean mouseScrolled(double x, double y, double scrollY) {
        return scrolled(x, y, 0, scrollY) || super.mouseScrolled(x, y, scrollY);
    }
    //#endif

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
