package net.igobyjake.hobbycrossstitch.client;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** The drawing and screen calls that Minecraft has renamed or moved between versions, in one place. */
public final class Draw {
    private Draw() {}

    /** Draws a whole texture from one corner to the other. */
    static void picture(GuiGraphics graphics, ResourceLocation texture, int left, int top, int right, int bottom) {
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, texture, left, top, 0F, 0F, right - left, bottom - top, 1, 1, 1, 1);
    }

    /** Everything until {@link #pop} is drawn this much bigger or smaller. */
    static void push(GuiGraphics graphics, float scale) {
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1F);
    }

    static void pop(GuiGraphics graphics) {
        graphics.pose().popPose();
    }

    /** Text written upwards, its middle at a place. */
    static void upwards(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0F);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90F));
        text(graphics, font, text, -font.width(text) / 2, -4, color);
        pop(graphics);
    }

    static void text(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color);
    }

    /** Text without the game's shadow, for dark letters on something light: there the shadow only smears them. */
    static void ink(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
    }

    static void centred(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawCenteredString(font, text, x, y, color);
    }

    static void wrapped(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        graphics.drawWordWrap(font, text, x, y, width, color);
    }

    /** {@link #ink}, over as many lines as it takes. */
    static void wrappedInk(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, Math.max(10, width))) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
    }

    static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** A tooltip at the mouse, drawn over everything else in this frame. */
    static void tooltip(GuiGraphics graphics, Screen screen, String text, int mouseX, int mouseY) {
        // (the version of this that takes the text itself was closed to others until 1.20.5)
        screen.setTooltipForNextRenderPass(net.minecraft.client.gui.components.Tooltip.splitTooltip(Minecraft.getInstance(), Component.literal(text)));
    }

    static void show(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    static boolean shiftDown() {
        return Screen.hasShiftDown();
    }

    static boolean controlDown() {
        return Screen.hasControlDown();
    }

    /** Where the mouse is on the screen, exactly: the numbers a screen is handed are rounded. */
    static double mouseX() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth();
    }

    static double mouseY() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight();
    }

    /** Opens a screen, or closes the one that is open (null). */
    public static void open(@Nullable Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    /** Shows a folder in the computer's own file browser. */
    static void openFolder(Path folder) {
        net.minecraft.Util.getPlatform().openFile(folder.toFile());
    }
}
