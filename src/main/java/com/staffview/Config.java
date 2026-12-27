package com.staffview;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Current settings (config/staffview-v2.json) and saved profiles
 * (config/staffview-profiles/). Every module is off by default.
 */
public final class Config {
	public static final class ModuleSettings {
		public boolean enabled;
		public int color = -1; // -1 = the module's default
		public int opacity = 100;
		public int width = 2;
		public boolean filled = true;
		public int range = 64;
		public boolean tracer;
		public boolean glow = true; // entities only
		public int key = -1; // GLFW key code, -1 = unbound
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir();
	private static final Path FILE = DIR.resolve("staffview-v2.json");
	private static final Path PROFILES = DIR.resolve("staffview-profiles");
	private static Config instance = new Config();
	private static List<String> profileNames = new ArrayList<>();

	private Map<String, ModuleSettings> modules = new HashMap<>();
	// Interface
	public boolean sidebar;
	public boolean grid;
	public int guiScale = 100;
	// Theme
	public int accent = 0xFFDDCB;
	public int dim = 90;
	public boolean rose;
	// Animation
	public boolean animations = true;
	public int animationSpeed = 14;
	// Performance
	public int maxHighlights = 1500;
	// Freecam
	public int flySpeed = 12;
	public int flyBoost = 3;
	public boolean scrollSpeed = true;
	public boolean showBody = true;

	public static Config get() {
		return instance;
	}

	public ModuleSettings module(Module module) {
		return modules.computeIfAbsent(module.name(), name -> new ModuleSettings());
	}

	private void sanitize() {
		if (modules == null) {
			modules = new HashMap<>();
		}
		modules.values().removeIf(settings -> settings == null);
		for (ModuleSettings settings : modules.values()) {
			settings.opacity = Math.clamp(settings.opacity, 10, 100);
			settings.width = Math.clamp(settings.width, 1, 6);
			settings.range = Math.clamp(settings.range, 16, 256);
		}
		guiScale = Math.clamp(guiScale, 50, 200);
		accent &= 0xFFFFFF;
		dim = Math.clamp(dim, 0, 100);
		animationSpeed = Math.clamp(animationSpeed, 4, 30);
		maxHighlights = Math.clamp(maxHighlights, 100, 5000);
		flySpeed = Math.clamp(flySpeed, 2, 60);
		flyBoost = Math.clamp(flyBoost, 1, 10);
	}

	private static Config read(Path file) {
		try (Reader reader = Files.newBufferedReader(file)) {
			Config loaded = GSON.fromJson(reader, Config.class);
			if (loaded != null) {
				loaded.sanitize();
			}
			return loaded;
		} catch (IOException | RuntimeException e) {
			StaffViewClient.LOGGER.warn("Could not read {}", file, e);
			return null;
		}
	}

	private void write(Path file) {
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			StaffViewClient.LOGGER.warn("Could not save {}", file, e);
		}
	}

	static void load() {
		if (Files.exists(FILE)) {
			Config loaded = read(FILE);
			if (loaded != null) {
				instance = loaded;
			}
		}
		refreshProfiles();
	}

	public void save() {
		write(FILE);
	}

	public static List<String> profiles() {
		return profileNames;
	}

	private static void refreshProfiles() {
		List<String> names = new ArrayList<>();
		if (Files.isDirectory(PROFILES)) {
			try (Stream<Path> files = Files.list(PROFILES)) {
				files.map(path -> path.getFileName().toString())
						.filter(name -> name.endsWith(".json"))
						.map(name -> name.substring(0, name.length() - 5))
						.sorted()
						.forEach(names::add);
			} catch (IOException e) {
				StaffViewClient.LOGGER.warn("Could not list profiles", e);
			}
		}
		profileNames = names;
	}

	private static Path profilePath(String name) {
		return PROFILES.resolve(name.replaceAll("[^A-Za-z0-9 _-]", "_") + ".json");
	}

	/** Saves the current settings under the given name, or the next free "Profile N". */
	public static void saveProfile(String name) {
		String chosen = name.trim();
		for (int i = 1; chosen.isEmpty(); i++) {
			if (!profileNames.contains("Profile " + i)) {
				chosen = "Profile " + i;
			}
		}
		instance.write(profilePath(chosen));
		refreshProfiles();
	}

	public static void loadProfile(String name) {
		Config loaded = read(profilePath(name));
		if (loaded != null) {
			instance = loaded;
			instance.save();
			BlockScanner.markDirty();
		}
	}

	public static void deleteProfile(String name) {
		try {
			Files.deleteIfExists(profilePath(name));
		} catch (IOException e) {
			StaffViewClient.LOGGER.warn("Could not delete profile {}", name, e);
		}
		refreshProfiles();
	}
}
