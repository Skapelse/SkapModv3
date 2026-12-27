package com.staffview;

import net.minecraft.client.MinecraftClient;

/**
 * The only gate in the mod: everything works in your own singleplayer world and
 * nowhere else. Multiplayer servers and worlds opened to LAN are excluded.
 */
public final class Access {
	private Access() {
	}

	public static boolean allowed() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.world != null && client.isInSingleplayer();
	}
}
