package net.igobyjake.hobbycrossstitch.client;

//#if MC >= 26.3
import com.mojang.blaze3d.Blaze3D;
//#endif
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
        //#if MC >= 1.21.6
        graphics.blit(texture, left, top, right, bottom, 0F, 1F, 0F, 1F);
        //#elif MC >= 1.21.2
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, texture, left, top, 0F, 0F, right - left, bottom - top, 1, 1, 1, 1);
        //#else
        graphics.blit(texture, left, top, right - left, bottom - top, 0F, 0F, 1, 1, 1, 1);
        //#endif
    }

    /** Everything until {@link #pop} is drawn this much bigger or smaller. */
    static void push(GuiGraphicsExtractor graphics, float scale) {
        //#if MC >= 1.21.6
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        //#else
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1F);
        //#endif
    }

    static void pop(GuiGraphicsExtractor graphics) {
        //#if MC >= 1.21.6
        graphics.pose().popMatrix();
        //#else
        graphics.pose().popPose();
        //#endif
    }

    /** Text written upwards, its middle at a place. */
    static void upwards(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        //#if MC >= 1.21.6
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().rotate((float) -Math.PI / 2);
        //#else
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0F);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90F));
        //#endif
        text(graphics, font, text, -font.width(text) / 2, -4, color);
        pop(graphics);
    }

    static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        //#if MC >= 26.1
        graphics.text(font, text, x, y, color);
        //#else
        graphics.drawString(font, text, x, y, color);
        //#endif
    }

    /** Text without the game's shadow, for dark letters on something light: there the shadow only smears them. */
    static void ink(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        //#if MC >= 26.1
        graphics.text(font, text, x, y, color, false);
        //#else
        graphics.drawString(font, text, x, y, color, false);
        //#endif
    }

    static void centred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        //#if MC >= 26.1
        graphics.centeredText(font, text, x, y, color);
        //#else
        graphics.drawCenteredString(font, text, x, y, color);
        //#endif
    }

    static void wrapped(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int color) {
        //#if MC >= 26.1
        graphics.textWithWordWrap(font, text, x, y, width, color);
        //#else
        graphics.drawWordWrap(font, text, x, y, width, color);
        //#endif
    }

    /** {@link #ink}, over as many lines as it takes. */
    static void wrappedInk(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, Math.max(10, width))) {
            //#if MC >= 26.1
            graphics.text(font, line, x, y, color, false);
            //#else
            graphics.drawString(font, line, x, y, color, false);
            //#endif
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
        //#if MC >= 1.21.6
        graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Minecraft.getInstance().font.split(Component.literal(text), 200), mouseX, mouseY);
        //#else
        // (the version of this that takes the text itself was closed to others until 1.20.5)
        screen.setTooltipForNextRenderPass(net.minecraft.client.gui.components.Tooltip.splitTooltip(Minecraft.getInstance(), Component.literal(text)));
        //#endif
    }

    static void show(AbstractWidget widget, boolean visible) {
        //#if MC >= 26.4
        widget.setVisible(visible);
        //#else
        widget.visible = visible;
        //#endif
    }

    static boolean shiftDown() {
        //#if MC >= 1.21.9
        return Minecraft.getInstance().hasShiftDown();
        //#else
        return Screen.hasShiftDown();
        //#endif
    }

    static boolean controlDown() {
        //#if MC >= 1.21.9
        return Minecraft.getInstance().hasControlDown();
        //#else
        return Screen.hasControlDown();
        //#endif
    }

    /** Where the mouse is on the screen, exactly: the numbers a screen is handed are rounded. */
    static double mouseX() {
        Minecraft minecraft = Minecraft.getInstance();
        //#if MC >= 1.21.5
        return minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        //#else
        return minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth();
        //#endif
    }

    static double mouseY() {
        Minecraft minecraft = Minecraft.getInstance();
        //#if MC >= 1.21.5
        return minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        //#else
        return minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight();
        //#endif
    }

    /** Opens a screen, or closes the one that is open (null). */
    public static void open(@Nullable Screen screen) {
        //#if MC >= 26.2
        Minecraft.getInstance().gui.setScreen(screen);
        //#else
        Minecraft.getInstance().setScreen(screen);
        //#endif
    }

    /** Shows a folder in the computer's own file browser. */
    static void openFolder(Path folder) {
        //#if MC >= 26.3
        Blaze3D.openPath(folder);
        //#elif MC >= 1.21.11
        net.minecraft.util.Util.getPlatform().openFile(folder.toFile());
        //#else
        net.minecraft.Util.getPlatform().openFile(folder.toFile());
        //#endif
    }
}
