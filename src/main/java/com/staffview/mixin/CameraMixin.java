package com.staffview.mixin;

import com.staffview.Config;
import com.staffview.EspRenderer;
import com.staffview.Freecam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean thirdPerson;

	@Shadow
	private Vec3d pos;

	@Shadow
	public abstract float getYaw();

	@Shadow
	public abstract float getPitch();

	@Shadow
	protected abstract void setPos(Vec3d pos);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "update", at = @At("TAIL"))
	private void staffview$camera(World area, Entity focused, boolean isThirdPerson, boolean inverseView,
			float tickProgress, CallbackInfo ci) {
		if (Freecam.isActive()) {
			Freecam.update();
			setPos(Freecam.position());
			setRotation(Freecam.yaw(), Freecam.pitch());
			thirdPerson = Config.get().showBody; // true draws the player's own body
		}
		EspRenderer.setCamera(pos, getYaw(), getPitch(), tickProgress);
	}
}
