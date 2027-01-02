package net.igobyjake.hobbycrossstitch.pattern;

/**
 * How a finished piece is shown when framed: how big its stitches are, and how many cells of bare cloth the frame
 * leaves on each side of the stitching. Below 0 that side of the frame covers some of the stitching.
 */
public record DisplaySettings(int scale, int left, int top, int right, int bottom) {
    /**
     * Stitch sizes, as how many times bigger than normal (1 = 128 stitches to a block, 0.5 = 256).
     * The number saved on an item is a place in this list, so new sizes only ever go on the end.
     */
    public static final float[] SCALES = { 1F, 1.5F, 2F, 3F, 4F, 0.5F, 0.75F };
    /** The same sizes from smallest stitches to biggest, as places in {@link #SCALES}. */
    private static final int[] ORDER = { 5, 6, 0, 1, 2, 3, 4 };
    public static final int SIZES = ORDER.length;
    public static final DisplaySettings DEFAULT = new DisplaySettings(0, 1, 1, 1, 1);

    public DisplaySettings {
        scale = Math.max(0, Math.min(SCALES.length - 1, scale));
        left = trim(left);
        top = trim(top);
        right = trim(right);
        bottom = trim(bottom);
    }

    private static int trim(int cells) {
        return Math.max(-PatternDraft.SIZE, Math.min(PatternDraft.SIZE, cells));
    }

    /** From what was saved before each side had its own number: the same bare cloth all round, and the frame moved off the middle. */
    public static DisplaySettings of(int scale, int margin, int dx, int dy) {
        return new DisplaySettings(scale, margin - dx, margin - dy, margin + dx, margin + dy);
    }

    public float scaleFactor() {
        return SCALES[scale];
    }

    /** Stitches to one block at this size. */
    public float stitchesPerBlock() {
        return StitchRaster.STITCHES_PER_BLOCK / scaleFactor();
    }

    /** Where this size is among all of them, from the smallest stitches (0) to the biggest ({@link #SIZES} - 1). */
    public int step() {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == scale) return i;
        return 0;
    }

    public DisplaySettings withStep(int step) {
        return new DisplaySettings(ORDER[Math.max(0, Math.min(ORDER.length - 1, step))], left, top, right, bottom);
    }

    public DisplaySettings withSides(int newLeft, int newTop, int newRight, int newBottom) {
        return new DisplaySettings(scale, newLeft, newTop, newRight, newBottom);
    }
}
