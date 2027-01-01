package com.example.autobar;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.gl.Framebuffer;

import java.nio.ByteBuffer;

/**
 * Ambil hanya bagian layar tempat bar. Penampung dipakai ulang, dan piksel disalin
 * per baris hanya kalau benar-benar dibaca.
 */
final class ScreenBand {
    interface Reader { void read(BarDetector.Pixels pixels, int width, int height); }

    private static final double TOP = 0.30, BOTTOM = 0.95; // saat bar belum ketemu
    private static final double AROUND = 0.12;             // saat posisi bar sudah diketahui

    private static GpuBuffer buffer;
    private static long bufferSize;
    private static boolean busy;
    private static byte[] cache = new byte[0];
    private static boolean[] loaded = new boolean[0];

    static void capture(Framebuffer framebuffer, int focusRow, Reader reader, Runnable done) {
        GpuTexture texture = framebuffer.getColorAttachment();
        int width = framebuffer.textureWidth, height = framebuffer.textureHeight;
        int top = focusRow < 0 ? (int) (height * TOP) : Math.max(0, focusRow - (int) (height * AROUND));
        int bottom = focusRow < 0 ? (int) (height * BOTTOM) : Math.min(height, focusRow + (int) (height * AROUND));
        int rows = bottom - top;
        if (busy || texture == null || width <= 0 || rows <= 0) {
            done.run();
            return;
        }
        try {
            int pixelSize = texture.getFormat().pixelSize();
            // Harus seukuran layar penuh: game menolak penampung yang pas seukuran pita.
            long size = (long) width * height * pixelSize;
            if (buffer == null || bufferSize != size) {
                release();
                buffer = RenderSystem.getDevice().createBuffer(() -> "autobar band",
                        GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_HINT_CLIENT_STORAGE,
                        size);
                bufferSize = size;
            }
            GpuBuffer target = buffer;
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            busy = true;
            // Tekstur dihitung dari bawah, layar dari atas.
            encoder.copyTextureToBuffer(texture, target, 0L, () -> {
                try (GpuBuffer.MappedView view = encoder.mapBuffer(target, true, false)) {
                    ByteBuffer data = view.data();
                    int stride = width * pixelSize;
                    if (cache.length < stride * rows) cache = new byte[stride * rows];
                    if (loaded.length < rows) loaded = new boolean[rows];
                    java.util.Arrays.fill(loaded, false);
                    reader.read((x, y) -> {
                        if (x < 0 || x >= width || y < top || y >= bottom) return 0;
                        int r = bottom - 1 - y;
                        if (!loaded[r]) {
                            data.get(r * stride, cache, r * stride, stride);
                            loaded[r] = true;
                        }
                        int i = r * stride + x * pixelSize;
                        return 0xFF000000 | (cache[i] & 255) << 16 | (cache[i + 1] & 255) << 8 | (cache[i + 2] & 255);
                    }, width, height);
                } finally {
                    busy = false;
                    done.run();
                }
            }, 0, 0, height - bottom, width, rows);
        } catch (RuntimeException e) {
            // Jangan sampai game ikut crash.
            System.err.println("[AutoBar] gagal ambil layar: " + e);
            busy = false;
            release();
            done.run();
        }
    }

    private static void release() {
        if (buffer != null) buffer.close();
        buffer = null;
    }
}
