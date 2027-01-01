package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
//#if MC >= 26.4
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//#else
import net.minecraft.client.renderer.texture.DynamicTexture;
//#endif
//#if MC >= 1.21.11 and MC < 26.4
import com.mojang.blaze3d.systems.RenderSystem;
//#endif
//#if MC >= 26.3 and MC < 26.4
import com.mojang.renderpearl.api.textures.FilterMode;
//#elif MC >= 1.21.11 and MC < 26.3
import com.mojang.blaze3d.textures.FilterMode;
//#endif
import net.minecraft.resources.Identifier;

/** A texture whose pixels the mod makes itself. The render thread makes it, changes it and lets it go again. */
final class PixelTexture {
    final Identifier id;
    final int width, height;
    private final NativeImage image;
    //#if MC >= 26.4
    private final TextureResources texture;
    //#else
    private final DynamicTexture texture;
    //#endif

    /** Takes over the image. {@code smooth} blends the pixels when it is drawn bigger or smaller. */
    PixelTexture(Identifier id, NativeImage image, boolean smooth) {
        this.id = id;
        this.image = image;
        this.width = image.getWidth();
        this.height = image.getHeight();
        //#if MC >= 26.4
        this.texture = TextureResources.from2dImage(id::toString, image, RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST));
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        //#elif MC >= 1.21.11
        this.texture = new DynamicTexture(id::toString, image) {
            @Override
            public void upload() {
                if (smooth) sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                super.upload();
            }
        };
        Minecraft.getInstance().getTextureManager().register(id, texture);
        //#elif MC >= 1.21.5
        this.texture = new DynamicTexture(id::toString, image);
        if (smooth) texture.setFilter(true, false);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        //#else
        this.texture = new DynamicTexture(image);
        if (smooth) texture.setFilter(true, false);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        //#endif
    }

    /** An empty (see-through) one, to be filled with {@link #set}. */
    PixelTexture(Identifier id, int width, int height) {
        this(id, new NativeImage(width, height, true), false);
    }

    PixelTexture(Identifier id, StitchRaster.Image picture) {
        this(id, toNative(picture.argb(), picture.width(), picture.height()), false);
    }

    /** Shows other pixels: ARGB, row by row, as many as the texture has. */
    void set(int[] argb) {
        copy(argb, image);
        //#if MC >= 26.4
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.texture(), image.getPixelBytes(), 0, 0, 0, 0, width, height);
        //#else
        texture.upload();
        //#endif
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(id);
        //#if MC >= 26.4
        image.close();
        //#endif
    }

    static NativeImage toNative(int[] argb, int width, int height) {
        NativeImage out = new NativeImage(width, height, false);
        copy(argb, out);
        return out;
    }

    private static void copy(int[] argb, NativeImage out) {
        int width = out.getWidth(), height = out.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int color = argb[y * width + x];
                //#if MC >= 1.21.2
                out.setPixel(x, y, color);
                //#else
                // this version's images keep red and blue the other way round
                out.setPixelRGBA(x, y, (color & 0xFF00FF00) | (color >> 16 & 0xFF) | (color & 0xFF) << 16);
                //#endif
            }
        }
    }
}
