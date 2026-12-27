package com.staffview;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.Vec3d;

/**
 * A detached camera. The player entity is never moved or rotated, so nothing about
 * the camera is sent to the server.
 */
public final class Freecam {
	private static boolean active;
	private static Vec3d position = Vec3d.ZERO;
	private static float yaw;
	private static float pitch;
	private static long lastFrame;
	private static boolean previousCulling;
	private static Object startWorld;

	private Freecam() {
	}

	public static boolean isActive() {
		return active;
	}

	public static void toggle() {
		if (active) {
			disable();
		} else {
			enable();
		}
	}

	private static void enable() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!Access.allowed() || client.player == null || !client.player.isAlive()) {
			return;
		}
		position = client.player.getEyePos();
		yaw = client.player.getYaw();
		pitch = client.player.getPitch();
		lastFrame = System.nanoTime();
		startWorld = client.world;
		// Without this, whole chunks vanish while the camera is inside solid blocks.
		previousCulling = client.chunkCullingEnabled;
		client.chunkCullingEnabled = false;
		client.worldRenderer.scheduleTerrainUpdate();
		active = true;
	}

	public static void disable() {
		if (!active) {
			return;
		}
		active = false;
		startWorld = null;
		MinecraftClient client = MinecraftClient.getInstance();
		client.chunkCullingEnabled = previousCulling;
		client.worldRenderer.scheduleTerrainUpdate();
	}

	static void tick() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (active && (!Access.allowed() || client.world != startWorld
				|| client.player == null || !client.player.isAlive())) {
			disable();
		}
	}

	/** Mouse wheel while flying. */
	public static void scroll(double amount) {
		Config config = Config.get();
		config.flySpeed = Math.clamp(config.flySpeed + (int) Math.signum(amount) * 2, 2, 60);
		MinecraftClient.getInstance().inGameHud.setOverlayMessage(
				net.minecraft.text.Text.literal("Fly speed " + config.flySpeed), false);
	}

	/** Mouse input, using the same scale as vanilla's look handling. */
	public static void look(double deltaX, double deltaY) {
		yaw += (float) deltaX * 0.15F;
		pitch = Math.clamp(pitch + (float) deltaY * 0.15F, -90.0F, 90.0F);
	}

	/** Called once per rendered frame, so movement stays smooth at any frame rate. */
	public static void update() {
		MinecraftClient client = MinecraftClient.getInstance();
		long now = System.nanoTime();
		double seconds = Math.min((now - lastFrame) / 1.0e9, 0.1);
		lastFrame = now;
		if (client.currentScreen != null || client.player == null) {
			return;
		}

		GameOptions options = client.options;
		double forward = axis(options.forwardKey.isPressed(), options.backKey.isPressed());
		double right = axis(options.rightKey.isPressed(), options.leftKey.isPressed());
		double up = axis(options.jumpKey.isPressed(), options.sneakKey.isPressed());
		double speed = Config.get().flySpeed * (options.sprintKey.isPressed() ? Config.get().flyBoost : 1) * seconds;

		double radians = Math.toRadians(yaw);
		double sin = Math.sin(radians);
		double cos = Math.cos(radians);
		double x = position.x + (-sin * forward - cos * right) * speed;
		double y = position.y + up * speed;
		double z = position.z + (cos * forward - sin * right) * speed;

		// Stay within render distance of the player.
		double limit = options.getViewDistance().getValue() * 16.0;
		x = Math.clamp(x, client.player.getX() - limit, client.player.getX() + limit);
		y = Math.clamp(y, client.player.getY() - limit, client.player.getY() + limit);
		z = Math.clamp(z, client.player.getZ() - limit, client.player.getZ() + limit);
		position = new Vec3d(x, y, z);
	}

	private static double axis(boolean positive, boolean negative) {
		return (positive ? 1.0 : 0.0) - (negative ? 1.0 : 0.0);
	}

	public static Vec3d position() {
		return position;
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}
}
