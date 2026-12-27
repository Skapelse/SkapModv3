package com.staffview.gui;

import com.staffview.BlockScanner;
import com.staffview.Config;
import com.staffview.Freecam;
import com.staffview.Module;
import com.staffview.StaffViewClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

/** Builds everything that appears in the menu. */
final class Entries {
	private Entries() {
	}

	static List<Entry> all(ClickGuiScreen screen) {
		List<Entry> entries = new ArrayList<>();
		for (Module module : Module.values()) {
			entries.add(module == Module.FREECAM ? freecam(screen) : esp(screen, module));
		}
		Module.Category settings = Module.Category.SETTINGS;
		entries.add(new Entry("theme", "Theme", "Accent, dim and rose image", settings, null, null, () -> List.of(
				Row.picker("accent", "Accent colour", () -> Config.get().accent, v -> Config.get().accent = v),
				Row.slider("dim", "Background dim %", 0, 100, () -> Config.get().dim, v -> Config.get().dim = v),
				Row.toggle("rose", "Rose image", () -> Config.get().rose,
						() -> Config.get().rose = !Config.get().rose))));
		entries.add(new Entry("interface", "Interface", "Layout and GUI scale", settings, null, null, () -> List.of(
				Row.action("Layout", () -> Config.get().sidebar ? "Sidebar" : "Columns",
						() -> Config.get().sidebar = !Config.get().sidebar),
				Row.slider("scale", "GUI scale %", 50, 200, () -> Config.get().guiScale,
						v -> Config.get().guiScale = v))));
		entries.add(new Entry("motion", "Animations", "Speed, or turn them off", settings, null, null, () -> List.of(
				Row.toggle("animations", "Animations", () -> Config.get().animations,
						() -> Config.get().animations = !Config.get().animations),
				Row.slider("animationSpeed", "Speed", 4, 30, () -> Config.get().animationSpeed,
						v -> Config.get().animationSpeed = v))));
		entries.add(new Entry("performance", "Performance", "Limit drawn boxes", settings, null, null, () -> List.of(
				Row.slider("maxBoxes", "Max block boxes", 100, 5000, () -> Config.get().maxHighlights, v -> {
					Config.get().maxHighlights = v;
					BlockScanner.markDirty();
				}))));
		entries.add(new Entry("profiles", "Profiles", "Save and load setups", settings, null, null,
				() -> profiles(screen)));
		return entries;
	}

	private static List<Row> profiles(ClickGuiScreen screen) {
		List<Row> rows = new ArrayList<>();
		rows.add(Row.action("Name", screen::profileFieldText, screen::focusProfileName));
		rows.add(Row.action("Current settings", () -> "Save", screen::saveProfile));
		for (String name : Config.profiles()) {
			rows.add(Row.action(name, () -> "Load", () -> Config.loadProfile(name)));
			rows.add(Row.action("  delete " + name, () -> "Delete", () -> Config.deleteProfile(name)));
		}
		return rows;
	}

	private static Entry esp(ClickGuiScreen screen, Module module) {
		String id = module.name();
		return new Entry(id, module.label, module.description, module.category,
				() -> module.settings().enabled,
				() -> {
					module.settings().enabled = !module.settings().enabled;
					BlockScanner.markDirty();
				},
				() -> {
					Config.ModuleSettings settings = module.settings();
					boolean entity = module.category == Module.Category.ENTITY;
					boolean boxes = !entity || !settings.glow;
					List<Row> rows = new ArrayList<>();
					if (entity) {
						rows.add(Row.toggle(id + "glow", "Glow outline", () -> module.settings().glow,
								() -> module.settings().glow = !module.settings().glow));
					}
					if (module != Module.SHULKER) {
						rows.add(Row.picker(id + "color", "Colour", module::color, v -> module.settings().color = v));
					}
					rows.add(Row.slider(id + "opacity", boxes ? "Opacity %" : "Tracer opacity %", 10, 100,
							() -> module.settings().opacity, v -> module.settings().opacity = v));
					rows.add(Row.slider(id + "width", boxes ? "Outline width" : "Tracer width", 1, 6,
							() -> module.settings().width, v -> module.settings().width = v));
					if (boxes) {
						rows.add(Row.toggle(id + "filled", "Filled box", () -> module.settings().filled,
								() -> module.settings().filled = !module.settings().filled));
					}
					rows.add(Row.slider(id + "range", "Range", 16, 256, () -> module.settings().range, v -> {
						module.settings().range = v;
						BlockScanner.markDirty();
					}));
					rows.add(Row.toggle(id + "tracer", "Tracers", () -> module.settings().tracer,
							() -> module.settings().tracer = !module.settings().tracer));
					rows.add(Row.bind("Keybind", () -> keyName(module.settings().key),
							() -> screen.isCapturing(id), () -> screen.capture(id, code -> module.settings().key = code)));
					return rows;
				});
	}

	private static Entry freecam(ClickGuiScreen screen) {
		return new Entry("FREECAM", Module.FREECAM.label, Module.FREECAM.description, Module.Category.OTHER,
				Freecam::isActive, Freecam::toggle, () -> List.of(
				Row.slider("flySpeed", "Fly speed", 2, 60, () -> Config.get().flySpeed, v -> Config.get().flySpeed = v),
				Row.slider("flyBoost", "Sprint multiplier", 1, 10, () -> Config.get().flyBoost,
						v -> Config.get().flyBoost = v),
				Row.toggle("scrollSpeed", "Scroll changes speed", () -> Config.get().scrollSpeed,
						() -> Config.get().scrollSpeed = !Config.get().scrollSpeed),
				Row.toggle("showBody", "Show my body", () -> Config.get().showBody,
						() -> Config.get().showBody = !Config.get().showBody),
				Row.bind("Keybind", () -> StaffViewClient.freecamKey.getBoundKeyLocalizedText().getString(),
						() -> screen.isCapturing("FREECAM"),
						() -> screen.capture("FREECAM", code -> {
							StaffViewClient.freecamKey.setBoundKey(code < 0
									? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(code));
							net.minecraft.client.option.KeyBinding.updateKeysByCode();
							MinecraftClient.getInstance().options.write();
						}))));
	}

	private static String keyName(int code) {
		return code < 0 ? "None" : InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
	}
}
