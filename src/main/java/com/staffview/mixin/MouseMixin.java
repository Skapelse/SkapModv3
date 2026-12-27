package com.staffview.mixin;

import com.staffview.Config;
import com.staffview.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseMixin {
	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void staffview$flySpeed(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (Freecam.isActive() && Config.get().scrollSpeed && MinecraftClient.getInstance().currentScreen == null) {
			Freecam.scroll(vertical);
			ci.cancel();
		}
	}
}
