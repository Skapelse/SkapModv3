package com.staffview;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Draws boxes and tracers through walls. Glow outlines are handled by vanilla. */
public final class EspRenderer {
	private static Vec3d tracerStart = Vec3d.ZERO;
	private static float tickProgress;

	private EspRenderer() {
	}

	/** Called by the camera mixin every frame. */
	public static void setCamera(Vec3d position, float yaw, float pitch, float progress) {
		double yawRad = Math.toRadians(yaw);
		double pitchRad = Math.toRadians(pitch);
		// One block ahead of the camera, so tracers start at the crosshair.
		tracerStart = position.add(-Math.sin(yawRad) * Math.cos(pitchRad), -Math.sin(pitchRad),
				Math.cos(yawRad) * Math.cos(pitchRad));
		tickProgress = progress;
	}

	static void render() {
		if (!Access.allowed()) {
			return;
		}
		for (BlockScanner.Highlight highlight : BlockScanner.visible()) {
			Module module = highlight.module();
			int rgb = highlight.fixedColor() >= 0 ? highlight.fixedColor() : module.color();
			box(highlight.box(), module, rgb);
			if (module.settings().tracer) {
				tracer(highlight.box().getCenter(), module, rgb);
			}
		}

		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || !anyEntityModuleActive()) {
			return;
		}
		for (Entity entity : client.world.getEntities()) {
			Module module = EntityEsp.moduleFor(entity);
			if (module == null) {
				continue;
			}
			Config.ModuleSettings settings = module.settings();
			if (settings.glow && !settings.tracer) {
				continue;
			}
			Vec3d position = entity.getLerpedPos(tickProgress);
			if (!settings.glow) {
				box(entity.getBoundingBox().offset(position.x - entity.getX(), position.y - entity.getY(),
						position.z - entity.getZ()), module, module.color());
			}
			if (settings.tracer) {
				tracer(position.add(0, entity.getHeight() / 2.0, 0), module, module.color());
			}
		}
	}

	private static boolean anyEntityModuleActive() {
		for (Module module : Module.values()) {
			if (module.category == Module.Category.ENTITY && module.active()) {
				return true;
			}
		}
		return false;
	}

	private static void box(Box box, Module module, int rgb) {
		Config.ModuleSettings settings = module.settings();
		int stroke = (settings.opacity * 255 / 100 << 24) | rgb;
		DrawStyle style = settings.filled
				? DrawStyle.filledAndStroked(stroke, settings.width, (settings.opacity * 64 / 100 << 24) | rgb)
				: DrawStyle.stroked(stroke, settings.width);
		GizmoDrawing.box(box, style).ignoreOcclusion();
	}

	private static void tracer(Vec3d target, Module module, int rgb) {
		Config.ModuleSettings settings = module.settings();
		int color = (settings.opacity * 255 / 100 << 24) | rgb;
		GizmoDrawing.line(tracerStart, target, color, settings.width).ignoreOcclusion();
	}
}
