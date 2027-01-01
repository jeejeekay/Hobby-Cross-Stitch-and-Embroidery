package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A texture whose pixels the mod makes itself. The render thread makes it, changes it and lets it go again. */
final class PixelTexture {
    final Identifier id;
    final int width, height;
    private final NativeImage image;
    private final DynamicTexture texture;

    /** Takes over the image. {@code smooth} blends the pixels when it is drawn bigger or smaller. */
    PixelTexture(Identifier id, NativeImage image, boolean smooth) {
        this.id = id;
        this.image = image;
        this.width = image.getWidth();
        this.height = image.getHeight();
        this.texture = new DynamicTexture(id::toString, image) {
            @Override
            public void upload() {
                if (smooth) sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                super.upload();
            }
        };
        Minecraft.getInstance().getTextureManager().register(id, texture);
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
        texture.upload();
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(id);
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
                out.setPixel(x, y, color);
            }
        }
    }
}
