package com.example.autobar;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.gl.Framebuffer;

import java.nio.ByteBuffer;

/**
 * Ambil hanya pita tengah layar (tempat bar), dan baca piksel cuma saat diperlukan.
 * Jauh lebih ringan daripada screenshot satu layar penuh.
 */
final class ScreenBand {
    interface Reader { void read(BarDetector.Pixels pixels, int width, int height); }

    private static final double TOP = 0.30, BOTTOM = 0.95;

    static void capture(Framebuffer framebuffer, Reader reader, Runnable done) {
        GpuTexture texture = framebuffer.getColorAttachment();
        int width = framebuffer.textureWidth, height = framebuffer.textureHeight;
        int top = (int) (height * TOP), bottom = (int) (height * BOTTOM);
        int rows = bottom - top;
        if (texture == null || width <= 0 || rows <= 0) {
            done.run();
            return;
        }
        int pixelSize = texture.getFormat().pixelSize();
        GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "autobar band",
                GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST,
                // Harus seukuran layar penuh: game menolak penampung yang pas seukuran pita.
                (long) width * height * pixelSize);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try {
            // Tekstur dihitung dari bawah, layar dari atas.
            encoder.copyTextureToBuffer(texture, buffer, 0L, () -> {
                try (GpuBuffer.MappedView view = encoder.mapBuffer(buffer, true, false)) {
                    ByteBuffer data = view.data();
                    reader.read((x, y) -> {
                        if (x < 0 || x >= width || y < top || y >= bottom) return 0;
                        int i = ((bottom - 1 - y) * width + x) * pixelSize;
                        return 0xFF000000 | (data.get(i) & 255) << 16 | (data.get(i + 1) & 255) << 8 | (data.get(i + 2) & 255);
                    }, width, height);
                } finally {
                    buffer.close();
                    done.run();
                }
            }, 0, 0, height - bottom, width, rows);
        } catch (RuntimeException e) {
            // Jangan sampai game ikut crash.
            System.err.println("[AutoBar] gagal ambil layar: " + e);
            buffer.close();
            done.run();
        }
    }
}
