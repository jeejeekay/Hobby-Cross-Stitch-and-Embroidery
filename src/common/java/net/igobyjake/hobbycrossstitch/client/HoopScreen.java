package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.network.ModNetwork;
import net.igobyjake.hobbycrossstitch.pattern.Floss;
import net.igobyjake.hobbycrossstitch.pattern.FlossPalette;
import net.igobyjake.hobbycrossstitch.pattern.OxsFormat;
import net.igobyjake.hobbycrossstitch.pattern.PatternDraft;
import net.igobyjake.hobbycrossstitch.pattern.StitchLine;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The stitching screen you get by using a hoop.
 *
 * <p>It looks like a sewing box. On the left the tools (stitch, line, unpick, pick a colour, undo), a little map of
 * the cloth and the zoom. Next to them the hoop, showing a part of the 256x256 cloth: the arrows on its four
 * sides, the arrow keys, the mouse wheel and the map move it over the cloth. Whatever the tool, right click
 * unpicks and middle click picks up the colour under the cursor. Lines are dragged from one cell corner to another.
 *
 * <p>On the right a page with tabs: the picture or PDF the player works from (wheel to zoom, drag to move), all
 * the threads there are, and the piece itself (name, hoop shape, saving, moving the stitches, starting over).
 * Along the bottom, always in reach, the cards with the threads in use.
 *
 * <p>The cloth is drawn in whole screen pixels: every cloth pixel is the same number of screen
 * pixels, so each cell is exactly 4x4 of them and the weave lines up with the stitches.
 */
public class HoopScreen extends SewingScreen {
    private enum Tool { STITCH, LINE, UNPICK, PICK }

    private static final int PATTERN = 0, THREADS = 1, PIECE = 2;

    private static final Identifier CLOTH_TEXTURE = HobbyCrossStitch.id("dynamic/hoop_cloth");
    private static final Identifier RING_TEXTURE = HobbyCrossStitch.id("dynamic/hoop_ring");

    private static final int SIZE = PatternDraft.SIZE;
    /** One square of the chart grid: the arrows move the hoop, or the stitches, this far. */
    private static final int GRID = 10;
    /** Scrolled all the way up, the hoop shows this many cells above the cloth: the strip with the grid numbers. */
    private static final int HEADER = GRID;
    private static final String WIDEST = String.valueOf(SIZE - SIZE % GRID);
    /** Zoomed all the way in, the hoop still shows at least this many cells across. */
    private static final int MIN_VIEW = 16;
    /** How far a slide can lag behind, in cells (more than this and it jumps the rest). */
    private static final int SLIDE_LIMIT = 2 * GRID;
    /** Cells of cloth drawn around the hoop's view while sliding. */
    private static final int SLIDE_MARGIN = 2 * SLIDE_LIMIT;
    /** How quickly a slide settles: the distance left shrinks to about a third every this many milliseconds. */
    private static final double SLIDE_MILLIS = 60;
    private static final int KEY_Z = key("z"), KEY_ENTER = key("enter"), KEY_PAD_ENTER = key("keypad.enter");
    // mouse buttons are not numbered 0, 1, 2 any more, so always go through the game's own names
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private static final int MIDDLE = InputConstants.MOUSE_BUTTON_MIDDLE;
    private static final int MARGIN = 4;
    /** Thickness of the hoop drawn around the cloth. */
    private static final int HOOP = 6;
    /** The arrows are part of the hoop: they reach this far out from the cloth, over the hoop's wood. */
    private static final int ARROW = 15;
    private static final int ARROW_LENGTH = 30;
    /** One thread in the "all threads" grid, and one line of what a search finds. */
    private static final int SHELF = 13;
    private static final int CARD = 32, CARD_STEP = 35;
    private static final int MAX_MATCHES = 200;
    private static final int MAX_RECENT = 32;
    private static final int MAX_UNDO = 40;
    /** The threads on the cards along the bottom, newest first. Kept for the whole play session so every hoop offers them. */
    private static final List<Floss> RECENT = new ArrayList<>();
    /** How far along each variegated thread the stitcher is, by thread code. Kept for the play session. */
    static final Map<String, Long> VARIEGATED_USED = new HashMap<>();
    /** Which of {@link FlossPalette#CHANGE_LENGTHS} is chosen. */
    private static int changeLengthChoice = 2;
    /** Zoom, in screen pixels per cloth pixel more (+) or fewer (-) than the size that shows 64 cells. Kept for the play session. */
    private static int zoom;

    /** Which page is open, and which kind of thread it shows. Kept for the play session. */
    private static int tab = PATTERN, threadKind;

    private final InteractionHand hand;
    /** Round hoop or square: chosen on this screen and kept on the hoop. */
    boolean round;
    private final PatternDraft draft;
    /** One Undo step: the cloth as it was, and how far along each variegated thread was at that moment. */
    private record UndoStep(PatternDraft cloth, Map<String, Long> threads) {}

    private final Deque<UndoStep> undo = new ArrayDeque<>();
    private final long[] stitchedAt = new long[PatternDraft.CELLS];
    /** The part of the cloth the hoop shows, as pixels (sized for {@link #view}). */
    private int[] pixels = new int[0];
    /** While sliding: the cloth around the view, drawn once, then cut from with the slide's offset each frame. */
    private int[] slidePixels = new int[0];
    private final ReferenceView reference = new ReferenceView();

    Floss color;
    private Tool tool = Tool.STITCH;
    private String colorText = "";
    private List<Floss> matches = List.of();

    private @Nullable PixelTexture clothTexture;
    private @Nullable PixelTexture ringTexture;
    private boolean clothDirty = true;
    private boolean animating;
    private int lastTwinkle = StitchRaster.NO_TWINKLE;
    private int ringSize, ringLeft, ringTop;

    /** How many cells across (and down) the hoop shows: 64 before zooming. */
    int view = PatternDraft.VIEW;
    /** The top left cell of the part of the cloth the hoop shows. They go below 0 to show the numbered strips above and beside the cloth. */
    int viewX, viewY;
    /** How many cells the strip beside the cloth is wide: room for three figures at this zoom. */
    int sideHeader = HEADER;
    /** Where the hoop can sit, across and down (see {@link #stops}). */
    private int[] stopsX = { 0 }, stopsY = { 0 };
    /** The cell the hoop should be centred on when it is first laid out. */
    private int startX, startY;
    private boolean placed;
    /**
     * The smooth slide, in cloth pixels: how far from its real place the cloth is drawn right now.
     * The hoop's slide moves the guide lines too; the stitches' slide (after moving them) does not.
     */
    double viewSlideX, viewSlideY, stitchSlideX, stitchSlideY;
    private long lastSlideMillis;
    private int drawnSlideX = Integer.MIN_VALUE, drawnSlideY = Integer.MIN_VALUE;

    // Layout, worked out in init(). "Px" values are real screen pixels, the rest are GUI units.
    int guiScale = 1;
    /** Screen pixels per cloth pixel; a cell is four of these. */
    int texel = 1;
    int cellPx, clothPx, originPxX, originPxY;
    int clothX, clothY, clothSize;
    /** The square there is room for the hoop in. */
    int areaPx, areaX, areaY, areaSize;
    /** Small window: smaller tools without names, smaller cards. */
    private boolean compact;
    private int top, barY, railWidth, mapX, mapY, mapSize;
    private int panelX, panelWidth, pageY, pageHeight, pad;
    private int viewerX, viewerY, viewerWidth, viewerHeight;
    private int cardsX, cardsShown, cardHeight, firstCard;
    private int shelfY, shelfColumns, shelfRows, shelfScroll;
    private int pieceLabelY, infoY;
    /** The threads of the chosen kind in the order the grid shows them, column by column: each column a hue from light to dark. */
    private List<Floss> shelf = List.of();
    private String info = "";
    private @Nullable EditBox titleBox;
    private @Nullable EditBox colorBox;
    private @Nullable Tile changeLength, previousPage, nextPage;
    private String shownTitle = "", shownPage = "", shownFile = "";

    // what the mouse is in the middle of doing
    private int strokeButton = -1;
    /** The stroke in progress takes stitches out. */
    private boolean unpicking;
    private int lastCellX, lastCellY;
    private @Nullable UndoStep beforeStroke;
    private int lineStartX = -1, lineStartY = -1;
    private boolean panning;
    private boolean draggingMap;

    /** True while one of our own sub screens (file list, "are you sure") is in front, so this screen is coming back. */
    private boolean keepAlive;
    /** True once the cloth has been taken off the hoop: nothing more may be sent. */
    private boolean takenOff;
    private boolean released;
    private String status = "";
    private long statusUntil;

    public HoopScreen(InteractionHand hand, boolean round, StitchPattern pattern) {
        super(Component.translatable("gui.hobbycrossstitch.hoop.title"), "hoop_box");
        this.hand = hand;
        this.round = round;
        this.draft = pattern.toDraft();
        rememberColors();
        this.color = RECENT.isEmpty() ? FlossPalette.BLACK : RECENT.get(0);
        // start over the stitching if there is any, else in the middle of the cloth
        int[] bounds = draft.bounds();
        startX = bounds == null ? SIZE / 2 : (bounds[0] + bounds[2]) / 2;
        startY = bounds == null ? SIZE / 2 : (bounds[1] + bounds[3]) / 2;
    }

    /**
     * Where the hoop can sit along one side: every grid square (lined up with the grid lines, which
     * are every ten cells from the cloth's edge), plus the far edge of the cloth; the last move to it
     * can be a little longer. {@code first} is the lowest place: 0, or above the cloth for the numbers.
     */
    private static int[] stops(int first, int max) {
        List<Integer> list = new ArrayList<>();
        list.add(first);
        for (int at = first < 0 ? 0 : (first / GRID + 1) * GRID; at <= max - GRID; at += GRID) list.add(at);
        if (max > list.get(list.size() - 1)) list.add(max);
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int nearestStop(int value, int[] stops) {
        int best = stops[0];
        for (int stop : stops) if (Math.abs(stop - value) < Math.abs(best - value)) best = stop;
        return best;
    }

    /** The next place the hoop can sit from {@code value} in direction {@code direction} (-1, 0 or 1). */
    private static int nextStop(int value, int direction, int[] stops) {
        if (direction > 0) {
            for (int stop : stops) if (stop > value) return stop;
            return stops[stops.length - 1];
        }
        if (direction < 0) {
            for (int i = stops.length - 1; i >= 0; i--) if (stops[i] < value) return stops[i];
            return stops[0];
        }
        return value;
    }

    /** Opens the screen for the hoop the player holds in that hand. */
    public static void open(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        ItemStack stack = minecraft.player.getItemInHand(hand);
        StitchPattern pattern = PieceData.pattern(stack);
        Draw.open(new HoopScreen(hand, PieceData.isRound(stack), pattern == null ? StitchPattern.EMPTY : pattern));
    }

    private int clampX(int value) {
        return Math.max(-sideHeader, Math.min(SIZE - view, value));
    }

    private int clampY(int value) {
        return Math.max(-HEADER, Math.min(SIZE - view, value));
    }

    /** Puts the piece's own colours in the recent list (a variegated thread once, not shade by shade). */
    private void rememberColors() {
        for (Floss floss : draft.palette) {
            if (RECENT.size() >= MAX_RECENT) break;
            Floss thread = threadOf(floss);
            if (!RECENT.contains(thread)) RECENT.add(thread);
        }
    }

    /** The thread a stitch was made with: for a shade of a variegated thread, the thread itself. */
    private static Floss threadOf(Floss floss) {
        if (FlossPalette.variegatedStops(floss.code()) != null) {
            Floss thread = FlossPalette.byCode(floss.code());
            if (thread != null) return thread;
        }
        return floss;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        keepAlive = false;
        released = false;
        super.init();
        guiScale = Math.max(1, (int) Math.round((double) this.minecraft.getWindow().getGuiScale()));
        compact = this.height < 330 || this.width < 560;
        top = compact ? 22 : 24;
        barY = this.height - (compact ? 30 : 46);
        railWidth = compact ? 28 : 42;
        int railRight = MARGIN + railWidth;
        int panelLeast = Math.max(120, this.width * 44 / 100);
        // the hoop's square: as big as there is room for, with every cloth pixel a whole number of screen pixels
        int roomHigh = barY - top - 2 * ARROW - 2, roomWide = this.width - railRight - MARGIN - 2 * ARROW - 2 - panelLeast - 2 * MARGIN;
        areaSize = Math.max(32, Math.min(roomHigh, roomWide));
        areaPx = areaSize * guiScale;
        int baseTexel = Math.max(1, (int) Math.round((double) areaPx / (PatternDraft.VIEW * StitchRaster.CELL)));
        // zooming changes the size of a cloth pixel by one screen pixel a step, so the hoop shows more or fewer cells
        int maxTexel = Math.max(1, areaPx / (MIN_VIEW * StitchRaster.CELL));
        texel = Math.max(1, Math.min(maxTexel, baseTexel + zoom));
        zoom = texel - baseTexel;
        cellPx = StitchRaster.CELL * texel;
        int oldView = view;
        // (an even number of cells, so that the middle of the hoop is on a corner of one)
        view = Math.max(2, Math.min(SIZE, areaPx / cellPx) / 2 * 2);
        clothPx = view * cellPx;
        panelWidth = Math.max(panelLeast, this.width - railRight - MARGIN - 2 * ARROW - 2 - areaSize - 3 * MARGIN);
        panelX = this.width - MARGIN - panelWidth;
        areaX = railRight + (panelX - railRight - areaSize) / 2;
        areaY = top + (barY - top - areaSize) / 2;
        originPxX = areaX * guiScale + (areaPx - clothPx) / 2;
        originPxY = areaY * guiScale + (areaPx - clothPx) / 2;
        clothX = originPxX / guiScale;
        clothY = originPxY / guiScale;
        clothSize = (clothPx + guiScale - 1) / guiScale;
        sideHeader = Math.max(HEADER, ((this.font.width(WIDEST) + 6) * guiScale + cellPx - 1) / cellPx);
        stopsX = stops(-sideHeader, SIZE - view);
        stopsY = stops(-HEADER, SIZE - view);
        // keep the same middle when the zoom changes (or start over the stitching)
        int middleX = placed ? Math.max(0, viewX + oldView / 2) : startX, middleY = placed ? Math.max(0, viewY + oldView / 2) : startY;
        if (!placed || oldView != view) {
            boolean atNumbers = placed && viewY < 0, atSideNumbers = placed && viewX < 0;
            viewX = atSideNumbers ? -sideHeader : nearestStop(middleX - view / 2, stopsX);
            viewY = atNumbers ? -HEADER : nearestStop(middleY - view / 2, stopsY);
            // the numbered strips are only for when they are asked for
            if (!atSideNumbers && viewX < 0) viewX = stopsX[1];
            if (!atNumbers && viewY < 0) viewY = stopsY[1];
            viewSlideX = viewSlideY = stitchSlideX = stitchSlideY = 0;
            clothDirty = true;
        }
        placed = true;
        initTools(maxTexel);
        initThreadCards();
        pageY = top + 24;
        pageHeight = Math.max(20, barY - MARGIN - pageY);
        pad = compact ? 6 : 9;
        titleBox = null;
        colorBox = null;
        previousPage = nextPage = null;
        viewerWidth = viewerHeight = 0;
        int each = panelWidth / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int page = i;
            tile(Component.translatable(TABS[i]), null, panelX + i * each, pageY - 20, i < TABS.length - 1 ? each - 2 : panelWidth - i * each, 20, null, () -> openTab(page)).unpainted();
        }
        if (tab == PATTERN) initPatternPage();
        else if (tab == THREADS) initThreadsPage();
        else initPiecePage();

        ensureTextures();
    }

    private static final String[] TABS = { "gui.hobbycrossstitch.hoop.tab.pattern", "gui.hobbycrossstitch.hoop.tab.threads", "gui.hobbycrossstitch.hoop.tab.piece" };

    private static Component words(String key, Object... values) {
        return Component.translatable("gui.hobbycrossstitch.hoop." + key, values);
    }

    private static String tip(String key) {
        return "gui.hobbycrossstitch.hoop." + key + ".tooltip";
    }

    private void openTab(int page) {
        tab = page;
        this.rebuildWidgets();
    }

    /** The bar along the top, the tools on the left, and the arrows on the hoop. */
    private void initTools(int maxTexel) {
        int buttonHeight = compact ? 18 : 20, takeOff = Math.max(compact ? 84 : 102, this.font.width(words("take_off")) + 12);
        tile(words("done"), null, this.width - MARGIN - takeOff - 60, 2, 56, buttonHeight, tip("done"), this::onClose);
        tile(words("take_off"), null, this.width - MARGIN - takeOff, 2, takeOff, buttonHeight, tip("take_off"), this::takeOff).look(SewingBox.Look.GREEN);

        // an arrow on each side of the hoop: moves the hoop a grid square, or with Shift moves the stitches
        int left = originPxX / guiScale, up = originPxY / guiScale, size = clothPx / guiScale, middle = (size - ARROW_LENGTH) / 2;
        arrow("<", left - ARROW, up + middle, ARROW, ARROW_LENGTH, -1, 0);
        arrow(">", left + size, up + middle, ARROW, ARROW_LENGTH, 1, 0);
        arrow("^", left + middle, up - ARROW, ARROW_LENGTH, ARROW, 0, -1);
        arrow("v", left + middle, up + size, ARROW_LENGTH, ARROW, 0, 1);

        int width = compact ? 20 : 28, height = compact ? 20 : 22, step = compact ? 22 : 36;
        int x = MARGIN + (railWidth - width) / 2, y = top + MARGIN + 4;
        for (Tool each : Tool.values()) {
            String name = each.name().toLowerCase(Locale.ROOT);
            Tile tile = tile(words("tool." + name), name.equals("stitch") ? "needle" : name, x, y, width, height, tip("tool." + name), () -> tool = each).chosenWhen(() -> tool == each);
            if (!compact) tile.under(words("tool." + name).getString());
            y += step;
        }
        Tile undoing = tile(words("undo"), "undo", x, y, width, height, tip("undo"), this::undo);
        if (!compact) undoing.under(words("undo").getString());
        y += step;
        mapSize = compact ? 24 : 30;
        mapX = MARGIN + (railWidth - mapSize) / 2;
        mapY = y + 9;
        int small = compact ? 13 : 18, zoomY = mapY + mapSize + 4;
        tile(Component.literal("-"), "minus", MARGIN + railWidth / 2 - small - 1, zoomY, small, compact ? 14 : 16, tip("zoom_out"), () -> changeZoom(-1)).active(texel > 1 && view < SIZE);
        tile(Component.literal("+"), "plus", MARGIN + railWidth / 2 + 1, zoomY, small, compact ? 14 : 16, tip("zoom_in"), () -> changeZoom(1)).active(view > MIN_VIEW && texel < maxTexel);
    }

    private void arrow(String label, int x, int y, int width, int height, int dx, int dy) {
        tile(Component.literal(label), null, x, y, width, height, tip("scroll"), () -> {
            if (Draw.shiftDown()) moveStitches(dx, dy);
            else step(dx, dy);
        }).unpainted();
    }

    /** The bar along the bottom: the thread in use, and a card for each of the others lately in use. */
    private void initThreadCards() {
        cardHeight = compact ? 24 : 37;
        cardsX = compact ? 112 : 142;
        cardsShown = Math.max(1, (this.width - MARGIN - 4 - cardsX) / CARD_STEP);
        firstCard = Math.max(0, Math.min(firstCard, RECENT.size() - cardsShown));
        // only shown while a variegated thread is chosen: how long it takes to change colour
        changeLength = tile(changeLengthLabel(), null, compact ? 34 : 50, compact ? barY + 15 : barY + 23, compact ? 72 : 84, compact ? 13 : 16, tip("change_length"), () -> {
            changeLengthChoice = (changeLengthChoice + 1) % FlossPalette.CHANGE_LENGTHS.length;
            if (changeLength != null) changeLength.button.setMessage(changeLengthLabel());
        });
    }

    private void initPatternPage() {
        int x = panelX + pad, width = panelWidth - 2 * pad, y = pageY + (compact ? 5 : 7), right = x + width;
        boolean narrow = width < 180;
        int open = narrow ? 46 : 62, fit = narrow ? 28 : 40, turn = narrow ? 14 : 18;
        tile(words("reference"), null, x, y, open, 18, tip("reference"),
                () -> openPicker(Component.translatable("gui.hobbycrossstitch.files.reference"), ModFolders.reference(), ReferenceLoader.EXTENSIONS, reference::open));
        tile(words("fit"), null, right - fit, y, fit, 18, tip("fit"), reference::fit);
        nextPage = tile(words("next_page"), "right", right - fit - 6 - turn, y, turn, 18, null, () -> reference.turnPage(1));
        previousPage = tile(words("previous_page"), "left", right - fit - 6 - 2 * turn - (narrow ? 2 : 42), y, turn, 18, null, () -> reference.turnPage(-1));
        viewerX = x;
        viewerY = y + 24;
        viewerWidth = width;
        viewerHeight = Math.max(0, pageY + pageHeight - pad + 1 - viewerY);
    }

    private void initThreadsPage() {
        int x = panelX + pad, width = panelWidth - 2 * pad, y = pageY + (compact ? 5 : 9), height = compact ? 16 : 20;
        colorBox = new EditBox(this.font, x + 5, y + (height - 8) / 2, width - 10, 10, words("color"));
        colorBox.setBordered(false);
        colorBox.setMaxLength(32);
        colorBox.setTextColor(SewingBox.CREAM);
        colorBox.setValue(colorText);
        Component hint = words("color.find");
        colorBox.setHint((this.font.width(hint) > width - 10 ? words("color.find.short") : hint).copy().withStyle(ChatFormatting.GRAY));
        colorBox.setResponder(text -> {
            colorText = text;
            matches = FlossPalette.search(text, MAX_MATCHES);
            shelfScroll = 0;
            stale = true;
        });
        this.addRenderableWidget(colorBox);
        matches = FlossPalette.search(colorText, MAX_MATCHES);
        y += height + 5;
        String[] kinds = { "solid", "variegated", "metallic" };
        for (int i = 0; i < kinds.length; i++) {
            int kind = i, gap = compact ? 1 : 4, each = (width + gap) / kinds.length;
            tile(words("kind." + kinds[i]), null, x + i * each, y, each - gap, compact ? 14 : 18, null, () -> {
                threadKind = kind;
                shelfScroll = 0;
                if (colorBox != null) colorBox.setValue("");
                fillShelf();
            }).chosenWhen(() -> threadKind == kind && matches.isEmpty());
        }
        shelfY = y + (compact ? 18 : 24);
        shelfColumns = Math.max(1, (width - 8) / SHELF);
        shelfRows = Math.max(1, (pageY + pageHeight - 5 - shelfY) / SHELF);
        fillShelf();
    }

    private void fillShelf() {
        List<Floss> kind = new ArrayList<>();
        for (Floss floss : FlossPalette.all()) {
            int is = floss.metallic() ? 2 : FlossPalette.variegatedStops(floss.code()) != null ? 1 : 0;
            if (is == threadKind) kind.add(floss);
        }
        if (threadKind == 0) {
            // by hue, with the greys at the end
            kind.sort(Comparator.comparingDouble(HoopScreen::hue));
            int rows = (kind.size() + shelfColumns - 1) / shelfColumns;
            for (int from = 0; from < kind.size(); from += rows) {
                kind.subList(from, Math.min(kind.size(), from + rows)).sort(Comparator.comparingInt(HoopScreen::brightness).reversed());
            }
        }
        shelf = kind;
        scrollShelf(0);
    }

    private static int brightness(Floss floss) {
        return (floss.rgb() >> 16 & 0xFF) * 30 + (floss.rgb() >> 8 & 0xFF) * 59 + (floss.rgb() & 0xFF) * 11;
    }

    /** Where a colour is on the colour wheel (0 to 1, from red), or 2 for one with hardly any colour in it. */
    private static double hue(Floss floss) {
        int r = floss.rgb() >> 16 & 0xFF, g = floss.rgb() >> 8 & 0xFF, b = floss.rgb() & 0xFF;
        int most = Math.max(r, Math.max(g, b)), spread = most - Math.min(r, Math.min(g, b));
        if (spread < 22) return 2;
        double at = most == r ? (double) (g - b) / spread : most == g ? 2 + (double) (b - r) / spread : 4 + (double) (r - g) / spread;
        // (starting a little before red, so that pinks and reds are not at opposite ends)
        return (at / 6 + 1.08) % 1;
    }

    /** How many rows the grid has in all, or how many lines the search found. */
    private int shelfLength() {
        return colorText.isBlank() ? (shelf.size() + shelfColumns - 1) / shelfColumns : matches.size();
    }

    private void scrollShelf(int by) {
        int to = Math.max(0, Math.min(shelfScroll + by, shelfLength() - shelfRows));
        if (to == shelfScroll) return;
        shelfScroll = to;
        stale = true;
    }

    /** The thread at a place on the "all threads" page, or null. */
    private @Nullable Floss shelfAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - panelX - pad, y = (int) Math.floor(mouseY) - shelfY;
        if (tab != THREADS || x < 0 || y < 0 || y >= shelfRows * SHELF || x >= panelWidth - 2 * pad - 8) return null;
        int row = y / SHELF + shelfScroll, column = x / SHELF;
        if (!colorText.isBlank()) return row < matches.size() ? matches.get(row) : null;
        int index = shelfIndex(row, column);
        return index >= 0 ? shelf.get(index) : null;
    }

    private int shelfIndex(int row, int column) {
        int rows = (shelf.size() + shelfColumns - 1) / shelfColumns;
        if (column >= shelfColumns || row >= rows) return -1;
        int index = threadKind == 0 ? column * rows + row : row * shelfColumns + column;
        return index < shelf.size() ? index : -1;
    }

    private void initPiecePage() {
        int x = panelX + pad, width = panelWidth - 2 * pad, half = width / 2 - 3, high = compact ? 16 : 20;
        int step = compact ? 21 : 40, y = pageY + (compact ? 6 : 20);
        pieceLabelY = y - 11;
        titleBox = new EditBox(this.font, x + 5, y + 5, width - 10, 10, words("name"));
        titleBox.setBordered(false);
        titleBox.setMaxLength(PatternDraft.MAX_TITLE_LENGTH);
        titleBox.setTextColor(SewingBox.CREAM);
        titleBox.setValue(draft.title);
        titleBox.setHint(words("name").copy().withStyle(ChatFormatting.GRAY));
        titleBox.setResponder(text -> draft.title = text);
        this.addRenderableWidget(titleBox);
        y += step - (compact ? 0 : 3);
        tile(words("shape.square"), "square", x, y, half, high, tip("shape"), () -> setShape(false)).named().chosenWhen(() -> !round);
        tile(words("shape.round"), "round", x + half + 6, y, half, high, tip("shape"), () -> setShape(true)).named().chosenWhen(() -> round);
        y += step;
        tile(words("save"), "save", x, y, half, high, tip("save"), this::saveFile).named();
        tile(words("load"), "open", x + half + 6, y, half, high, tip("load"),
                () -> openPicker(Component.translatable("gui.hobbycrossstitch.files.patterns"), ModFolders.patterns(), List.of(OxsFormat.EXTENSION), this::loadPattern)).named();
        y += step;
        String[] icons = { "left", "up", "down", "right" };
        int[][] ways = { { -1, 0 }, { 0, -1 }, { 0, 1 }, { 1, 0 } };
        int from = compact ? x + width - 4 * 24 + 4 : x;
        for (int i = 0; i < icons.length; i++) {
            int[] way = ways[i];
            tile(words("move." + icons[i]), icons[i], from + i * (compact ? 24 : 26), y, compact ? 20 : 24, high, tip("move"), () -> moveStitches(way[0], way[1]));
        }
        infoY = y + high + (compact ? 5 : 10);
        info = "";
        tile(words("reset"), "trash", x, pageY + pageHeight - high - (compact ? 5 : 8), width, high, tip("reset"), this::askReset).named().look(SewingBox.Look.RED);
    }

    // ---------------------------------------------------------------- painting the box

    @Override
    protected void paint(SewingBox box) {
        int x = panelX + pad, width = panelWidth - 2 * pad;
        box.wood(0, 0, this.width, top);
        String name = draft.title.isBlank() ? this.title.getString() : draft.title;
        box.text(this.font.plainSubstrByWidth(name, Math.max(20, this.width - 190)), 8, (top - 8) / 2, SewingBox.CREAM);
        box.wood(MARGIN, top + MARGIN, railWidth, 5 * (compact ? 22 : 36) + (compact ? 6 : 4));
        box.field(mapX - 1, mapY - 1, mapSize + 2, mapSize + 2, StitchRaster.CLOTH);

        box.linen(panelX, pageY, panelWidth, pageHeight);
        String[] names = new String[TABS.length];
        for (int i = 0; i < names.length; i++) names[i] = Component.translatable(TABS[i]).getString();
        if (this.font.width(names[THREADS]) > panelWidth / TABS.length - 6) names[THREADS] = words("tab.threads.short").getString();
        box.tabs(this.font, panelX, pageY, panelWidth, names, tab);

        if (tab == PATTERN) {
            box.field(viewerX - 1, viewerY - 1, viewerWidth + 2, viewerHeight + 2, 0xFFF7F1E2);
            boolean pages = reference.pageCount() > 1;
            if (pages && previousPage != null && nextPage != null) {
                int left = previousPage.button.getX() + previousPage.button.getWidth(), right = nextPage.button.getX();
                if (right - left > 30) box.centred(this.font, shownPage, (left + right) / 2, viewerY - 19, SewingBox.INK);
            }
            int nameX = x + 68, nameWidth = (pages && previousPage != null ? previousPage.button.getX() : x + width - 44) - nameX - 4;
            if (nameWidth > 20) box.text(this.font.plainSubstrByWidth(reference.name(), nameWidth), nameX, viewerY - 19, SewingBox.FAINT);
        } else if (tab == THREADS) {
            box.field(x, pageY + (compact ? 5 : 9), width, compact ? 16 : 20, 0xFF4A3420);
            paintShelf(box, x, width);
        } else {
            box.field(x, titleBox == null ? pieceLabelY + 11 : titleBox.getY() - 5, width, compact ? 16 : 18, 0xFF4A3420);
            if (compact) {
                box.text(this.font.plainSubstrByWidth(words("move.short").getString(), width - 104), x, infoY - 17, SewingBox.FAINT);
            } else {
                box.text(words("name").getString(), x, pieceLabelY, SewingBox.FAINT);
                box.text(words("shape").getString(), x, pieceLabelY + 37, SewingBox.FAINT);
                box.text(words("file").getString(), x, pieceLabelY + 77, SewingBox.FAINT);
                box.text(words("move").getString(), x, pieceLabelY + 117, SewingBox.FAINT);
            }
        }

        // the threads in use, along the bottom
        box.wood(0, barY, this.width, this.height - barY);
        int size = compact ? 22 : 36, textX = 8 + size + 6, room = cardsX - 6 - textX;
        box.swatch(8, barY + (compact ? 4 : 5), size, color);
        boolean variegated = FlossPalette.variegatedStops(color.code()) != null;
        String code = (FlossPalette.byCode(color.code()) != null ? "DMC " : "") + color.code();
        box.text(this.font.plainSubstrByWidth(code, room), textX, barY + (compact ? 5 : 10), SewingBox.CREAM);
        if (!variegated) box.text(this.font.plainSubstrByWidth(color.name(), room), textX, barY + (compact ? 16 : 22), SewingBox.SOFT);
        for (int i = 0; i < cardsShown && firstCard + i < RECENT.size(); i++) {
            Floss floss = RECENT.get(firstCard + i);
            box.card(this.font, cardsX + i * CARD_STEP, barY + (compact ? 3 : 5), CARD, cardHeight, floss, floss.equals(color));
        }
    }

    private void paintShelf(SewingBox box, int x, int width) {
        if (colorText.isBlank()) {
            for (int row = 0; row < shelfRows; row++) {
                for (int column = 0; column < shelfColumns; column++) {
                    int index = shelfIndex(row + shelfScroll, column);
                    if (index < 0) continue;
                    Floss floss = shelf.get(index);
                    int sx = x + column * SHELF, sy = shelfY + row * SHELF;
                    if (floss.equals(color)) box.rect(sx - 1, sy - 1, SHELF + 1, SHELF + 1, 0xFFFFFFFF);
                    box.swatch(sx, sy, SHELF - 1, floss);
                }
            }
        } else {
            for (int row = 0; row < shelfRows && row + shelfScroll < matches.size(); row++) {
                Floss floss = matches.get(row + shelfScroll);
                box.swatch(x, shelfY + row * SHELF, SHELF - 1, floss);
                box.text(this.font.plainSubstrByWidth(floss.label(), width - SHELF - 14), x + SHELF + 4, shelfY + row * SHELF + 2, row + shelfScroll == 0 ? SewingBox.INK : SewingBox.FAINT);
            }
            if (matches.isEmpty()) box.text(this.font.plainSubstrByWidth(words("color.none").getString(), width), x, shelfY + 2, SewingBox.INK);
        }
        int length = shelfLength();
        if (length > shelfRows) {
            int high = shelfRows * SHELF - 1, thumb = Math.max(8, high * shelfRows / length);
            box.rect(x + width - 4, shelfY, 4, high, 0xFFCBBD9A);
            box.rect(x + width - 4, shelfY + (high - thumb) * shelfScroll / (length - shelfRows), 4, thumb, 0xFF8A6238);
        }
    }

    private Component changeLengthLabel() {
        return words("change_every", FlossPalette.CHANGE_LENGTHS[changeLengthChoice]);
    }

    /** One step closer (+1) or further away (-1): each cloth pixel one screen pixel bigger or smaller. */
    void changeZoom(int direction) {
        zoom += direction;
        this.rebuildWidgets();
    }

    /** Zooms a step and keeps the stitch under the mouse about where it is (the hoop still only stops on the grid). */
    void zoomAt(double mouseX, double mouseY, int direction) {
        double acrossX = (mouseX * guiScale - originPxX) / clothPx, acrossY = (mouseY * guiScale - originPxY) / clothPx;
        double cellX = viewX + acrossX * view, cellY = viewY + acrossY * view;
        boolean atNumbers = viewY < 0, atSideNumbers = viewX < 0;
        int before = view;
        changeZoom(direction);
        if (view == before) return;
        // (at a numbered strip it stays there, and away from one it does not go there by itself)
        if (!atSideNumbers) viewX = Math.max(stopsX[1], nearestStop((int) Math.round(cellX - acrossX * view), stopsX));
        if (!atNumbers) viewY = Math.max(stopsY[1], nearestStop((int) Math.round(cellY - acrossY * view), stopsY));
        clothDirty = true;
    }

    private void setShape(boolean toRound) {
        round = toRound;
        clothDirty = true;
        ensureTextures();
    }

    /** Moves the hoop one grid square in a direction (each of dx, dy is -1, 0 or 1). */
    void step(int dx, int dy) {
        moveViewTo(nextStop(viewX, dx, stopsX), nextStop(viewY, dy, stopsY));
    }

    private void moveViewTo(int x, int y) {
        x = clampX(x);
        y = clampY(y);
        if (x == viewX && y == viewY) return;
        // the cloth slides from where it was to where it is now
        viewSlideX = limitSlide(viewSlideX + (x - viewX) * StitchRaster.CELL);
        viewSlideY = limitSlide(viewSlideY + (y - viewY) * StitchRaster.CELL);
        viewX = x;
        viewY = y;
        clothDirty = true;
    }

    /**
     * Moves every stitch and line one grid square in a direction, leaving the hoop where it is. Says
     * so and does nothing when something would go off the cloth.
     */
    void moveStitches(int dx, int dy) {
        UndoStep before = undoStep();
        if (!draft.shift(dx * GRID, dy * GRID)) {
            say(Component.translatable(draft.isBlank() ? "gui.hobbycrossstitch.hoop.status.nothing_to_move" : "gui.hobbycrossstitch.hoop.status.cannot_move").getString());
            return;
        }
        rememberForUndo(before);
        Arrays.fill(stitchedAt, 0);
        stitchSlideX = limitSlide(stitchSlideX - dx * GRID * StitchRaster.CELL);
        stitchSlideY = limitSlide(stitchSlideY - dy * GRID * StitchRaster.CELL);
        clothDirty = true;
    }

    private static double limitSlide(double value) {
        double limit = SLIDE_LIMIT * StitchRaster.CELL;
        return Math.max(-limit, Math.min(limit, value));
    }

    boolean sliding() {
        return viewSlideX != 0 || viewSlideY != 0 || stitchSlideX != 0 || stitchSlideY != 0;
    }

    /** Lets the slide settle by however much time has passed since the last frame. */
    private void settleSlide(long now) {
        long elapsed = lastSlideMillis == 0 ? 16 : Math.max(0, Math.min(100, now - lastSlideMillis));
        lastSlideMillis = now;
        if (!sliding()) return;
        double keep = Math.exp(-elapsed / SLIDE_MILLIS);
        viewSlideX = settle(viewSlideX * keep);
        viewSlideY = settle(viewSlideY * keep);
        stitchSlideX = settle(stitchSlideX * keep);
        stitchSlideY = settle(stitchSlideY * keep);
        // the last frame of a slide draws the cloth the normal way again
        if (!sliding()) clothDirty = true;
    }

    private static double settle(double value) {
        return Math.abs(value) < 0.5 ? 0 : value;
    }

    private void ensureTextures() {
        int width = view * StitchRaster.CELL;
        if (clothTexture != null && pixels.length != width * width) {
            clothTexture.close();
            clothTexture = null;
        }
        if (clothTexture == null) {
            // sized for what the hoop shows at this zoom
            pixels = new int[width * width];
            int slide = (view + 2 * SLIDE_MARGIN) * StitchRaster.CELL;
            slidePixels = new int[slide * slide];
            clothTexture = new PixelTexture(CLOTH_TEXTURE, width, width);
            clothDirty = true;
        }
        if (round) {
            // The wooden ring is drawn once into a texture (again whenever it gets another size). It lies on top of the
            // cloth, so around it is the bottom of the sewing box: that hides the cloth that sticks out from under it.
            int size = clothPx + 2 * HOOP * guiScale;
            int left = originPxX - HOOP * guiScale, up = originPxY - HOOP * guiScale;
            if (box != null && (size != ringSize || left != ringLeft || up != ringTop)) {
                ringSize = size;
                ringLeft = left;
                ringTop = up;
                int[] ring = new int[size * size];
                double middle = size / 2.0, inner = clothPx / 2.0;
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        double dx = x + 0.5 - middle, dy = y + 0.5 - middle;
                        double depth = (Math.sqrt(dx * dx + dy * dy) - inner) / guiScale;
                        ring[y * size + x] = depth < 0 ? 0 : depth < HOOP ? SewingBox.WOOD[(int) depth] : box.background((left + x) / guiScale, (up + y) / guiScale);
                    }
                }
                if (ringTexture != null) ringTexture.close();
                ringTexture = new PixelTexture(RING_TEXTURE, size, size);
                ringTexture.set(ring);
            }
        }
    }

    private void releaseTextures() {
        if (released) return;
        released = true;
        if (clothTexture != null) clothTexture.close();
        clothTexture = null;
        if (ringTexture != null) ringTexture.close();
        ringTexture = null;
        ringSize = 0;
        reference.close();
        closeBox();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        // metallic stitches twinkle: the cloth is drawn again each time the twinkle moves on, a few times a second
        int twinkle = draft.hasMetallic() ? StitchRaster.twinkleFrame(now) : StitchRaster.NO_TWINKLE;
        settleSlide(now);
        if (clothDirty) info = "";
        if (clothTexture != null) {
            if (sliding()) {
                drawSlidingCloth(now, twinkle);
            } else if (clothDirty || animating || twinkle != lastTwinkle) {
                animating = StitchRaster.draw(draft, pixels, viewX, viewY, view, false, stitchedAt, now, twinkle);
                uploadCloth();
                clothDirty = false;
                lastTwinkle = twinkle;
            }
        }
        refreshTexts();
        drawBox(graphics);

        // the hoop and cloth are drawn in real screen pixels so every cloth pixel comes out the same size
        Draw.push(graphics, 1F / guiScale);
        if (!round) drawSquareHoop(graphics);
        Draw.picture(graphics, CLOTH_TEXTURE, originPxX, originPxY, originPxX + clothPx, originPxY + clothPx);
        drawGuides(graphics);
        if (round && ringTexture != null) {
            int left = originPxX - HOOP * guiScale, up = originPxY - HOOP * guiScale;
            Draw.picture(graphics, RING_TEXTURE, left, up, left + ringSize, up + ringSize);
        }
        drawNumbers(graphics);
        drawArrows(graphics);
        // the exact mouse position: the whole-number one the screen is handed is too coarse for small cells
        double exactX = Draw.mouseX() * guiScale;
        double exactY = Draw.mouseY() * guiScale;
        drawCursor(graphics, (int) exactX, (int) exactY);
        Draw.pop(graphics);

        drawMap(graphics);
        if (tab == PATTERN) reference.draw(graphics, this.font, viewerX, viewerY, viewerWidth, viewerHeight);
        if (tab == PIECE) Draw.ink(graphics, this.font, this.font.plainSubstrByWidth(info, panelWidth - 2 * pad), panelX + pad, infoY, SewingBox.INK);
        if (!status.isEmpty() && now < statusUntil) {
            String line = this.font.plainSubstrByWidth(status, Math.max(20, clothSize - 8));
            // along the bottom of the hoop, out of the way of the grid numbers at the top
            int y = clothY + clothSize - 13;
            int x = clothX + (clothSize - this.font.width(line)) / 2;
            graphics.fill(x - 4, y, x + this.font.width(line) + 4, y + 13, 0xD0000000);
            Draw.text(graphics, this.font, line, x, y + 3, 0xFFFFE080);
        }
        drawWidgets(graphics, mouseX, mouseY);

        drawHovered(graphics, mouseX, mouseY);
        if (strokeButton >= 0 || lineStartX >= 0) return;
        if (tool != Tool.LINE && overCloth(mouseX, mouseY)) {
            int cellX = cellAt(exactX - originPxX) + viewX, cellY = cellAt(exactY - originPxY) + viewY;
            Floss under = showing(cellX, cellY) ? draft.flossAt(cellX, cellY) : null;
            if (under != null) Draw.tooltip(graphics, this, under.label(), mouseX, mouseY);
        }
        int card = cardAt(mouseX, mouseY);
        if (card >= 0) {
            Draw.outline(graphics, cardsX + (card - firstCard) * CARD_STEP, barY + (compact ? 3 : 5), CARD, cardHeight, 0xFFFFF7E0);
            Draw.tooltip(graphics, this, describe(RECENT.get(card)), mouseX, mouseY);
        } else if (mouseY >= barY && mouseX < cardsX - 6 && (changeLength == null || !changeLength.shown())) {
            Draw.tooltip(graphics, this, describe(color), mouseX, mouseY);
        }
        Floss onShelf = shelfAt(mouseX, mouseY);
        if (onShelf != null) {
            int column = colorText.isBlank() ? (mouseX - panelX - pad) / SHELF : 0;
            Draw.outline(graphics, panelX + pad + column * SHELF - 1, shelfY + (mouseY - shelfY) / SHELF * SHELF - 1, colorText.isBlank() ? SHELF + 1 : panelWidth - 2 * pad - 8, SHELF + 1, colorText.isBlank() ? 0xFFFFFFFF : SewingBox.FAINT);
            Draw.tooltip(graphics, this, describe(onShelf), mouseX, mouseY);
        }
    }

    private static String describe(Floss floss) {
        return FlossPalette.variegatedStops(floss.code()) != null ? floss.label() : floss.label() + "  #" + floss.hex();
    }

    /** Which of the recent threads has its card under the mouse, or -1. */
    private int cardAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - cardsX, y = (int) Math.floor(mouseY) - barY - (compact ? 3 : 5);
        if (x < 0 || y < 0 || y >= cardHeight || x % CARD_STEP >= CARD || x / CARD_STEP >= cardsShown) return -1;
        int index = firstCard + x / CARD_STEP;
        return index < RECENT.size() ? index : -1;
    }

    /** What is written on the box can change by itself (a picture finishes loading, the name is typed): then it is painted again. */
    private void refreshTexts() {
        show(changeLength, FlossPalette.variegatedStops(color.code()) != null);
        boolean pages = reference.pageCount() > 1;
        show(previousPage, pages);
        show(nextPage, pages);
        String page = (reference.page() + 1) + " / " + reference.pageCount();
        if (!page.equals(shownPage) || !draft.title.equals(shownTitle) || !reference.name().equals(shownFile)) stale = true;
        shownPage = page;
        shownFile = reference.name();
        shownTitle = draft.title;
        if (tab == PIECE && info.isEmpty()) {
            int[] bounds = draft.bounds();
            info = bounds == null ? words("info.empty").getString() : words("info", draft.stitchCount(), draft.palette.stream().map(Floss::code).distinct().count(), bounds[2] - bounds[0], bounds[3] - bounds[1]).getString();
        }
    }

    /** The arrows that are part of the hoop: bits of the same wood that grow out of its four sides. In screen pixels, like the hoop. */
    private void drawArrows(GuiGraphicsExtractor graphics) {
        int middle = (clothPx - ARROW_LENGTH * guiScale) / 2;
        for (int side = 0; side < 4; side++) {
            boolean across = side < 2, first = side % 2 == 0;
            int x = originPxX + (across ? first ? -ARROW * guiScale : clothPx : middle);
            int y = originPxY + (across ? middle : first ? -ARROW * guiScale : clothPx);
            // "deep" counts from the cloth outwards, "along" along the hoop
            for (int deep = 0; deep < ARROW; deep++) {
                int cut = deep == ARROW - 1 ? 2 : deep == ARROW - 2 ? 1 : 0;
                int edge = deep == 0 ? SewingBox.WOOD[0] : deep == ARROW - 1 ? SewingBox.WOOD[5] : 0;
                strip(graphics, x, y, across, first, deep, cut, ARROW_LENGTH - cut, edge != 0 ? edge : SewingBox.WOOD[5]);
                if (edge == 0) {
                    boolean outer = deep == ARROW - 2;
                    strip(graphics, x, y, across, first, deep, cut + 1, ARROW_LENGTH - cut - 1, outer ? first ? 0xFFD6B277 : SewingBox.WOOD[1] : SewingBox.WOOD[2]);
                    if (!outer) {
                        strip(graphics, x, y, across, first, deep, 1, 2, 0xFFD6B277);
                        strip(graphics, x, y, across, first, deep, ARROW_LENGTH - 2, ARROW_LENGTH - 1, SewingBox.WOOD[1]);
                    }
                }
            }
            for (int k = 0; k < 5; k++) {
                for (int thick = 0; thick < 2; thick++) {
                    strip(graphics, x, y, across, first, 9 - k + thick, 15 - k, 16 - k, 0xFF3B2410);
                    strip(graphics, x, y, across, first, 9 - k + thick, 15 + k, 16 + k, 0xFF3B2410);
                }
            }
        }
    }

    private void strip(GuiGraphicsExtractor graphics, int x, int y, boolean across, boolean first, int deep, int from, int to, int argb) {
        int out = first ? ARROW - 1 - deep : deep, g = guiScale;
        if (across) graphics.fill(x + out * g, y + from * g, x + (out + 1) * g, y + to * g, argb);
        else graphics.fill(x + from * g, y + out * g, x + to * g, y + (out + 1) * g, argb);
    }

    private void uploadCloth() {
        if (clothTexture != null) clothTexture.set(pixels);
    }

    /**
     * While sliding, the cloth around the view is drawn once (and again only if it changes) and each
     * frame the hoop's part is cut out of it at the slide's offset, which is a plain copy.
     */
    private void drawSlidingCloth(long now, int twinkle) {
        boolean redraw = clothDirty || animating || twinkle != lastTwinkle;
        if (redraw) {
            animating = StitchRaster.draw(draft, slidePixels, viewX - SLIDE_MARGIN, viewY - SLIDE_MARGIN, view + 2 * SLIDE_MARGIN, false, stitchedAt, now, twinkle);
            clothDirty = false;
            lastTwinkle = twinkle;
        }
        int offsetX = (int) Math.round(viewSlideX + stitchSlideX), offsetY = (int) Math.round(viewSlideY + stitchSlideY);
        if (!redraw && offsetX == drawnSlideX && offsetY == drawnSlideY) return;
        drawnSlideX = offsetX;
        drawnSlideY = offsetY;
        int width = view * StitchRaster.CELL, from = (view + 2 * SLIDE_MARGIN) * StitchRaster.CELL, margin = SLIDE_MARGIN * StitchRaster.CELL;
        for (int y = 0; y < width; y++) {
            int sy = Math.max(0, Math.min(from - 1, y - offsetY + margin));
            for (int x = 0; x < width; x++) {
                int sx = Math.max(0, Math.min(from - 1, x - offsetX + margin));
                pixels[y * width + x] = slidePixels[sy * from + sx];
            }
        }
        uploadCloth();
    }

    private void drawSquareHoop(GuiGraphicsExtractor graphics) {
        int band = guiScale;
        // the comically square hoop: nested squares of wood
        for (int i = HOOP; i >= 1; i--) {
            int inset = i * band;
            graphics.fill(originPxX - inset, originPxY - inset, originPxX + clothPx + inset, originPxY + clothPx + inset, SewingBox.WOOD[i - 1]);
        }
    }

    /**
     * The heavier lines every ten cells that charts have, so cells are easy to count, counted from the
     * cloth's top left corner. They belong to the cloth (they move with it when the hoop scrolls) and
     * are one cloth pixel wide, like the weave. The cloth's top and left edge get a darker line when the
     * strip beside them shows.
     */
    private void drawGuides(GuiGraphicsExtractor graphics) {
        // while the hoop slides the lines slide with the cloth (by whole cloth pixels)
        int slideX = (int) Math.round(viewSlideX) * texel, slideY = (int) Math.round(viewSlideY) * texel;
        int clothTop = Math.max(0, -viewY * cellPx + slideY), clothLeft = Math.max(0, -viewX * cellPx + slideX);
        for (int i = 0; i < SIZE; i += GRID) {
            int offsetX = (i - viewX) * cellPx + slideX, offsetY = (i - viewY) * cellPx + slideY;
            if (offsetX >= 0 && offsetX < clothPx && (i > 0 || viewX < 0)) {
                int px = originPxX + offsetX;
                if (clothPx > clothTop) graphics.fill(px, originPxY + clothTop, px + texel, originPxY + clothPx, i == 0 ? 0x80000000 : 0x30000000);
            }
            if (offsetY >= 0 && offsetY < clothPx && (i > 0 || viewY < 0)) {
                int py = originPxY + offsetY;
                if (clothPx > clothLeft) graphics.fill(originPxX + clothLeft, py, originPxX + clothPx, py + texel, i == 0 ? 0x80000000 : 0x30000000);
            }
        }
    }

    /**
     * Scrolled all the way up, the strip above the cloth shows the number of each grid line: how many
     * stitches it is from the cloth's left edge, like the numbers along the top of a chart. Scrolled all the
     * way left, the strip beside the cloth does the same for the rows. When the lines are too close together
     * for every number, only every second (or fifth...) gets one.
     */
    private void drawNumbers(GuiGraphicsExtractor graphics) {
        int slideX = (int) Math.round(viewSlideX) * texel, slideY = (int) Math.round(viewSlideY) * texel;
        int clothLeft = -viewX * cellPx + slideX, clothTop = -viewY * cellPx + slideY;
        if (clothLeft <= 0 && clothTop <= 0) return;
        // the numbers are drawn at the screen's usual size, so undo the pixel scale for them
        Draw.push(graphics, guiScale);
        int gap = Math.max(1, (GRID * cellPx) / guiScale);
        if (clothTop > 0) {
            int middle = clothTop - HEADER * cellPx / 2;
            for (int i = every(gap, this.font.width(WIDEST) + 4), by = i; i < SIZE; i += by) {
                int offset = (i - viewX) * cellPx + slideX, half = this.font.width(String.valueOf(i)) * guiScale / 2;
                if (offset > clothLeft) number(graphics, i, offset - half, middle);
            }
        }
        if (clothLeft > 0) {
            for (int i = every(gap, 10), by = i; i < SIZE; i += by) {
                int offset = (i - viewY) * cellPx + slideY, width = this.font.width(String.valueOf(i)) * guiScale;
                if (offset > clothTop) number(graphics, i, clothLeft - 3 * guiScale - width, offset);
            }
        }
        Draw.pop(graphics);
    }

    /** How many cells from one number to the next, so that each has this much room. */
    private static int every(int gap, int room) {
        int every = 1;
        while (every * gap < room) every = every < 2 ? 2 : every < 5 ? 5 : every * 2;
        return GRID * every;
    }

    /** One grid number, if all of it is inside the hoop. Places are in screen pixels from the cloth's corner: its left side and its middle. */
    private void number(GuiGraphicsExtractor graphics, int number, int left, int middle) {
        String text = String.valueOf(number);
        int right = left + this.font.width(text) * guiScale, top = middle - 4 * guiScale, bottom = middle + 4 * guiScale;
        if (left < 0 || top < 0 || right > clothPx || bottom > clothPx) return;
        if (round) {
            double radius = clothPx / 2.0;
            double dx = Math.max(Math.abs(left - radius), Math.abs(right - radius)), dy = Math.max(Math.abs(top - radius), Math.abs(bottom - radius));
            if (dx * dx + dy * dy > (radius - cellPx) * (radius - cellPx)) return;
        }
        Draw.ink(graphics, this.font, text, (originPxX + left) / guiScale, (originPxY + top) / guiScale, 0xFF3B2A18);
    }

    /** Mouse position here is in screen pixels. */
    private void drawCursor(GuiGraphicsExtractor graphics, int mousePxX, int mousePxY) {
        boolean over = mousePxX >= originPxX && mousePxY >= originPxY && mousePxX < originPxX + clothPx && mousePxY < originPxY + clothPx;
        if (!over && lineStartX < 0) return;
        if (tool == Tool.LINE) {
            int cornerX = corner(mousePxX - originPxX), cornerY = corner(mousePxY - originPxY);
            int px = originPxX + cornerX * cellPx, py = originPxY + cornerY * cellPx;
            if (lineStartX >= 0) {
                int sx = originPxX + (lineStartX - viewX) * cellPx, sy = originPxY + (lineStartY - viewY) * cellPx;
                int steps = Math.max(1, Math.max(Math.abs(px - sx), Math.abs(py - sy)) / texel);
                int lineColor = 0xFF000000 | color.rgb();
                for (int s = 0; s <= steps; s++) {
                    int lx = sx + (px - sx) * s / steps, ly = sy + (py - sy) * s / steps;
                    graphics.fill(lx, ly, lx + texel, ly + texel, lineColor);
                }
            }
            graphics.fill(px - texel, py - texel, px + 2 * texel, py + 2 * texel, 0xFFFFFFFF);
            graphics.fill(px, py, px + texel, py + texel, 0xFF000000);
            return;
        }
        int column = cellAt(mousePxX - originPxX), row = cellAt(mousePxY - originPxY);
        if (!showing(column + viewX, row + viewY)) return;
        // exactly the cell, no bigger
        int x = originPxX + column * cellPx, y = originPxY + row * cellPx;
        Draw.outline(graphics, x, y, cellPx, cellPx, 0xFFFFFFFF);
        if (cellPx >= 8) Draw.outline(graphics, x + 1, y + 1, cellPx - 2, cellPx - 2, 0x80000000);
    }

    /** The little map of the whole cloth, with the part the hoop shows marked. */
    private void drawMap(GuiGraphicsExtractor graphics) {
        int[] bounds = draft.bounds();
        if (bounds != null) {
            graphics.fill(mapX + bounds[0] * mapSize / SIZE, mapY + bounds[1] * mapSize / SIZE,
                    mapX + Math.max(bounds[0] * mapSize / SIZE + 1, bounds[2] * mapSize / SIZE), mapY + Math.max(bounds[1] * mapSize / SIZE + 1, bounds[3] * mapSize / SIZE), 0xFFB05060);
        }
        int x = mapX + Math.max(0, viewX) * mapSize / SIZE, top = mapY + Math.max(0, viewY) * mapSize / SIZE;
        int right = mapX + Math.min(SIZE, viewX + view) * mapSize / SIZE, bottom = mapY + Math.min(SIZE, viewY + view) * mapSize / SIZE;
        Draw.outline(graphics, x, top, Math.max(2, right - x), Math.max(2, bottom - top), 0xFF000000);
    }

    // ---------------------------------------------------------------- mouse and keys

    boolean overCloth(double mouseX, double mouseY) {
        double px = mouseX * guiScale, py = mouseY * guiScale;
        return px >= originPxX && py >= originPxY && px < originPxX + clothPx && py < originPxY + clothPx;
    }

    private boolean overViewer(double mouseX, double mouseY) {
        return mouseX >= viewerX && mouseY >= viewerY && mouseX < viewerX + viewerWidth && mouseY < viewerY + viewerHeight;
    }

    private boolean overMap(double mouseX, double mouseY) {
        return mouseX >= mapX && mouseY >= mapY && mouseX < mapX + mapSize && mouseY < mapY + mapSize;
    }

    /** Column or row of the hoop's view (0-63) for a distance in screen pixels from the cloth's corner. */
    private int cellAt(double offsetPx) {
        return (int) Math.floor(offsetPx / cellPx);
    }

    private int corner(double offsetPx) {
        return Math.max(0, Math.min(view, (int) Math.round(offsetPx / cellPx)));
    }

    /** True for a cell (of the whole cloth) that is inside the hoop right now. */
    private boolean showing(int cellX, int cellY) {
        int column = cellX - viewX, row = cellY - viewY;
        return PatternDraft.inside(cellX, cellY) && column >= 0 && row >= 0 && column < view && row < view
                && (!round || StitchRaster.insideRound(column, row, view));
    }

    private void moveMapTo(double mouseX, double mouseY) {
        int x = nearestStop((int) Math.round((mouseX - mapX) * SIZE / mapSize - view / 2.0), stopsX);
        int y = nearestStop((int) Math.round((mouseY - mapY) * SIZE / mapSize - view / 2.0), stopsY);
        moveViewTo(x, y);
    }

    //#if MC < 1.20.2
    // text boxes only blink their cursor when they are told that time passes
    @Override
    public void tick() {
        super.tick();
        if (titleBox != null) titleBox.tick();
        if (colorBox != null) colorBox.tick();
    }
    //#endif

    @Override
    protected boolean pressed(double mouseX, double mouseY, int button) {
        this.setFocused(null);

        if (button == LEFT && overMap(mouseX, mouseY)) {
            draggingMap = true;
            moveMapTo(mouseX, mouseY);
            return true;
        }

        if (button == LEFT) {
            int card = cardAt(mouseX, mouseY);
            Floss picked = card >= 0 ? RECENT.get(card) : shelfAt(mouseX, mouseY);
            if (picked != null) {
                setColor(picked);
                return true;
            }
        }

        if (overCloth(mouseX, mouseY)) {
            double offsetX = mouseX * guiScale - originPxX, offsetY = mouseY * guiScale - originPxY;
            if (tool == Tool.LINE && button != MIDDLE) {
                if (button == LEFT) {
                    // (a line starts and ends on the cloth, not in the numbered strips)
                    lineStartX = Math.max(0, corner(offsetX) + viewX);
                    lineStartY = Math.max(0, corner(offsetY) + viewY);
                } else if (button == RIGHT) {
                    removeLineNear(offsetX / cellPx + viewX, offsetY / cellPx + viewY, 1.5);
                }
                return true;
            }
            int cellX = cellAt(offsetX) + viewX, cellY = cellAt(offsetY) + viewY;
            if (button == MIDDLE || button == LEFT && tool == Tool.PICK) {
                Floss under = showing(cellX, cellY) ? draft.flossAt(cellX, cellY) : null;
                if (under != null) {
                    setColor(threadOf(under));
                    // (picked up to stitch with)
                    if (tool == Tool.PICK) tool = Tool.STITCH;
                }
                return true;
            }
            if (button == LEFT || button == RIGHT) {
                unpicking = button == RIGHT || tool == Tool.UNPICK;
                // a line that is clicked exactly goes before the stitch under it
                if (tool == Tool.UNPICK && removeLineNear(offsetX / cellPx + viewX, offsetY / cellPx + viewY, 0.3)) return true;
                strokeButton = button;
                beforeStroke = undoStep();
                lastCellX = cellX;
                lastCellY = cellY;
                touch(cellX, cellY);
                return true;
            }
        }

        if (button == LEFT && overViewer(mouseX, mouseY)) {
            panning = true;
            return true;
        }
        return false;
    }

    @Override
    protected boolean dragged(double mouseX, double mouseY, double dragX, double dragY) {
        if (strokeButton >= 0) {
            int cellX = cellAt(mouseX * guiScale - originPxX) + viewX, cellY = cellAt(mouseY * guiScale - originPxY) + viewY;
            // walk every cell between the last one and this one, so a fast drag leaves no gaps
            int steps = Math.max(Math.abs(cellX - lastCellX), Math.abs(cellY - lastCellY));
            for (int s = 1; s <= steps; s++) {
                touch(lastCellX + Math.round((cellX - lastCellX) * s / (float) steps), lastCellY + Math.round((cellY - lastCellY) * s / (float) steps));
            }
            lastCellX = cellX;
            lastCellY = cellY;
            return true;
        }
        if (draggingMap) {
            moveMapTo(mouseX, mouseY);
            return true;
        }
        if (panning) {
            reference.pan(dragX, dragY);
            return true;
        }
        return lineStartX >= 0;
    }

    @Override
    protected void released(double mouseX, double mouseY) {
        if (strokeButton >= 0) {
            strokeButton = -1;
            beforeStroke = null;
        }
        panning = false;
        draggingMap = false;
        if (lineStartX >= 0) {
            int endX = corner(mouseX * guiScale - originPxX) + viewX, endY = corner(mouseY * guiScale - originPxY) + viewY;
            endX = Math.max(0, endX);
            endY = Math.max(0, endY);
            if (endX != lineStartX || endY != lineStartY) addLine(lineStartX, lineStartY, endX, endY);
            lineStartX = -1;
        }
    }

    @Override
    protected boolean scrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && mouseY >= barY) {
            int to = Math.max(0, Math.min(firstCard - (int) Math.signum(scrollY), RECENT.size() - cardsShown));
            if (to != firstCard) stale = true;
            firstCard = to;
            return true;
        }
        if (scrollY != 0 && tab == THREADS && mouseX >= panelX && mouseY >= pageY && mouseY < pageY + pageHeight) {
            scrollShelf(-3 * (int) Math.signum(scrollY));
            return true;
        }
        if (overViewer(mouseX, mouseY) && scrollY != 0) {
            reference.zoomAt(mouseX, mouseY, viewerX, viewerY, viewerWidth, viewerHeight, Math.pow(1.2, scrollY));
            return true;
        }
        if (overCloth(mouseX, mouseY) && (scrollX != 0 || scrollY != 0)) {
            // with Ctrl the wheel zooms, like the - and + buttons (not in the middle of a stroke or a line)
            if (Draw.controlDown()) {
                if (scrollY != 0 && strokeButton < 0 && lineStartX < 0) zoomAt(mouseX, mouseY, (int) Math.signum(scrollY));
                return true;
            }
            // the wheel moves the hoop a grid square up and down the cloth, with Shift (or a sideways wheel) across it
            int direction = (int) -Math.signum(scrollY != 0 ? scrollY : scrollX);
            if (Draw.shiftDown() || scrollY == 0) step(direction, 0);
            else step(0, direction);
            return true;
        }
        return false;
    }

    @Override
    protected boolean typed(int key, boolean shift, boolean control) {
        boolean typing = (colorBox != null && colorBox.isFocused()) || (titleBox != null && titleBox.isFocused());
        if (colorBox != null && colorBox.isFocused() && (key == KEY_ENTER || key == KEY_PAD_ENTER) && !matches.isEmpty()) {
            pickMatch(0);
            return true;
        }
        if (!typing) {
            if (control && key == KEY_Z) {
                undo();
                return true;
            }
            if (key == KEY_LEFT || key == KEY_RIGHT || key == KEY_UP || key == KEY_DOWN) {
                int dx = key == KEY_LEFT ? -1 : key == KEY_RIGHT ? 1 : 0, dy = key == KEY_UP ? -1 : key == KEY_DOWN ? 1 : 0;
                if (shift) moveStitches(dx, dy);
                else step(dx, dy);
                return true;
            }
        }
        return super.typed(key, shift, control);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (files.isEmpty()) return;
        Path file = files.get(0);
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(OxsFormat.EXTENSION)) {
            loadPattern(file);
        } else if (ReferenceLoader.isSupported(file)) {
            reference.open(file);
            openTab(PATTERN);
        } else {
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.unknown_file").getString());
        }
    }

    // ---------------------------------------------------------------- changing the cloth

    /** The cloth and the thread positions right now, to go back to later. */
    private UndoStep undoStep() {
        return new UndoStep(draft.copy(), new HashMap<>(VARIEGATED_USED));
    }

    private void rememberForUndo(UndoStep before) {
        undo.push(before);
        while (undo.size() > MAX_UNDO) undo.removeLast();
    }

    /** Stitches or unpicks one cell as part of the stroke in progress. */
    private void touch(int cellX, int cellY) {
        if (!showing(cellX, cellY)) return;
        boolean changed;
        if (!unpicking) {
            Floss thread = color;
            int[] stops = FlossPalette.variegatedStops(color.code());
            long used = 0;
            if (stops != null) {
                // a variegated thread: this stitch gets whatever shade the thread has reached
                used = VARIEGATED_USED.getOrDefault(color.code(), 0L);
                thread = color.withColor(FlossPalette.variegatedShade(stops, used, FlossPalette.CHANGE_LENGTHS[changeLengthChoice]));
            }
            changed = draft.stitch(cellX, cellY, thread);
            if (changed && stops != null) VARIEGATED_USED.put(color.code(), used + 1);
            if (!changed && draft.palette.size() >= PatternDraft.MAX_COLORS && !thread.equals(draft.flossAt(cellX, cellY))) {
                say(Component.translatable("gui.hobbycrossstitch.hoop.status.too_many_colors").getString());
            }
        } else {
            changed = draft.erase(cellX, cellY);
        }
        if (!changed) return;
        if (beforeStroke != null) {
            rememberForUndo(beforeStroke);
            beforeStroke = null;
        }
        stitchedAt[cellY * SIZE + cellX] = !unpicking ? System.currentTimeMillis() : 0;
        clothDirty = true;
    }

    private void addLine(int x1, int y1, int x2, int y2) {
        if (draft.lines.size() >= PatternDraft.MAX_LINES) {
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.too_many_lines").getString());
            return;
        }
        UndoStep before = undoStep();
        int index = draft.indexOf(color);
        if (index < 0) {
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.too_many_colors").getString());
            return;
        }
        rememberForUndo(before);
        draft.lines.add(new StitchLine(x1, y1, x2, y2, index));
        clothDirty = true;
    }

    /** Takes out the line nearest to this place on the cloth, if it is within {@code reach} cells. */
    private boolean removeLineNear(double x, double y, double reach) {
        int nearest = -1;
        double best = reach * reach;
        for (int i = 0; i < draft.lines.size(); i++) {
            double distance = draft.lines.get(i).distanceSq(x, y);
            if (distance < best) {
                best = distance;
                nearest = i;
            }
        }
        if (nearest < 0) return false;
        rememberForUndo(undoStep());
        draft.lines.remove(nearest);
        clothDirty = true;
        return true;
    }

    private void undo() {
        if (undo.isEmpty()) return;
        UndoStep step = undo.pop();
        PatternDraft previous = step.cloth();
        previous.title = draft.title;
        draft.set(previous);
        // wind the variegated threads back to where they were, so the next stitch carries on from there
        VARIEGATED_USED.clear();
        VARIEGATED_USED.putAll(step.threads());
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    /** The Reset button: asks first, because it wipes the whole cloth (Undo still brings it back for a while). */
    private void askReset() {
        if (draft.isBlank()) return;
        send(false);
        keepAlive = true;
        Draw.open(new ConfirmScreen(yes -> {
            if (yes) reset();
            Draw.open(this);
        }, Component.translatable("gui.hobbycrossstitch.hoop.reset.title"), Component.translatable("gui.hobbycrossstitch.hoop.reset.message")));
    }

    private void reset() {
        rememberForUndo(undoStep());
        String title = draft.title;
        draft.clear();
        draft.title = title;
        // a fresh cloth starts every variegated thread from its beginning (Undo puts them back)
        VARIEGATED_USED.clear();
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    void setColor(Floss floss) {
        color = floss;
        // a thread that has a card keeps its place, so the cards do not jump about
        int at = RECENT.indexOf(floss);
        if (at < 0) {
            RECENT.add(0, floss);
            while (RECENT.size() > MAX_RECENT) RECENT.remove(RECENT.size() - 1);
            at = 0;
        }
        if (at < firstCard) firstCard = at;
        if (at >= firstCard + cardsShown) firstCard = at - cardsShown + 1;
        stale = true;
    }

    private void pickMatch(int index) {
        if (index < 0 || index >= matches.size()) return;
        setColor(matches.get(index));
        if (colorBox != null) colorBox.setValue("");
    }

    private void say(String message) {
        status = message;
        statusUntil = System.currentTimeMillis() + 5000;
    }

    // ---------------------------------------------------------------- files

    private void saveFile() {
        try {
            Path file = ModFolders.patterns().resolve(OxsFormat.fileName(draft.title));
            OxsFormat.write(draft, file);
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.saved", file.getFileName().toString()).getString());
        } catch (Exception e) {
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.save_failed", String.valueOf(e.getMessage())).getString());
        }
    }

    private void loadPattern(Path file) {
        try {
            PatternDraft loaded = OxsFormat.read(file);
            if (loaded.title.isEmpty()) {
                String name = file.getFileName().toString();
                loaded.title = name.substring(0, Math.max(0, name.length() - OxsFormat.EXTENSION.length()));
                if (loaded.title.length() > PatternDraft.MAX_TITLE_LENGTH) loaded.title = loaded.title.substring(0, PatternDraft.MAX_TITLE_LENGTH);
            }
            rememberForUndo(undoStep());
            draft.set(loaded);
            Arrays.fill(stitchedAt, 0);
            clothDirty = true;
            if (titleBox != null) titleBox.setValue(draft.title);
            rememberColors();
            stale = true;
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.loaded", file.getFileName().toString()).getString());
        } catch (Exception e) {
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.load_failed", String.valueOf(e.getMessage())).getString());
        }
    }

    private void openPicker(Component title, Path folder, List<String> extensions, java.util.function.Consumer<Path> onPick) {
        // the work is sent to the server first, so nothing is lost if the game closes the file list for us
        send(false);
        keepAlive = true;
        Draw.open(new FilePickerScreen(this, title, folder, extensions, onPick));
    }

    // ---------------------------------------------------------------- saving to the hoop

    private void send(boolean takeOff) {
        if (takenOff || this.minecraft.getConnection() == null) return;
        StitchPattern pattern = StitchPattern.fromDraft(draft);
        if (pattern.packedSize() > StitchPattern.MAX_SENDABLE) {
            // only a cloth packed with hundreds of colours in no order at all gets this big
            say(Component.translatable("gui.hobbycrossstitch.hoop.status.too_big").getString());
            return;
        }
        if (takeOff) takenOff = true;
        try {
            ModNetwork.saveHoop(hand, pattern, round, takeOff);
        } catch (RuntimeException ignored) {
            // the connection is going away; the hoop keeps what was last sent
        }
    }

    private void takeOff() {
        send(true);
        if (takenOff) this.onClose();
    }

    @Override
    public void onClose() {
        // removed() below does the saving and tidying up
        Draw.open(null);
    }

    @Override
    public void removed() {
        // reached when the player closes the screen and when the game closes it (death, leaving the world)
        if (!keepAlive && !released) {
            send(false);
            releaseTextures();
        }
        super.removed();
    }
}
