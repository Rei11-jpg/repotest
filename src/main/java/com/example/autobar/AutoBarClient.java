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

    private static final SmeltClicker SMELT = new SmeltClicker();
    private static boolean enabled = false;   // mining (R)
    private static boolean smelting = false;  // smelting (G)
    private static int cps = 9;               // klik per detik maksimum saat smelting
    private static boolean reading = false;  // masih menunggu gambar layar
    private static long readingSince;
    private static long barSeenAt;           // terakhir kali bar terlihat
    private static int leadMs = 50;          // kompensasi ping

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autobar", "main"));
        KeyBinding toggle = key("key.autobar.toggle", GLFW.GLFW_KEY_R, category);
        KeyBinding less = key("key.autobar.lead_down", GLFW.GLFW_KEY_LEFT_BRACKET, category);
        KeyBinding more = key("key.autobar.lead_up", GLFW.GLFW_KEY_RIGHT_BRACKET, category);

        KeyBinding smelt = key("key.autobar.smelt", GLFW.GLFW_KEY_G, category);
        KeyBinding slower = key("key.autobar.cps_down", GLFW.GLFW_KEY_SEMICOLON, category);
        KeyBinding faster = key("key.autobar.cps_up", GLFW.GLFW_KEY_APOSTROPHE, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                smelting = false; // hanya satu mode yang aktif
                TIMER.reset();
                say(client, enabled ? "§a[AutoBar] ON" : "§c[AutoBar] OFF");
            }
            while (smelt.wasPressed()) {
                smelting = !smelting;
                enabled = false;
                SMELT.reset();
                say(client, smelting ? "§a[AutoBar] Smelting ON" : "§c[AutoBar] Smelting OFF");
            }
            while (slower.wasPressed()) say(client, "[AutoBar] CPS: " + (cps = Math.max(1, cps - 1)));
            while (faster.wasPressed()) say(client, "[AutoBar] CPS: " + (cps = Math.min(20, cps + 1)));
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
        return (enabled || smelting) && client.player != null && client.currentScreen == null;
    }

    public static void onFrame() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!active(client)) {
            TIMER.reset();
            SMELT.reset();
            return;
        }
        long now = System.currentTimeMillis();
        if (reading && now - readingSince < 500) return;
        // Ada bar: cek sekitar 40x per detik. Tidak ada bar: cukup 10x per detik.
        if (now - readingSince < (now - barSeenAt < 1000 ? 25 : 100)) return;
        reading = true;
        readingSince = now;

        ScreenBand.capture(client.getFramebuffer(), (pixels, width, height) -> {
                BarDetector.Bar bar = BarDetector.find(pixels, width, height);
                if (bar != null) barSeenAt = now;
                double delay = System.currentTimeMillis() - now; // umur gambar
                boolean click = smelting
                        ? SMELT.update(bar, now, cps)
                        : enabled && TIMER.update(bar, now, delay + leadMs, MARGIN);
                if (click && active(client)) {
                    KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(client.options.attackKey));
                }
        }, () -> reading = false);
    }
}
