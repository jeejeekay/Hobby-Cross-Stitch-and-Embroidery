package net.igobyjake.hobbycrossstitch.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.pattern.Floss;
import net.igobyjake.hobbycrossstitch.pattern.FlossPalette;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * The look of the mod's screens: a wooden sewing box with linen pages, painted by the mod itself into one
 * picture as big as the screen. It is only painted again when something on it changes, so all the wood grain,
 * buttons and thread cards together cost one textured square a frame. The writing goes on top with the game's font.
 */
final class SewingBox {
    static final int CREAM = 0xFFFFF3DA, SOFT = 0xFFE0C89A, LIT = 0xFFFFE9A8, INK = 0xFF3B2A18, FAINT = 0xFF6F5C3C;
    static final int EDGE = 0xFF2C1C0E, LINEN = 0xFFE9DFC8;
    /** The hoop's wood, from its inner edge outwards. One colour per pixel of thickness. */
    static final int[] WOOD = { 0xFF5A3D22, 0xFF8A6238, 0xFFB08A52, 0xFFC29A5E, 0xFF8A6238, 0xFF4A3119 };
    static final int ICON = 12;

    /** A kind of button: its face, light and dark edges, outline, and the colour of what is on it. */
    enum Look {
        WOODEN(0xFF8A6238, 0xFFC29A5E, 0xFF5A3D22, EDGE, CREAM),
        CHOSEN(0xFFE6DCC3, 0xFFF7F1E2, 0xFFBFAE88, 0xFF5A3D22, INK),
        GREEN(0xFF6F8A4E, 0xFFA5BF80, 0xFF4B6233, EDGE, 0xFFFFFFFF),
        RED(0xFF8F4A38, 0xFFC27A62, 0xFF5E2C20, EDGE, 0xFFFFFFFF);

        final int face, light, dark, outline, writing;

        Look(int face, int light, int dark, int outline, int writing) {
            this.face = face;
            this.light = light;
            this.dark = dark;
            this.outline = outline;
            this.writing = writing;
        }
    }

    /** The little pictures on the buttons, 12 pixels each way. */
    private static final Map<String, String[]> ICONS = Map.ofEntries(
            Map.entry("needle", new String[] { "..........##", ".........#.#", "........#.#.", ".......###..", "......##....", ".....##.....", "....##......", "...##.......", "..##........", ".##.........", ".#..........", "............" }),
            Map.entry("line", new String[] { "..........##", "..........##", "...........#", ".........#..", "........#...", ".......#....", ".....#......", "....#.......", "...#........", "..#.........", "##..........", "##.........." }),
            Map.entry("unpick", new String[] { "............", "##.......##.", ".##.....##..", "..##...##...", "...##.##....", "....###.....", "....###.....", "...##.##....", "..##...##...", ".##.....##..", "##.......##.", "............" }),
            Map.entry("pick", new String[] { ".........##.", "........####", ".......####.", ".....#.###..", "......###...", ".....#.###..", "....#...#...", "...#...#....", "..#...#.....", ".#...#......", ".####.......", "##.........." }),
            Map.entry("undo", new String[] { "............", "...#........", "..##........", ".########...", "##########..", ".###....###.", "..##.....##.", "...#.....##.", ".........##.", "........##..", "....#####...", "............" }),
            Map.entry("plus", new String[] { "............", "............", ".....##.....", ".....##.....", ".....##.....", "..########..", "..########..", ".....##.....", ".....##.....", ".....##.....", "............", "............" }),
            Map.entry("minus", new String[] { "............", "............", "............", "............", "............", "..########..", "..########..", "............", "............", "............", "............", "............" }),
            Map.entry("save", new String[] { "............", ".#########..", ".##.....###.", ".##.....###.", ".##.....###.", ".##########.", ".##########.", ".##......##.", ".##......##.", ".##......##.", ".##########.", "............" }),
            Map.entry("open", new String[] { "............", ".####.......", ".#...#####..", ".#.......#..", ".#.#########", ".#.#.......#", ".##.......#.", ".##.......#.", ".#.......#..", ".#########..", "............", "............" }),
            Map.entry("square", new String[] { "............", ".##########.", ".##########.", ".##......##.", ".##......##.", ".##......##.", ".##......##.", ".##......##.", ".##......##.", ".##########.", ".##########.", "............" }),
            Map.entry("round", new String[] { "....####....", "..########..", ".###....###.", ".##......##.", "##........##", "##........##", "##........##", "##........##", ".##......##.", ".###....###.", "..########..", "....####...." }),
            Map.entry("trash", new String[] { "....####....", ".##########.", "............", "..########..", "..#.#..#.#..", "..#.#..#.#..", "..#.#..#.#..", "..#.#..#.#..", "..#.#..#.#..", "..########..", "............", "............" }),
            Map.entry("left", new String[] { "............", "............", "........##..", ".......##...", "......##....", ".....##.....", "....##......", ".....##.....", "......##....", ".......##...", "........##..", "............" }),
            Map.entry("right", new String[] { "............", "............", "...##.......", "....##......", ".....##.....", "......##....", ".......##...", "......##....", ".....##.....", "....##......", "...##.......", "............" }),
            Map.entry("up", new String[] { "............", "............", "............", "............", "......#.....", ".....###....", "....##.##...", "...##...##..", "..##.....##.", "..#.......#.", "............", "............" }),
            Map.entry("down", new String[] { "............", "............", "............", "..#.......#.", "..##.....##.", "...##...##..", "....##.##...", ".....###....", "......#.....", "............", "............", "............" }));

    private record Label(String text, int x, int y, int color, boolean shadow) {}

    final int width, height;
    private final Identifier id;
    private final int[] pixels;
    private final List<Label> labels = new ArrayList<>();
    private @Nullable PixelTexture texture;
    private boolean changed;

    SewingBox(String name, int width, int height) {
        this.id = HobbyCrossStitch.id("dynamic/" + name);
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.pixels = new int[this.width * this.height];
    }

    /** What the bottom of the box looks like at a place on the screen: dark wood, a little darker lower down. */
    int background(int x, int y) {
        int lift = (x / 32 + y / 24) % 2 * 2;
        return 0xFF000000 | (0x24 - 0x0F * y / height + lift) << 16 | (0x1A - 0x0A * y / height + lift) << 8 | (0x12 - 0x07 * y / height + lift);
    }

    /** Back to an empty box, to paint everything again. */
    void clear() {
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) pixels[y * width + x] = background(x, y);
        labels.clear();
        changed = true;
    }

    void rect(int x, int y, int w, int h, int argb) {
        int left = Math.max(0, x), top = Math.max(0, y), right = Math.min(width, x + w), bottom = Math.min(height, y + h);
        int alpha = argb >>> 24;
        for (int py = top; py < bottom; py++) {
            for (int px = left; px < right; px++) {
                int at = py * width + px;
                if (alpha == 255) {
                    pixels[at] = argb;
                } else {
                    int was = pixels[at];
                    int r = ((was >> 16 & 0xFF) * (255 - alpha) + (argb >> 16 & 0xFF) * alpha) / 255;
                    int g = ((was >> 8 & 0xFF) * (255 - alpha) + (argb >> 8 & 0xFF) * alpha) / 255;
                    int b = ((was & 0xFF) * (255 - alpha) + (argb & 0xFF) * alpha) / 255;
                    pixels[at] = 0xFF000000 | r << 16 | g << 8 | b;
                }
            }
        }
    }

    void outline(int x, int y, int w, int h, int argb) {
        rect(x, y, w, 1, argb);
        rect(x, y + h - 1, w, 1, argb);
        rect(x, y + 1, 1, h - 2, argb);
        rect(x + w - 1, y + 1, 1, h - 2, argb);
    }

    /** Dark letters get no shadow: it only smears them. */
    void text(String text, int x, int y, int color) {
        labels.add(new Label(text, x, y, color, color != INK && color != FAINT));
    }

    void centred(Font font, String text, int x, int y, int color) {
        text(text, x - font.width(text) / 2, y, color);
    }

    /** A wooden board, with grain. */
    void wood(int x, int y, int w, int h) {
        rect(x, y, w, h, EDGE);
        rect(x + 1, y + 1, w - 2, h - 2, 0xFF7A5530);
        rect(x + 1, y + 1, 1, h - 2, 0xFF96703F);
        rect(x + 1, y + 1, w - 2, 1, 0xFFA87C48);
        rect(x + 1, y + h - 2, w - 2, 1, 0xFF54381D);
        for (int j = y + 5; j < y + h - 3; j += 6) rect(x + 3, j, w - 6, 1, 0x323C2612);
    }

    /** A page of linen. */
    void linen(int x, int y, int w, int h) {
        rect(x, y, w, h, EDGE);
        rect(x + 1, y + 1, w - 2, h - 2, LINEN);
        for (int j = y + 2; j < y + h - 2; j += 3) for (int i = x + 2 + j % 2; i < x + w - 2; i += 3) rect(i, j, 1, 1, 0xFFDFD3B8);
    }

    /** The tabs on top of a page of linen that starts at {@code y}. */
    void tabs(Font font, int x, int y, int w, String[] names, int open) {
        int each = w / names.length;
        for (int i = 0; i < names.length; i++) {
            int left = x + i * each, wide = i < names.length - 1 ? each - 2 : w - i * each;
            String name = font.plainSubstrByWidth(names[i], wide - 4);
            if (i == open) {
                rect(left, y - 20, wide, 20, EDGE);
                rect(left + 1, y - 19, wide - 2, 20, LINEN);
                centred(font, name, left + wide / 2, y - 13, INK);
            } else {
                rect(left, y - 17, wide, 17, EDGE);
                rect(left + 1, y - 16, wide - 2, 16, 0xFF6A4827);
                rect(left + 1, y - 16, wide - 2, 1, 0xFF96703F);
                centred(font, name, left + wide / 2, y - 12, SOFT);
            }
        }
    }

    /** A sunken place to type in or to show something in. */
    void field(int x, int y, int w, int h, int inside) {
        rect(x, y, w, h, EDGE);
        rect(x + 1, y + 1, w - 2, h - 2, inside);
    }

    void button(Font font, int x, int y, int w, int h, Look look, @Nullable String icon, String label, boolean active) {
        rect(x, y, w, h, look.outline);
        rect(x + 1, y + 1, w - 2, h - 2, look.dark);
        rect(x + 1, y + 1, w - 3, h - 3, look.light);
        rect(x + 2, y + 2, w - 4, h - 4, look.face);
        int writing = active ? look.writing : look.writing & 0xFFFFFF | 0x60000000;
        String shown = font.plainSubstrByWidth(label, w - 4 - (icon == null ? 0 : ICON + 4));
        int inside = font.width(shown) + (icon == null ? 0 : shown.isEmpty() ? ICON : ICON + 4);
        int left = x + (w - inside) / 2;
        if (icon != null) {
            icon(icon, left, y + (h - ICON) / 2, writing);
            left += ICON + 4;
        }
        if (!shown.isEmpty()) text(shown, left, y + (h - 8) / 2, writing);
    }

    void icon(String name, int x, int y, int argb) {
        String[] rows = ICONS.get(name);
        for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) if (rows[j].charAt(i) == '#') rect(x + i, y + j, 1, 1, argb);
    }

    /**
     * A little square of thread colour, drawn like a stitch so it shows the same shading as the cloth.
     * A variegated thread shows its colours side by side; a metallic one gets a glint.
     */
    void swatch(int x, int y, int size, Floss floss) {
        rect(x, y, size, size, 0xFF000000);
        int[] stops = FlossPalette.variegatedStops(floss.code());
        if (stops != null) {
            int inner = size - 2;
            for (int i = 0; i < stops.length; i++) {
                int from = inner * i / stops.length, to = inner * (i + 1) / stops.length;
                rect(x + 1 + from, y + 1, to - from, inner, 0xFF000000 | stops[i]);
            }
            return;
        }
        rect(x + 1, y + 1, size - 2, size - 2, 0xFF000000 | floss.rgb());
        int light = StitchRaster.lighter(floss.rgb()), dark = StitchRaster.darker(floss.rgb());
        for (int i = 1; i < size - 1; i++) {
            rect(x + i, y + i, 1, 1, dark);
            rect(x + i, y + size - 1 - i, 1, 1, light);
        }
        if (floss.metallic()) {
            rect(x + size - 4, y + 1, 3, 1, 0xFFFFFFFF);
            rect(x + size - 2, y + 1, 1, 3, 0xFFFFFFFF);
        }
    }

    /** Thread wound on a card with its number under it. */
    void card(Font font, int x, int y, int w, int h, Floss floss, boolean chosen) {
        if (chosen) rect(x - 2, y - 2, w + 4, h + 4, LIT);
        rect(x, y, w, h, EDGE);
        rect(x + 1, y + 1, w - 2, h - 2, 0xFFF2EAD6);
        int[] stops = FlossPalette.variegatedStops(floss.code());
        int rows = h - 15;
        for (int j = 0; j < rows; j++) {
            int rgb = stops == null ? floss.rgb() : stops[j * stops.length / rows];
            // the turns of the thread around the card
            int shade = j % 3 == 0 ? StitchRaster.lighter(rgb) : j % 3 == 2 ? StitchRaster.darker(rgb) : 0xFF000000 | rgb;
            rect(x + 3, y + 3 + j, w - 6, 1, shade);
            if (floss.metallic() && j % 3 == 0) rect(x + 4 + (j * 7) % (w - 10), y + 3 + j, 3, 1, 0xFFFFFFFF);
        }
        centred(font, font.plainSubstrByWidth(floss.code(), w - 2), x + w / 2 + 1, y + h - 10, INK);
    }

    void draw(GuiGraphicsExtractor graphics, Font font) {
        if (texture == null) texture = new PixelTexture(id, width, height);
        if (changed) texture.set(pixels);
        changed = false;
        Draw.picture(graphics, id, 0, 0, width, height);
        for (Label label : labels) {
            if (label.shadow) Draw.text(graphics, font, label.text, label.x, label.y, label.color);
            else Draw.ink(graphics, font, label.text, label.x, label.y, label.color);
        }
    }

    void close() {
        if (texture != null) texture.close();
        texture = null;
        changed = true;
    }
}
