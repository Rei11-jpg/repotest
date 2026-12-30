package com.example.autobar;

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
    private boolean enabled = false;
    private boolean reading = false;  // masih menunggu gambar layar
    private boolean wasInside = false; // supaya 1x klik tiap panah masuk
    private int session = 0;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autobar", "main"));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autobar.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                wasInside = false;
                session++;
                if (client.player != null) {
                    client.player.sendMessage(Text.literal(
                            enabled ? "§a[AutoBar] ON" : "§c[AutoBar] OFF"), false);
                }
            }
            if (enabled && !reading && client.player != null && client.currentScreen == null) {
                check(client);
            }
        });
    }

    private void check(MinecraftClient client) {
        reading = true;
        int started = session;
        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
            boolean inside;
            try (image) {
                inside = BarDetector.arrowInOrange(image.getWidth(), image.getHeight(), image::getColorArgb);
            }
            client.execute(() -> {
                reading = false;
                if (!enabled || started != session || client.currentScreen != null) return;
                if (inside && !wasInside) {
                    // sama seperti menekan tombol attack (klik kiri) 1x
                    KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(client.options.attackKey));
                }
                wasInside = inside;
            });
        });
    }
}
