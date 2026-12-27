package com.staffview.mixin;

import com.staffview.EntityEsp;
import com.staffview.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
	private void staffview$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (EntityEsp.glowFor(entity) != null) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
	private void staffview$noAttack(CallbackInfoReturnable<Boolean> cir) {
		if (Freecam.isActive()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
	private void staffview$noUse(CallbackInfo ci) {
		if (Freecam.isActive()) {
			ci.cancel();
		}
	}

	@Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
	private void staffview$noPick(CallbackInfo ci) {
		if (Freecam.isActive()) {
			ci.cancel();
		}
	}

	@ModifyVariable(method = "handleBlockBreaking", at = @At("HEAD"), argsOnly = true)
	private boolean staffview$noBreaking(boolean breaking) {
		return breaking && !Freecam.isActive();
	}
}
