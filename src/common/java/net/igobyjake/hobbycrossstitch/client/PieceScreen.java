package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.network.ModNetwork;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.PatternDraft;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What you get by using a finished cross stitch in the air: choose how it is framed. Two pages beside the same
 * picture, the cloth with the frame on it and everything the frame leaves out darkened:
 *
 * <p><b>Frame</b> is the trim. Grips on the frame's sides and corners are pulled to show more or less cloth there, and
 * dragging anywhere else moves the cloth behind the frame, always by whole cells. <b>Size</b> is how big it gets on a
 * wall, measured in blocks along the picture's edges like on a building plan.
 */
public class PieceScreen extends SewingScreen {
    private static final Identifier CLOTH = HobbyCrossStitch.id("dynamic/piece_cloth"), FRAMED = HobbyCrossStitch.id("dynamic/piece_framed");
    private static final int FRAME = 0, SIZE = 1;
    private static final String[] TABS = { "gui.hobbycrossstitch.piece.tab.frame", "gui.hobbycrossstitch.piece.tab.size" };
    /** The sizes with a button: this many quarters of a block. */
    private static final int QUARTERS = 4;
    /** Half a stitch, in pixels of the picture: a size can be this far off. */
    private static final int NEAR = StitchRaster.CELL / 2;
    /** Half the biggest stitch the size buttons let come out uneven, in blocks: this near to a fraction is called that fraction. */
    private static final double CLOSE = 0.006;
    private static final int MARGIN = 4, GRIP = 12, GRIP_LENGTH = 26;
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int CELLS = PatternDraft.SIZE;
    /** How quickly the picture settles after the frame is let go: the way left shrinks to about a third every this many milliseconds. */
    private static final double SETTLE_MILLIS = 55;

    private final InteractionHand hand;
    private final PatternDraft draft;
    private final int[] stitched;
    private boolean round;
    private DisplaySettings display;
    /** The sides as they were last set on the Frame page: the size buttons let out cloth from there, so trying them all changes nothing for good. */
    private DisplaySettings trim;
    private int tab = FRAME;

    /** The whole cloth with its grid, as pixels, and the part of it that is framed right now, in cells. */
    private final int[] cloth = new int[StitchRaster.PIXELS * StitchRaster.PIXELS];
    private int[] crop;
    private @Nullable PixelTexture clothTexture, framedTexture;
    private boolean framedStale = true;
    private int framedWidth = 1, framedHeight = 1;

    private boolean compact;
    private int top, viewX, viewY, viewWidth, viewHeight, panelX, panelWidth, pageY, pageHeight, pad;
    private int valueY, infoY, sizesY, sizeHeight, sliderY;
    private int guiScale = 1;
    /** The cloth pixel in the middle of the view and how many screen pixels one of them takes: now, and where they are going. */
    private double middleX, middleY, zoom, toMiddleX, toMiddleY, toZoom;
    private boolean placed;
    private long lastMillis;

    /** What is being dragged: the sides of the frame that move (-1, 0 or 1 each way), the cloth, or the slider. */
    private boolean pulling, moving, sliding;
    private int pullX, pullY;
    private double movedX, movedY;

    public PieceScreen(InteractionHand hand, boolean round, StitchPattern pattern, DisplaySettings display) {
        super(Component.translatable("gui.hobbycrossstitch.piece.title"), "piece_box");
        this.hand = hand;
        this.round = round;
        this.draft = pattern.toDraft();
        this.stitched = StitchRaster.stitched(draft);
        this.display = this.trim = display;
        this.crop = StitchRaster.crop(draft, display);
        StitchRaster.draw(draft, cloth, 0, 0, CELLS, false, null, 0, StitchRaster.NO_TWINKLE);
        // the heavier line every ten cells, like in the hoop
        int line = 10 * StitchRaster.CELL;
        for (int y = 0; y < StitchRaster.PIXELS; y++) {
            for (int x = 0; x < StitchRaster.PIXELS; x++) if (x % line == 0 || y % line == 0) cloth[y * StitchRaster.PIXELS + x] = darker(cloth[y * StitchRaster.PIXELS + x], 0x000000, 46);
        }
    }

    /** Opens the screen for the finished piece the player holds in that hand. */
    public static void open(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        ItemStack stack = minecraft.player.getItemInHand(hand);
        StitchPattern pattern = PieceData.pattern(stack);
        if (pattern == null) return;
        Draw.open(new PieceScreen(hand, PieceData.isRound(stack), pattern, PieceData.display(stack)));
    }

    /** A colour mixed with {@code other}: {@code amount} of 255 parts of it. */
    private static int darker(int argb, int other, int amount) {
        int r = ((argb >> 16 & 0xFF) * (255 - amount) + (other >> 16 & 0xFF) * amount) / 255;
        int g = ((argb >> 8 & 0xFF) * (255 - amount) + (other >> 8 & 0xFF) * amount) / 255;
        int b = ((argb & 0xFF) * (255 - amount) + (other & 0xFF) * amount) / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static Component words(String key, Object... values) {
        return Component.translatable("gui.hobbycrossstitch.piece." + key, values);
    }

    private static String tip(String key) {
        return "gui.hobbycrossstitch.piece." + key + ".tooltip";
    }

    // ---------------------------------------------------------------- changing the framing

    private void change(DisplaySettings changed, boolean round) {
        this.round = round;
        display = changed;
        crop = StitchRaster.crop(draft, changed);
        framedStale = true;
        stale = true;
        if (!pulling && !moving) aim();
    }

    /** Puts the sides of the frame here (in cells of the cloth): the trim. */
    private void setSides(int minX, int minY, int maxX, int maxY) {
        change(display.withSides(stitched[0] - minX, stitched[1] - minY, maxX - stitched[2], maxY - stitched[3]), round);
        trim = display;
    }

    /** More (or less) bare cloth on every side. */
    private void letOut(int by) {
        int[] c = crop;
        if (by < 0 && Math.min(c[2] - c[0], c[3] - c[1]) < StitchRaster.MIN_CROP + 2) return;
        setSides(Math.max(0, c[0] - by), Math.max(0, c[1] - by), Math.min(CELLS, c[2] + by), Math.min(CELLS, c[3] + by));
    }

    /** Moves the frame over the cloth, as far as the cloth goes. */
    private void moveFrame(int dx, int dy) {
        int[] c = crop;
        dx = Math.max(-c[0], Math.min(CELLS - c[2], dx));
        dy = Math.max(-c[1], Math.min(CELLS - c[3], dy));
        if (dx != 0 || dy != 0) setSides(c[0] + dx, c[1] + dy, c[2] + dx, c[3] + dy);
    }

    private void centre() {
        int[] c = crop, s = stitched;
        moveFrame(Math.floorDiv(s[0] + s[2] - c[0] - c[2], 2), Math.floorDiv(s[1] + s[3] - c[1] - c[3], 2));
    }

    /** The longest side, frame included, in pixels of the picture (512 to a block at the normal stitch size). */
    private static int longest(boolean round, int[] c) {
        return Math.max(StitchRaster.framedWidth(round, c[2] - c[0], c[3] - c[1]), StitchRaster.framedWidth(round, c[3] - c[1], c[2] - c[0]));
    }

    private double blocks(int pixels) {
        return pixels * (double) display.scaleFactor() / StitchRaster.PIXELS_PER_BLOCK;
    }

    /**
     * The framing that makes the longest side this many quarters of a block, to the nearest stitch: the biggest stitches the trimmed
     * piece fits in, with bare cloth let out around it to fill what is left. Null when it has too many stitches for that.
     */
    private @Nullable DisplaySettings sized(int quarters) {
        int[] c = StitchRaster.crop(draft, trim);
        for (int step = DisplaySettings.SIZES - 1; step >= 0; step--) {
            DisplaySettings at = trim.withStep(step);
            double target = quarters / 4.0 * StitchRaster.PIXELS_PER_BLOCK / at.scaleFactor();
            if (longest(round, c) > target + NEAR) continue;
            // the same on every side, and for what does not come out even a little more one way or the other
            for (int out = 0; out <= CELLS; out++) {
                for (int uneven = 0; uneven <= 3; uneven++) {
                    for (int across = uneven; across >= 0; across--) {
                        int[] x = letOut(c[0], c[2], 2 * out + across), y = letOut(c[1], c[3], 2 * out + uneven - across);
                        if (Math.abs(longest(round, new int[] { x[0], y[0], x[1], y[1] }) - target) <= NEAR) {
                            return at.withSides(stitched[0] - x[0], stitched[1] - y[0], x[1] - stitched[2], y[1] - stitched[3]);
                        }
                    }
                }
            }
        }
        return null;
    }

    /** One way across, {@code by} cells longer: half on either side, and what the cloth has no room for on the other. */
    private static int[] letOut(int min, int max, int by) {
        int length = Math.min(CELLS, max - min + by);
        int from = Math.max(0, Math.min(CELLS - length, min - by / 2));
        return new int[] { from, from + length };
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        super.init();
        guiScale = Math.max(1, (int) Math.round((double) this.minecraft.getWindow().getGuiScale()));
        compact = this.height < 330 || this.width < 560;
        top = compact ? 22 : 24;
        pad = compact ? 6 : 9;
        viewX = compact ? 8 : 18;
        viewY = top + (compact ? 8 : 14);
        viewHeight = this.height - viewY - (compact ? 8 : 10);
        panelWidth = Math.max(120, this.width * 44 / 100);
        viewWidth = this.width - panelWidth - MARGIN - 2 * viewX;
        if (viewWidth > viewHeight) {
            // (the page gets what a square picture has no use for)
            viewWidth = viewHeight;
            panelWidth = this.width - MARGIN - 2 * viewX - viewWidth;
        }
        panelX = this.width - MARGIN - panelWidth;
        pageY = top + 24;
        pageHeight = this.height - 8 - pageY;

        int high = compact ? 18 : 20, done = compact ? 84 : 102;
        tile(CommonComponents.GUI_CANCEL, null, this.width - MARGIN - done - 60, 2, 56, high, null, this::onClose);
        tile(CommonComponents.GUI_DONE, null, this.width - MARGIN - done, 2, done, high, null, () -> {
            if (this.minecraft.getConnection() != null) ModNetwork.setDisplay(hand, display, round);
            this.onClose();
        }).look(SewingBox.Look.GREEN);
        for (int i = 0; i < TABS.length; i++) {
            int page = i, each = panelWidth / TABS.length;
            tile(Component.translatable(TABS[i]), null, panelX + i * each, pageY - 20, i == 0 ? each - 2 : panelWidth - each, 20, null, () -> {
                tab = page;
                this.rebuildWidgets();
            }).unpainted();
        }
        if (tab == FRAME) initFramePage();
        else initSizePage();
        aim();
        if (!placed) {
            placed = true;
            middleX = toMiddleX;
            middleY = toMiddleY;
            zoom = toZoom;
        }
    }

    private void initFramePage() {
        int x = panelX + pad, width = panelWidth - 2 * pad, half = width / 2 - 3, high = compact ? 16 : 20, gap = compact ? 5 : 10;
        int y = pageY + (compact ? 5 : 9) + 11;
        tile(words("shape.square"), "square", x, y, half, high, null, () -> change(display, false)).named().chosenWhen(() -> !round);
        tile(words("shape.round"), "round", x + half + 6, y, half, high, null, () -> change(display, true)).named().chosenWhen(() -> round);
        y += high + gap + 11;
        valueY = y;
        tile(words("less"), "minus", x, y, 24, high, tip("less"), () -> letOut(-1));
        tile(words("more"), "plus", x + width - 24, y, 24, high, tip("more"), () -> letOut(1));
        y += high + gap;
        tile(words("fit"), null, x, y, half, high, tip("fit"), () -> {
            change(display.withSides(1, 1, 1, 1), round);
            trim = display;
        });
        tile(words("centre"), null, x + half + 6, y, half, high, tip("centre"), this::centre);
        infoY = y + high + (compact ? 7 : 14);
    }

    private void initSizePage() {
        int x = panelX + pad, width = panelWidth - 2 * pad, each = (width + 5) / QUARTERS;
        sizesY = pageY + (compact ? 5 : 9) + 11;
        sizeHeight = compact ? 38 : 46;
        for (int i = 1; i <= QUARTERS; i++) {
            int quarters = i;
            tile(Component.literal(fraction(i * 4)), null, x + (i - 1) * each, sizesY, each - 5, sizeHeight, tip("size"), () -> {
                DisplaySettings to = sized(quarters);
                if (to != null) change(to, round);
            }).unpainted().active(sized(i) != null);
        }
        sliderY = sizesY + sizeHeight + (compact ? 15 : 23);
        infoY = sliderY + (compact ? 38 : 48);
    }

    /** Where the picture should be: the frame in the middle, as big as fits, with room around it for the measurements. */
    private void aim() {
        toMiddleX = (crop[0] + crop[2]) * StitchRaster.CELL / 2.0;
        toMiddleY = (crop[1] + crop[3]) * StitchRaster.CELL / 2.0;
        int wide = StitchRaster.framedWidth(round, crop[2] - crop[0], crop[3] - crop[1]), tall = StitchRaster.framedWidth(round, crop[3] - crop[1], crop[2] - crop[0]);
        double fit = Math.min((viewWidth - 44.0) / wide, (viewHeight - 44.0) / tall) * guiScale;
        // whole screen pixels, so that every stitch pixel is the same size
        toZoom = fit >= 1 ? Math.floor(fit) : Math.max(0.05, fit);
    }

    private void settle() {
        long now = System.currentTimeMillis();
        double left = Math.exp(-Math.min(100, now - lastMillis) / SETTLE_MILLIS);
        lastMillis = now;
        if (pulling || moving) return;
        middleX = toMiddleX + (middleX - toMiddleX) * left;
        middleY = toMiddleY + (middleY - toMiddleY) * left;
        zoom = toZoom + (zoom - toZoom) * left;
        if (Math.abs(middleX - toMiddleX) + Math.abs(middleY - toMiddleY) < 0.3) {
            middleX = toMiddleX;
            middleY = toMiddleY;
        }
        if (Math.abs(zoom / toZoom - 1) < 0.004) zoom = toZoom;
    }

    // ---------------------------------------------------------------- drawing

    /** Sixteenths of a block as a fraction: 8 is 1/2, 20 is 1 1/4. */
    private static String fraction(int sixteenths) {
        int whole = sixteenths / 16, rest = sixteenths % 16, under = 16;
        while (rest > 0 && rest % 2 == 0) {
            rest /= 2;
            under /= 2;
        }
        return rest == 0 ? String.valueOf(whole) : (whole > 0 ? whole + " " : "") + rest + "/" + under;
    }

    /** A length in blocks: a fraction when it is one (give or take half a stitch), else with two decimals. */
    private String length(int pixels) {
        double blocks = blocks(pixels), sixteenths = blocks * 16;
        return Math.abs(sixteenths - Math.rint(sixteenths)) < CLOSE * 16 ? fraction((int) Math.rint(sixteenths)) : String.format(Locale.ROOT, "%.2f", blocks);
    }

    private String withUnit(int pixels) {
        return words(blocks(pixels) > 1 + CLOSE ? "blocks" : "block", length(pixels)).getString();
    }

    private void refreshPictures() {
        boolean smooth = toZoom < 1;
        if (clothTexture == null) {
            int[] dark = new int[cloth.length];
            for (int i = 0; i < dark.length; i++) dark[i] = darker(cloth[i], 0x1B130C, 158);
            clothTexture = new PixelTexture(CLOTH, PixelTexture.toNative(dark, StitchRaster.PIXELS, StitchRaster.PIXELS), smooth);
        }
        if (framedStale) {
            framedStale = false;
            StitchRaster.Image image = StitchRaster.frame(cloth, crop, round);
            framedWidth = image.width();
            framedHeight = image.height();
            if (framedTexture != null) framedTexture.close();
            framedTexture = new PixelTexture(FRAMED, PixelTexture.toNative(image.argb(), framedWidth, framedHeight), smooth);
        }
    }

    /** Where a place on the cloth (in its pixels) is on the screen, in real screen pixels. */
    private int screenX(double clothPixel) {
        return (int) Math.round((viewX + viewWidth / 2.0 + 6) * guiScale + (clothPixel - middleX) * zoom);
    }

    private int screenY(double clothPixel) {
        return (int) Math.round((viewY + viewHeight / 2.0 + 6) * guiScale + (clothPixel - middleY) * zoom);
    }

    /** The outside of the frame on the screen right now, {left, top, right, bottom} in screen pixels. */
    private int[] frameOnScreen() {
        double x = (crop[0] + crop[2]) * StitchRaster.CELL / 2.0 - framedWidth / 2.0, y = (crop[1] + crop[3]) * StitchRaster.CELL / 2.0 - framedHeight / 2.0;
        return new int[] { screenX(x), screenY(y), screenX(x + framedWidth), screenY(y + framedHeight) };
    }

    @Override
    protected void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        settle();
        refreshPictures();
        drawBox(graphics);

        graphics.enableScissor(viewX, viewY, viewX + viewWidth, viewY + viewHeight);
        int[] f = frameOnScreen();
        // in real screen pixels, so that every cloth pixel comes out the same size
        Draw.push(graphics, 1F / guiScale);
        Draw.picture(graphics, CLOTH, screenX(0), screenY(0), screenX(StitchRaster.PIXELS), screenY(StitchRaster.PIXELS));
        Draw.picture(graphics, FRAMED, f[0], f[1], f[2], f[3]);
        Draw.pop(graphics);
        for (int i = 0; i < 4; i++) f[i] = Math.round((float) f[i] / guiScale);
        if (tab == FRAME) drawGrips(graphics, f, mouseX, mouseY);
        else drawMeasurements(graphics, f);
        graphics.disableScissor();

        drawWidgets(graphics, mouseX, mouseY);
        drawHovered(graphics, mouseX, mouseY);
    }

    /** The grips: {which sides, across and down}, and each one's place for a frame at {@code f}. */
    private static final int[][] GRIPS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 }, { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } };

    private static int[] gripAt(int[] f, int[] sides) {
        int width = sides[0] == 0 ? GRIP_LENGTH : GRIP, height = sides[1] == 0 ? GRIP_LENGTH : GRIP;
        int x = sides[0] < 0 ? f[0] - 4 : sides[0] > 0 ? f[2] - GRIP + 4 : (f[0] + f[2] - width) / 2;
        int y = sides[1] < 0 ? f[1] - 4 : sides[1] > 0 ? f[3] - GRIP + 4 : (f[1] + f[3] - height) / 2;
        return new int[] { x, y, width, height };
    }

    /** Which grip is at a place on the screen, or -1. A round frame has the four on its sides only. */
    private int gripUnder(double mouseX, double mouseY) {
        int[] f = frameOnScreen();
        for (int i = 0; i < 4; i++) f[i] = Math.round((float) f[i] / guiScale);
        for (int i = round ? 3 : 7; i >= 0; i--) {
            int[] g = gripAt(f, GRIPS[i]);
            if (mouseX >= g[0] - 2 && mouseY >= g[1] - 2 && mouseX < g[0] + g[2] + 2 && mouseY < g[1] + g[3] + 2) return i;
        }
        return -1;
    }

    private void drawGrips(GuiGraphicsExtractor graphics, int[] f, int mouseX, int mouseY) {
        int under = pulling || moving || sliding ? -1 : gripUnder(Draw.mouseX(), Draw.mouseY());
        for (int i = 0; i < (round ? 4 : 8); i++) {
            int[] g = gripAt(f, GRIPS[i]);
            boolean held = pulling && GRIPS[i][0] == pullX && GRIPS[i][1] == pullY;
            grip(graphics, g[0], g[1], g[2], g[3], held || i == under);
        }
    }

    /** A bit of the frame's wood to take hold of, with grooves across it. */
    private static void grip(GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean lit) {
        int edge = lit ? 0xFFFFF7E0 : SewingBox.WOOD[5];
        graphics.fill(x + 1, y, x + w - 1, y + h, edge);
        graphics.fill(x, y + 1, x + w, y + h - 1, edge);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, lit ? 0xFFD6B277 : SewingBox.WOOD[3]);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFE2C38C);
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, SewingBox.WOOD[1]);
        for (int k = -3; k <= 3; k += 3) {
            if (w > h) graphics.fill(x + w / 2 + k - 1, y + 3, x + w / 2 + k, y + h - 3, SewingBox.WOOD[0]);
            else if (h > w) graphics.fill(x + 3, y + h / 2 + k - 1, x + w - 3, y + h / 2 + k, SewingBox.WOOD[0]);
        }
    }

    /** How long the top and the left side are, in blocks, drawn like on a building plan. */
    private void drawMeasurements(GuiGraphicsExtractor graphics, int[] f) {
        int line = SewingBox.LIT, y = f[1] - 10, x = f[0] - 10;
        graphics.fill(f[0], y, f[2], y + 1, line);
        graphics.fill(f[0], y - 4, f[0] + 1, y + 5, line);
        graphics.fill(f[2] - 1, y - 4, f[2], y + 5, line);
        String across = withUnit(framedWidth), down = withUnit(framedHeight);
        int middle = (f[0] + f[2]) / 2, half = this.font.width(across) / 2 + 4;
        graphics.fill(middle - half, y - 6, middle + half, y + 7, SewingBox.EDGE);
        Draw.text(graphics, this.font, across, middle - half + 4, y - 3, line);

        graphics.fill(x, f[1], x + 1, f[3], line);
        graphics.fill(x - 4, f[1], x + 5, f[1] + 1, line);
        graphics.fill(x - 4, f[3] - 1, x + 5, f[3], line);
        middle = (f[1] + f[3]) / 2;
        half = this.font.width(down) / 2 + 4;
        graphics.fill(x - 6, middle - half, x + 7, middle + half, SewingBox.EDGE);
        Draw.upwards(graphics, this.font, down, x + 1, middle, line);
    }

    @Override
    protected void paint(SewingBox box) {
        box.wood(0, 0, this.width, top);
        String name = draft.title.isBlank() ? this.title.getString() : words("of", draft.title).getString();
        box.text(this.font.plainSubstrByWidth(name, Math.max(20, this.width - 180)), 8, (top - 8) / 2, SewingBox.CREAM);
        box.field(viewX - 2, viewY - 2, viewWidth + 4, viewHeight + 4, 0xFF1B130C);
        box.linen(panelX, pageY, panelWidth, pageHeight);
        box.tabs(this.font, panelX, pageY, panelWidth, new String[] { Component.translatable(TABS[0]).getString(), Component.translatable(TABS[1]).getString() }, tab);

        int x = panelX + pad, width = panelWidth - 2 * pad;
        String cells = words("stitches", crop[2] - crop[0], crop[3] - crop[1]).getString();
        String size = words("size.blocks", framedLength(0), framedLength(1)).getString();
        if (tab == FRAME) {
            box.text(words("shape").getString(), x, pageY + (compact ? 5 : 9), SewingBox.FAINT);
            box.text(this.font.plainSubstrByWidth(words("margin").getString(), width), x, valueY - 11, SewingBox.FAINT);
            box.field(x + 28, valueY, width - 56, compact ? 16 : 20, 0xFF4A3420);
            int[] bare = { stitched[0] - crop[0], stitched[1] - crop[1], crop[2] - stitched[2], crop[3] - stitched[3] };
            int least = Math.min(Math.min(bare[0], bare[1]), Math.min(bare[2], bare[3])), most = Math.max(Math.max(bare[0], bare[1]), Math.max(bare[2], bare[3]));
            String value = least == most ? words("margin.same", least).getString() : words("margin.range", least, most).getString();
            box.centred(this.font, this.font.plainSubstrByWidth(value, width - 60), x + width / 2, valueY + (compact ? 4 : 6), SewingBox.CREAM);
            box.text(this.font.plainSubstrByWidth(cells, width), x, infoY, SewingBox.INK);
            note(box, "frame.note", x, infoY + 15, width);
        } else {
            box.text(this.font.plainSubstrByWidth(words("longest").getString(), width), x, sizesY - 11, SewingBox.FAINT);
            paintSizes(box, x, width);
            box.text(words("stitch_size").getString(), x, sliderY - 11, SewingBox.FAINT);
            paintSlider(box, x, width);
            box.text(this.font.plainSubstrByWidth(size, width), x, infoY, SewingBox.INK);
            box.text(this.font.plainSubstrByWidth(words("size", Math.round(display.stitchesPerBlock())).getString(), width), x, infoY + 11, SewingBox.INK);
            note(box, "size.note", x, infoY + 27, width);
        }
    }

    /** How long the picture is across (0) or down (1), in blocks. */
    private String framedLength(int way) {
        int wide = crop[2] - crop[0], tall = crop[3] - crop[1];
        return length(way == 0 ? StitchRaster.framedWidth(round, wide, tall) : StitchRaster.framedWidth(round, tall, wide));
    }

    /** A few words of explanation, where there is room for all of them. */
    private void note(SewingBox box, String key, int x, int y, int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : words(key).getString().split(" ")) {
            if (!line.isEmpty() && this.font.width(line + " " + word) > width) {
                lines.add(line);
                line = "";
            }
            line = line.isEmpty() ? word : line + " " + word;
        }
        lines.add(line);
        if (y + lines.size() * 10 > pageY + pageHeight - 4) return;
        for (String written : lines) {
            box.text(written, x, y, SewingBox.FAINT);
            y += 10;
        }
    }

    /** The size buttons: how much of a block, as a picture and a number. */
    private void paintSizes(SewingBox box, int x, int width) {
        int each = (width + 5) / QUARTERS, square = compact ? 18 : 24;
        int now = longest(round, crop);
        for (int i = 1; i <= QUARTERS; i++) {
            int left = x + (i - 1) * each;
            boolean active = sized(i) != null, chosen = Math.abs(blocks(now) - i / 4.0) < CLOSE;
            SewingBox.Look look = chosen ? SewingBox.Look.CHOSEN : SewingBox.Look.WOODEN;
            box.button(this.font, left, sizesY, each - 5, sizeHeight, look, null, "", active);
            int writing = active || chosen ? look.writing : look.writing & 0xFFFFFF | 0x50000000;
            int sx = left + (each - 5 - square) / 2, sy = sizesY + (compact ? 4 : 5), part = square * i / QUARTERS;
            box.outline(sx, sy, square, square, look.writing & 0xFFFFFF | (active || chosen ? 0x90000000 : 0x40000000));
            box.rect(sx, sy + square - part, part, part, writing);
            box.centred(this.font, fraction(i * 4), left + (each - 5) / 2, sizesY + sizeHeight - 12, writing);
        }
    }

    private void paintSlider(SewingBox box, int x, int width) {
        box.rect(x + 6, sliderY + 10, width - 12, 3, SewingBox.EDGE);
        for (int i = 0; i < DisplaySettings.SIZES; i++) box.rect(x + 6 + i * (width - 13) / (DisplaySettings.SIZES - 1), sliderY + 6, 1, 11, SewingBox.EDGE);
        int knob = x + display.step() * (width - 13) / (DisplaySettings.SIZES - 1);
        box.rect(knob + 1, sliderY, 10, 22, SewingBox.WOOD[5]);
        box.rect(knob, sliderY + 1, 12, 20, SewingBox.WOOD[5]);
        box.rect(knob + 1, sliderY + 1, 10, 20, SewingBox.WOOD[3]);
        box.rect(knob + 1, sliderY + 1, 10, 1, 0xFFE2C38C);
        box.rect(knob + 1, sliderY + 20, 10, 1, SewingBox.WOOD[1]);
        for (int k = 8; k <= 14; k += 3) box.rect(knob + 3, sliderY + k - 1, 6, 1, SewingBox.WOOD[0]);
        String bolder = words("bolder").getString();
        box.text(words("finer").getString(), x, sliderY + 25, SewingBox.FAINT);
        box.text(bolder, x + width - this.font.width(bolder), sliderY + 25, SewingBox.FAINT);
    }

    // ---------------------------------------------------------------- mouse and keys

    private boolean inView(double x, double y) {
        return x >= viewX && y >= viewY && x < viewX + viewWidth && y < viewY + viewHeight;
    }

    private void slideTo(double mouseX) {
        int width = panelWidth - 2 * pad;
        int step = (int) Math.round((mouseX - panelX - pad - 6) * (DisplaySettings.SIZES - 1) / (width - 13));
        step = Math.max(0, Math.min(DisplaySettings.SIZES - 1, step));
        if (step != display.step()) change(display.withStep(step), round);
    }

    @Override
    protected boolean pressed(double x, double y, int button) {
        this.setFocused(null);
        if (button != LEFT) return false;
        if (tab == SIZE && x >= panelX && y >= sliderY - 2 && y < sliderY + 24) {
            sliding = true;
            slideTo(x);
            return true;
        }
        if (tab != FRAME || !inView(x, y)) return false;
        // (the picture may still be on its way to its place: it is taken hold of where it should be)
        middleX = toMiddleX;
        middleY = toMiddleY;
        zoom = toZoom;
        int grip = gripUnder(x, y);
        if (grip >= 0) {
            pulling = true;
            pullX = GRIPS[grip][0];
            pullY = GRIPS[grip][1];
        } else {
            moving = true;
            movedX = movedY = 0;
        }
        return true;
    }

    @Override
    protected boolean dragged(double x, double y, double dragX, double dragY) {
        if (sliding) {
            slideTo(x);
            return true;
        }
        if (pulling) {
            pull(x, y);
            return true;
        }
        if (moving) {
            double cell = zoom * StitchRaster.CELL;
            movedX -= dragX * guiScale / cell;
            movedY -= dragY * guiScale / cell;
            int byX = (int) movedX, byY = (int) movedY;
            if (byX != 0 || byY != 0) {
                movedX -= byX;
                movedY -= byY;
                moveFrame(byX, byY);
                // the frame stays where it is on the screen; the cloth goes along with the mouse
                aim();
                middleX = toMiddleX;
                middleY = toMiddleY;
            }
            return true;
        }
        return false;
    }

    /** Puts the sides that are held at the mouse. A round frame grows and shrinks around its middle. */
    private void pull(double mouseX, double mouseY) {
        double clothX = middleX + (mouseX - viewX - viewWidth / 2.0 - 6) * guiScale / zoom, clothY = middleY + (mouseY - viewY - viewHeight / 2.0 - 6) * guiScale / zoom;
        int[] c = crop.clone();
        int least = StitchRaster.MIN_CROP;
        if (round) {
            double x = clothX - (c[0] + c[2]) * StitchRaster.CELL / 2.0, y = clothY - (c[1] + c[3]) * StitchRaster.CELL / 2.0;
            int wanted = (int) Math.round(2 * (pullX != 0 ? pullX * x : pullY * y));
            int best = 0, off = Integer.MAX_VALUE;
            int wide = c[2] - c[0], tall = c[3] - c[1];
            int from = -(Math.min(wide, tall) - least) / 2, to = Math.min(Math.min(c[0], c[1]), Math.min(CELLS - c[2], CELLS - c[3]));
            for (int out = Math.min(0, from); out <= Math.max(0, to); out++) {
                int distance = Math.abs(StitchRaster.framedWidth(true, wide + 2 * out, tall + 2 * out) - wanted);
                if (distance < off) {
                    off = distance;
                    best = out;
                }
            }
            if (best == 0) return;
            setSides(c[0] - best, c[1] - best, c[2] + best, c[3] + best);
            return;
        }
        int x = (int) Math.round(clothX / StitchRaster.CELL), y = (int) Math.round(clothY / StitchRaster.CELL);
        if (pullX < 0) c[0] = Math.max(0, Math.min(c[2] - least, x));
        if (pullX > 0) c[2] = Math.min(CELLS, Math.max(c[0] + least, x));
        if (pullY < 0) c[1] = Math.max(0, Math.min(c[3] - least, y));
        if (pullY > 0) c[3] = Math.min(CELLS, Math.max(c[1] + least, y));
        if (!java.util.Arrays.equals(c, crop)) setSides(c[0], c[1], c[2], c[3]);
    }

    @Override
    protected void released(double x, double y) {
        if (!pulling && !moving && !sliding) return;
        pulling = moving = sliding = false;
        aim();
    }

    @Override
    protected boolean scrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || pulling || moving) return false;
        // the wheel over the picture: more or less cloth, or bigger and smaller stitches
        if (tab == FRAME && inView(x, y)) letOut((int) Math.signum(scrollY));
        else if (tab == SIZE) change(display.withStep(display.step() + (int) Math.signum(scrollY)), round);
        else return false;
        return true;
    }

    @Override
    protected boolean typed(int key, boolean shift, boolean control) {
        int dx = key == KEY_LEFT ? -1 : key == KEY_RIGHT ? 1 : 0, dy = key == KEY_UP ? -1 : key == KEY_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return super.typed(key, shift, control);
        if (tab == FRAME) moveFrame(dx * (shift ? 8 : 1), dy * (shift ? 8 : 1));
        else change(display.withStep(display.step() + dx - dy), round);
        return true;
    }

    @Override
    public void removed() {
        if (clothTexture != null) clothTexture.close();
        if (framedTexture != null) framedTexture.close();
        clothTexture = framedTexture = null;
        framedStale = true;
        closeBox();
        super.removed();
    }
}
