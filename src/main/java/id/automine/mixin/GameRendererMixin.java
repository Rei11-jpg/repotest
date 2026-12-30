package id.automine.mixin;

import id.automine.AutoMineClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	// Dipanggil setiap frame, setelah HUD selesai digambar.
	@Inject(method = "render", at = @At("TAIL"))
	private void automine$afterRender(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
		AutoMineClient.onFrame();
	}
}
