//#if MC >= 1.20.5
package net.igobyjake.hobbycrossstitch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The data components that items keep their stitches in. {@link PieceData} reads and writes them. */
public final class ModComponents {
    public static final Codec<DisplaySettings> DISPLAY_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("scale", 0).forGetter(DisplaySettings::scale),
            Codec.INT.optionalFieldOf("margin", 1).forGetter(DisplaySettings::margin),
            Codec.INT.optionalFieldOf("dx", 0).forGetter(DisplaySettings::dx),
            Codec.INT.optionalFieldOf("dy", 0).forGetter(DisplaySettings::dy)).apply(i, DisplaySettings::new));

    public static final StreamCodec<ByteBuf, DisplaySettings> DISPLAY_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DisplaySettings::scale,
            ByteBufCodecs.VAR_INT, DisplaySettings::margin,
            ByteBufCodecs.VAR_INT, DisplaySettings::dx,
            ByteBufCodecs.VAR_INT, DisplaySettings::dy,
            DisplaySettings::new);

    /** The stitches on a hoop's cloth or a finished piece. */
    public static final Reg<DataComponentType<StitchPattern>> PATTERN = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.PATTERN,
            () -> DataComponentType.<StitchPattern>builder().persistent(StitchPattern.CODEC).networkSynchronized(StitchPattern.STREAM_CODEC).cacheEncoding().build());

    /** How a finished piece is framed: stitch size, bare cloth around it, where the frame sits. Missing means the defaults. */
    public static final Reg<DataComponentType<DisplaySettings>> DISPLAY = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.DISPLAY,
            () -> DataComponentType.<DisplaySettings>builder().persistent(DISPLAY_CODEC).networkSynchronized(DISPLAY_STREAM_CODEC).build());

    /** Round rather than square: the hoop's shape, or a finished piece's frame. Missing means square. */
    public static final Reg<DataComponentType<Boolean>> ROUND = Reg.add(Registries.DATA_COMPONENT_TYPE, PieceData.ROUND,
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    private ModComponents() {}

    static void init() {}
}
//#endif
