package com.example.autobar;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class AutoBarClient implements ClientModInitializer {
    private static final double MARGIN = 0.10; // hindari 10% tepi zona
    private static final ClickTimer TIMER = new ClickTimer();

    private static boolean enabled = false;
    private static boolean reading = false;  // masih menunggu gambar layar
    private static long readingSince;
    private static long barSeenAt;           // terakhir kali bar terlihat
    private static int barRow = -1;          // baris bar di layar, supaya cuma area itu yang diambil
    private static long costNanos, reads;    // untuk laporan beban
    private static int leadMs = 50;          // kompensasi ping

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autobar", "main"));
        KeyBinding toggle = key("key.autobar.toggle", GLFW.GLFW_KEY_R, category);
        KeyBinding less = key("key.autobar.lead_down", GLFW.GLFW_KEY_LEFT_BRACKET, category);
        KeyBinding more = key("key.autobar.lead_up", GLFW.GLFW_KEY_RIGHT_BRACKET, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                TIMER.reset();
                say(client, enabled ? "§a[AutoBar] ON" : "§c[AutoBar] OFF");
                if (!enabled && reads > 0) {
                    say(client, String.format("[AutoBar] rata-rata baca layar: %.2f ms", costNanos / 1e6 / reads));
                    costNanos = 0;
                    reads = 0;
                }
            }
            while (less.wasPressed()) say(client, "[AutoBar] Lead: " + (leadMs -= 10) + " ms");
            while (more.wasPressed()) say(client, "[AutoBar] Lead: " + (leadMs += 10) + " ms");
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(name, InputUtil.Type.KEYSYM, code, category));
    }

    private static void say(MinecraftClient client, String text) {
        if (client.player != null) client.player.sendMessage(Text.literal(text), false);
    }

    private static boolean active(MinecraftClient client) {
        return enabled && client.player != null && client.currentScreen == null;
    }

    public static void onFrame() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!active(client)) {
            TIMER.reset();
            return;
        }
        long now = System.currentTimeMillis();
        if (reading && now - readingSince < 500) return;
        // Ada bar: cek sekitar 40x per detik. Tidak ada bar: cukup 10x per detik.
        if (now - readingSince < (now - barSeenAt < 1000 ? 33 : 150)) return;
        reading = true;
        readingSince = now;

        if (now - barSeenAt >= 1000) barRow = -1; // bar hilang: cari lagi di seluruh area

        ScreenBand.capture(client.getFramebuffer(), barRow, (pixels, width, height) -> {
                long readStart = System.nanoTime();
                BarDetector.Bar bar = BarDetector.find(pixels, width, height);
                if (bar != null) {
                    barSeenAt = now;
                    barRow = bar.row();
                }
                costNanos += System.nanoTime() - readStart;
                reads++;
                double delay = System.currentTimeMillis() - now; // umur gambar
                if (TIMER.update(bar, now, delay + leadMs, MARGIN) && active(client)) {
                    KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(client.options.attackKey));
                }
        }, () -> reading = false);
    }
}
