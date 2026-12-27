package com.staffview;

import com.staffview.gui.ClickGuiScreen;
import java.util.EnumSet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StaffViewClient implements ClientModInitializer {
	public static final String MOD_ID = "staffview";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static KeyBinding menuKey;
	public static KeyBinding freecamKey;

	/** Module hotkeys that were down last tick, so one press toggles once. */
	private final EnumSet<Module> heldKeys = EnumSet.noneOf(Module.class);

	@Override
	public void onInitializeClient() {
		Config.load();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
		menuKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.staffview.menu", GLFW.GLFW_KEY_RIGHT_ALT, category));
		freecamKey = KeyBindingHelper.registerKeyBinding(
				new KeyBinding("key.staffview.freecam", GLFW.GLFW_KEY_F4, category));

		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> BlockScanner.onChunkLoad(world, chunk));
		ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> BlockScanner.onChunkUnload(world, chunk));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			Freecam.disable();
			BlockScanner.clear();
		});

		// Gizmos are vanilla's own line renderer; this event runs while vanilla is collecting them.
		WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> EspRenderer.render());
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> !Freecam.isActive());
	}

	private void tick(MinecraftClient client) {
		while (menuKey.wasPressed()) {
			if (client.currentScreen != null) {
				continue;
			}
			if (Access.allowed()) {
				client.setScreen(new ClickGuiScreen());
			} else {
				client.inGameHud.setOverlayMessage(Text.literal("StaffView works in singleplayer only"), false);
			}
		}

		long window = client.getWindow().getHandle();
		while (freecamKey.wasPressed()) {
			// F3 + F4 is vanilla's game mode switcher, so leave that combination alone.
			if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_F3) != GLFW.GLFW_PRESS) {
				Freecam.toggle();
			}
		}

		for (Module module : Module.values()) {
			int key = module.settings().key;
			boolean down = key >= 0 && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
			if (!down) {
				heldKeys.remove(module);
			} else if (heldKeys.add(module) && client.currentScreen == null && Access.allowed()) {
				module.settings().enabled = !module.settings().enabled;
				Config.get().save();
				BlockScanner.markDirty();
			}
		}

		if (!Access.allowed() && client.currentScreen instanceof ClickGuiScreen) {
			client.setScreen(null); // for example the world was just opened to LAN
		}
		Freecam.tick();
		BlockScanner.tick(client);
	}
}
