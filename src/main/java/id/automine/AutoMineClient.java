package id.automine;

import com.mojang.blaze3d.platform.InputConstants;
import id.automine.mixin.GuiAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.regex.Pattern;

public class AutoMineClient implements ClientModInitializer {
	private static final Pattern PROGRESS = Pattern.compile("\\d+\\s*/\\s*\\d+");
	private static final double MARGIN = 0.15; // hindari 15% tepi kiri dan kanan zona
	private static final ClickTimer TIMER = new ClickTimer();

	private static boolean enabled = true;
	private static boolean requireTitle = true;
	private static int leadMs = 40; // kompensasi ping
	private static boolean capturing;
	private static long captureStartMs;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("automine", "main"));
		KeyMapping toggle = key("key.automine.toggle", GLFW.GLFW_KEY_O, category);
		KeyMapping less = key("key.automine.lead_down", GLFW.GLFW_KEY_LEFT_BRACKET, category);
		KeyMapping more = key("key.automine.lead_up", GLFW.GLFW_KEY_RIGHT_BRACKET, category);
		KeyMapping title = key("key.automine.title_check", GLFW.GLFW_KEY_BACKSLASH, category);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggle.consumeClick()) {
				enabled = !enabled;
				TIMER.reset();
				say(client, "AutoMine: " + (enabled ? "ON" : "OFF"));
			}
			while (less.consumeClick()) say(client, "Lead: " + (leadMs -= 10) + " ms");
			while (more.consumeClick()) say(client, "Lead: " + (leadMs += 10) + " ms");
			while (title.consumeClick()) {
				requireTitle = !requireTitle;
				say(client, "Cek judul x/5: " + (requireTitle ? "ON" : "OFF"));
			}
		});
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, InputConstants.Type.KEYSYM, code, category));
	}

	private static void say(Minecraft client, String text) {
		if (client.player != null) client.player.displayClientMessage(Component.literal(text), true);
	}

	private static boolean active(Minecraft client) {
		if (!enabled || client.player == null || client.screen != null || !client.isWindowActive()) return false;
		if (!requireTitle) return true;
		Component title = ((GuiAccessor) client.gui).automine$getTitle();
		return title != null && PROGRESS.matcher(title.getString()).find();
	}

	public static void onFrame() {
		Minecraft client = Minecraft.getInstance();
		if (!active(client)) {
			TIMER.reset();
			return;
		}
		long now = System.currentTimeMillis();
		// Satu pengambilan gambar pada satu waktu supaya FPS tidak jatuh.
		if (capturing && now - captureStartMs < 500) return;
		capturing = true;
		captureStartMs = now;
		long takenAt = now;

		Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
			try (image) {
				BarDetector.Bar bar = BarDetector.find(image::getPixel, image.getWidth(), image.getHeight());
				double delay = System.currentTimeMillis() - takenAt; // gambar sudah "basi" segini
				if (TIMER.update(bar, takenAt, delay + leadMs, MARGIN) && active(client)) {
					KeyMapping.click(KeyBindingHelper.getBoundKeyOf(client.options.keyAttack));
				}
			} finally {
				capturing = false;
			}
		});
	}
}
