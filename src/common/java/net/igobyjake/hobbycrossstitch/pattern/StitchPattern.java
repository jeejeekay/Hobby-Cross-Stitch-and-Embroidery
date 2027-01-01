package net.igobyjake.hobbycrossstitch.pattern;

//#if MC >= 1.20.5
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
//#endif
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.LinkedHashMap;
//#if MC >= 26.3
import java.util.List;
//#endif
import java.util.Map;

/**
 * A finished, unchangeable copy of a pattern: what hoops, cross stitch items and
 * hung pieces hold. It is kept packed small ({@link PatternBytes}); two patterns
 * with the same contents are equal, so identical copies stack and share one texture.
 */
public final class StitchPattern {
    /**
     * Packed patterns are a few hundred bytes to a few tens of KB (the worst, every cell a different
     * colour in no order, is about 80 KB). Anything bigger than this is refused.
     */
    public static final int MAX_PACKED = 262144;
    /** The most the hoop screen sends to the server (big patterns go in several packets, so this is just a sanity limit). */
    public static final int MAX_SENDABLE = MAX_PACKED;

    public static final StitchPattern EMPTY = fromDraft(new PatternDraft());

    //#if MC >= 1.20.5
    private static final Codec<byte[]> BYTES_CODEC = Codec.BYTE_BUFFER.xmap(buffer -> {
        ByteBuffer copy = buffer.duplicate();
        byte[] bytes = new byte[copy.remaining()];
        copy.get(bytes);
        return bytes;
    }, ByteBuffer::wrap);

    private static final Codec<StitchPattern> PACKED_CODEC = RecordCodecBuilder.create(i -> i.group(
            BYTES_CODEC.fieldOf("data").forGetter(p -> p.packed)).apply(i, StitchPattern::fromBytes));

    //#if MC >= 26.3
    // Pieces made before the cloth grew from 64 to 128 cells were saved field by field. They are read
    // (and put in the middle of the bigger cloth); everything is written the new way.
    private static final Codec<Floss> OLD_FLOSS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("code").forGetter(Floss::code),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Floss::name),
            Codec.INT.fieldOf("rgb").forGetter(Floss::rgb)).apply(i, (code, name, rgb) -> new Floss(code, name, rgb)));

    private static final Codec<StitchPattern> OLD_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("title", "").forGetter(p -> p.title),
            OLD_FLOSS_CODEC.listOf().optionalFieldOf("palette", List.of()).forGetter(p -> List.of()),
            BYTES_CODEC.optionalFieldOf("cells", new byte[0]).forGetter(p -> new byte[0]),
            Codec.LONG.xmap(StitchLine::unpack, StitchLine::pack).listOf().optionalFieldOf("lines", List.of()).forGetter(p -> List.of()))
            .apply(i, StitchPattern::fromOldSave));

    public static final Codec<StitchPattern> CODEC = Codec.withAlternative(PACKED_CODEC, OLD_CODEC);
    //#else
    public static final Codec<StitchPattern> CODEC = PACKED_CODEC;
    //#endif

    public static final StreamCodec<ByteBuf, StitchPattern> STREAM_CODEC = ByteBufCodecs.byteArray(MAX_PACKED).map(StitchPattern::fromBytes, p -> p.packed);
    //#endif

    /**
     * Patterns that were read lately, by their bytes. Before 1.20.5 items keep only the bytes, and their
     * names and tooltips ask for the pattern every frame, so it must not be unpacked each time.
     */
    private static final Map<ByteBuffer, StitchPattern> READ = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ByteBuffer, StitchPattern> eldest) {
            return size() > 256;
        }
    };

    private final byte[] packed;
    private final int hash;
    private final String title;
    private final int stitches;
    private final int colors;
    private final int lines;

    private StitchPattern(PatternDraft tidy) {
        this.packed = PatternBytes.pack(tidy);
        this.hash = Arrays.hashCode(packed);
        this.title = tidy.title;
        this.stitches = tidy.stitchCount();
        this.colors = tidy.palette.size();
        this.lines = tidy.lines.size();
    }

    /** From data that came from a save file or another player: unpacked, checked and packed again, so equal patterns always have equal bytes. */
    public static StitchPattern fromBytes(byte[] bytes) {
        if (bytes.length == 0 || bytes.length > MAX_PACKED) return EMPTY;
        ByteBuffer key = ByteBuffer.wrap(bytes);
        synchronized (READ) {
            StitchPattern known = READ.get(key);
            if (known != null) return known;
        }
        StitchPattern pattern = fromDraft(PatternBytes.unpack(bytes));
        synchronized (READ) {
            READ.put(ByteBuffer.wrap(bytes.clone()), pattern);
        }
        return pattern;
    }

    //#if MC >= 26.3
    private static StitchPattern fromOldSave(String title, List<Floss> palette, byte[] cells, List<StitchLine> lines) {
        PatternDraft draft = new PatternDraft();
        draft.title = title.length() > PatternDraft.MAX_TITLE_LENGTH ? title.substring(0, PatternDraft.MAX_TITLE_LENGTH) : title;
        for (Floss floss : palette) {
            if (draft.palette.size() < PatternDraft.MAX_COLORS) draft.palette.add(floss);
        }
        draft.placeCentred(cells, 64, lines);
        PatternBytes.sanitize(draft);
        return fromDraft(draft);
    }
    //#endif

    /** The packed pattern, for saving and sending. A copy, so nobody can change a pattern that is in use. */
    public byte[] bytes() {
        return packed.clone();
    }

    public static StitchPattern fromDraft(PatternDraft source) {
        PatternDraft draft = source.copy();
        draft.title = draft.title.trim();
        draft.compact();
        return new StitchPattern(draft);
    }

    public PatternDraft toDraft() {
        return PatternBytes.unpack(packed);
    }

    /** How many bytes this pattern takes when sent or saved. */
    public int packedSize() {
        return packed.length;
    }

    public String title() {
        return title;
    }

    public int colorCount() {
        return colors;
    }

    public int lineCount() {
        return lines;
    }

    public int stitchCount() {
        return stitches;
    }

    public boolean isBlank() {
        return stitches == 0 && lines == 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof StitchPattern other && hash == other.hash && Arrays.equals(packed, other.packed);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "StitchPattern[" + title + ", " + stitches + " stitches]";
    }
}
