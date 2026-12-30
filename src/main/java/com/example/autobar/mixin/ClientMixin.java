package com.example.autobar.mixin;

import com.example.autobar.AutoBarClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class ClientMixin {
    // dipanggil tiap frame, setelah layar selesai digambar
    @Inject(method = "render", at = @At("TAIL"))
    private void autobar$frame(boolean tick, CallbackInfo ci) {
        AutoBarClient.onFrame((MinecraftClient) (Object) this);
    }
}
