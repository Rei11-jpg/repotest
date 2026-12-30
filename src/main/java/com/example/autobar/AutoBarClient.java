package com.example.autobar;

import com.example.autobar.mixin.AttackInvoker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class AutoBarClient implements ClientModInitializer {
    private static final double LEAD_MS = 30; // prediksi ke depan; naikkan kalau telat, turunkan kalau kecepetan
    private static boolean enabled = false;
    private static int pending = 0;           // gambar layar yang belum selesai dibaca
    private static boolean wasInside = false; // supaya 1x klik tiap panah masuk
    private static int session = 0;
    private static double lastX, lastPred;
    private static long lastTime = 0;         // 0 = belum ada data panah

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autobar", "main"));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autobar.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                wasInside = false;
                lastTime = 0;
                session++;
                if (client.player != null) {
                    client.player.sendMessage(Text.literal(
                            enabled ? "§a[AutoBar] ON" : "§c[AutoBar] OFF"), false);
                }
            }
        });
    }

    public static void onFrame(MinecraftClient client) {
        if (!enabled || pending >= 3 || client.player == null || client.currentScreen != null) return;
        pending++;
        int started = session;
        long time = System.nanoTime();
        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
            BarDetector.Result result;
            try (image) {
                result = BarDetector.find(image.getWidth(), image.getHeight(), image::getColorArgb);
            }
            client.execute(() -> {
                pending--;
                if (!enabled || started != session || client.currentScreen != null) return;
                handle(client, result, time);
            });
        });
    }

    private static void handle(MinecraftClient client, BarDetector.Result r, long time) {
        if (r == null) { // bar tidak ada
            wasInside = false;
            lastTime = 0;
            return;
        }
        double ms = (time - lastTime) / 1_000_000.0;
        boolean moving = lastTime != 0 && ms > 0 && ms < 150;
        double pred = r.arrow();
        if (moving) pred += (r.arrow() - lastX) / ms * LEAD_MS;

        // cek lintasan juga, supaya panah cepat tidak "melompati" area oranye
        double from = moving ? lastPred : pred;
        boolean touch = Math.max(from, pred) >= r.start() && Math.min(from, pred) <= r.end();
        boolean inside = pred >= r.start() && pred <= r.end();

        if (touch && !wasInside) {
            ((AttackInvoker) client).autobar$attack(); // klik kiri 1x, langsung
        }
        wasInside = inside;
        lastX = r.arrow();
        lastPred = pred;
        lastTime = time;
    }
}
