//#if MC >= 1.20.5
package net.igobyjake.hobbycrossstitch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The data components that items keep their stitches in. {@link PieceData} reads and writes them. */
public final class ModComponents {
    /** (margin, dx and dy are how it was saved before each side of the frame had its own number: read, never written) */
    public static final Codec<DisplaySettings> DISPLAY_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("scale", 0).forGetter(DisplaySettings::scale),
            Codec.INT.optionalFieldOf("margin", 1).forGetter(d -> 1),
            Codec.INT.optionalFieldOf("dx", 0).forGetter(d -> 0),
            Codec.INT.optionalFieldOf("dy", 0).forGetter(d -> 0),
            Codec.INT.listOf().optionalFieldOf("trim", List.of()).forGetter(d -> List.of(d.left(), d.top(), d.right(), d.bottom())))
            .apply(i, (scale, margin, dx, dy, trim) -> trim.size() == 4 ? new DisplaySettings(scale, trim.get(0), trim.get(1), trim.get(2), trim.get(3)) : DisplaySettings.of(scale, margin, dx, dy)));

    public static final StreamCodec<ByteBuf, DisplaySettings> DISPLAY_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DisplaySettings::scale,
            ByteBufCodecs.VAR_INT, DisplaySettings::left,
            ByteBufCodecs.VAR_INT, DisplaySettings::top,
            ByteBufCodecs.VAR_INT, DisplaySettings::right,
            ByteBufCodecs.VAR_INT, DisplaySettings::bottom,
            DisplaySettings::new);

    /** The stitches on a hoop's cloth or a finished piece. */
    public static final Reg<DataComponentType<StitchPattern>> PATTERN = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.PATTERN,
            () -> DataComponentType.<StitchPattern>builder().persistent(StitchPattern.CODEC).networkSynchronized(StitchPattern.STREAM_CODEC).cacheEncoding().build());

    /** How a finished piece is framed: stitch size, and the bare cloth on each side. Missing means the defaults. */
    public static final Reg<DataComponentType<DisplaySettings>> DISPLAY = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.DISPLAY,
            () -> DataComponentType.<DisplaySettings>builder().persistent(DISPLAY_CODEC).networkSynchronized(DISPLAY_STREAM_CODEC).build());

    /** Round rather than square: the hoop's shape, or a finished piece's frame. Missing means square. */
    public static final Reg<DataComponentType<Boolean>> ROUND = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.ROUND,
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    private ModComponents() {}

    static void init() {}
}
//#endif
