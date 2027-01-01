//#if MC < 1.21.5
package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.Identifier;
//#if MC >= 1.21.2
import net.minecraft.util.TriState;
//#endif

/**
 * The game's "entity cutout", but made of triangles rather than quads. With a shader pack on, Oculus and Iris
 * work out the normal of every quad again from its corners, which would shade the cloth by the wall it
 * hangs on. They leave the normals of triangles alone, so the pictures look the same with and without shaders.
 */
final class ClothRenderType extends RenderType {
    private static final Function<Identifier, RenderType> CLOTH = Util.memoize(texture -> create("hobbycrossstitch_cloth",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.TRIANGLES, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_CUTOUT_SHADER)
                    //#if MC >= 1.21.2
                    .setTextureState(new TextureStateShard(texture, TriState.FALSE, false))
                    //#else
                    .setTextureState(new TextureStateShard(texture, false, false))
                    //#endif
                    .setTransparencyState(NO_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .createCompositeState(true)));

    private ClothRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    static RenderType of(Identifier texture) {
        return CLOTH.apply(texture);
    }
}
//#endif
