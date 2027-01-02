package net.igobyjake.hobbycrossstitch.client;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/** The drawing and screen calls that Minecraft has renamed or moved between versions, in one place. */
public final class Draw {
    private Draw() {}

    /** Draws a whole texture from one corner to the other. */
    static void picture(GuiGraphicsExtractor graphics, Identifier texture, int left, int top, int right, int bottom) {
        graphics.blit(texture, left, top, right, bottom, 0F, 1F, 0F, 1F);
    }

    /** Everything until {@link #pop} is drawn this much bigger or smaller. */
    static void push(GuiGraphicsExtractor graphics, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
    }

    static void pop(GuiGraphicsExtractor graphics) {
        graphics.pose().popMatrix();
    }

    /** Text written upwards, its middle at a place. */
    static void upwards(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().rotate((float) -Math.PI / 2);
        text(graphics, font, text, -font.width(text) / 2, -4, color);
        pop(graphics);
    }

    static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.text(font, text, x, y, color);
    }

    /** Text without the game's shadow, for dark letters on something light: there the shadow only smears them. */
    static void ink(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, false);
    }

    static void centred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.centeredText(font, text, x, y, color);
    }

    static void wrapped(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int color) {
        graphics.textWithWordWrap(font, text, x, y, width, color);
    }

    /** {@link #ink}, over as many lines as it takes. */
    static void wrappedInk(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, Math.max(10, width))) {
            graphics.text(font, line, x, y, color, false);
            y += 10;
        }
    }

    static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** A tooltip at the mouse, drawn over everything else in this frame. */
    static void tooltip(GuiGraphicsExtractor graphics, Screen screen, String text, int mouseX, int mouseY) {
        graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Minecraft.getInstance().font.split(Component.literal(text), 200), mouseX, mouseY);
    }

    static void show(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    static boolean shiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    static boolean controlDown() {
        return Minecraft.getInstance().hasControlDown();
    }

    /** Where the mouse is on the screen, exactly: the numbers a screen is handed are rounded. */
    static double mouseX() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
    }

    static double mouseY() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
    }

    /** Opens a screen, or closes the one that is open (null). */
    public static void open(@Nullable Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    /** Shows a folder in the computer's own file browser. */
    static void openFolder(Path folder) {
        net.minecraft.util.Util.getPlatform().openFile(folder.toFile());
    }
}
