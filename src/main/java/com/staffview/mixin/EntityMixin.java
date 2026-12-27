package com.staffview.mixin;

import com.staffview.EntityEsp;
import com.staffview.Freecam;
import com.staffview.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
	private void staffview$outlineColor(CallbackInfoReturnable<Integer> cir) {
		Entity self = (Entity) (Object) this;
		if (!self.getEntityWorld().isClient()) {
			return;
		}
		Module module = EntityEsp.glowFor(self);
		if (module != null) {
			cir.setReturnValue(module.color());
		}
	}

	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void staffview$turnCamera(double deltaX, double deltaY, CallbackInfo ci) {
		if (Freecam.isActive() && (Object) this == MinecraftClient.getInstance().player) {
			Freecam.look(deltaX, deltaY);
			ci.cancel();
		}
	}
}
