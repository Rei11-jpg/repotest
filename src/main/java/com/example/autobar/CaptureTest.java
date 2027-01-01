package com.example.autobar;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;

/** Hanya untuk tes: beberapa kali ambil layar, bandingkan dengan screenshot bawaan. */
public class CaptureTest implements ClientModInitializer {
    private int ticks, round;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!(client.currentScreen instanceof TitleScreen) || client.getOverlay() != null || ++ticks % 10 != 0) return;
            if (round == 6) {
                client.scheduleStop();
                return;
            }
            int n = round++;
            int focus = n % 3 == 0 ? -1 : client.getFramebuffer().textureHeight * 6 / 10;
            ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image ->
                ScreenBand.capture(client.getFramebuffer(), focus, (pixels, w, h) -> {
                    int from = focus < 0 ? (int) (h * 0.30) : focus - (int) (h * 0.12);
                    int to = focus < 0 ? (int) (h * 0.95) : focus + (int) (h * 0.12);
                    int checked = 0, different = 0;
                    for (int y = from; y < to; y += 3) {
                        for (int x = 0; x < w; x += 3) {
                            checked++;
                            if ((pixels.argb(x, y) & 0xFFFFFF) != (image.getColorArgb(x, y) & 0xFFFFFF)) different++;
                        }
                    }
                    System.out.println("CAPTURETEST round=" + n + " focus=" + focus + " checked=" + checked + " different=" + different);
                }, image::close));
        });
    }
}
