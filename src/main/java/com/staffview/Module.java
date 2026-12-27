package com.staffview;

public enum Module {
	CHEST(Category.STORAGE, "Chest", "Normal, trapped and copper chests", 0xFFAA22),
	ENDER_CHEST(Category.STORAGE, "Ender Chest", "Ender chests", 0x9B30FF),
	BARREL(Category.STORAGE, "Barrel", "Barrels", 0xB5773A),
	SHULKER(Category.STORAGE, "Shulker Box", "Outlined in their own dye colour", 0x956794),

	NPC(Category.ENTITY, "NPC", "Mannequins and NPC entities", 0xFF3355),
	VILLAGER(Category.ENTITY, "Villagers", "Villagers", 0x33DD66),
	MINECART(Category.ENTITY, "Minecarts", "All minecarts, hoppers included", 0x33BBFF),
	ARMOR_STAND(Category.ENTITY, "Armor Stands", "Armor stands", 0xFFFFFF),
	ITEM_FRAME(Category.ENTITY, "Item Frames", "Normal and glow frames", 0xFFEE55),

	SPAWNER_COW(Category.XRAY, "Cow Spawner", "Spawners holding cows", 0x8B5A2B),
	SPAWNER_SPIDER(Category.XRAY, "Spider Spawner", "Spider and cave spider", 0xEE2222),
	SPAWNER_SKELETON(Category.XRAY, "Skeleton Spawner", "Spawners holding skeletons", 0xDDDDDD),
	SPAWNER_GOLEM(Category.XRAY, "Golem Spawner", "Iron golem spawners", 0xBBAA99),
	SPAWNER_OTHER(Category.XRAY, "Other Spawners", "Any other or empty spawner", 0x5577FF),
	DIAMOND(Category.XRAY, "Diamond Block", "Blocks of diamond", 0x44EEDD),
	DEBRIS(Category.XRAY, "Ancient Debris", "Ancient debris", 0xD96C3B),
	NETHERITE(Category.XRAY, "Netherite Block", "Blocks of netherite", 0x8A6A6A),
	DRAGON_HEAD(Category.XRAY, "Dragon Head", "Floor and wall heads", 0xCC44FF),
	PISTON(Category.XRAY, "Piston", "Pistons and sticky pistons", 0xC8A868),
	OBSERVER(Category.XRAY, "Observer", "Observers", 0xAAAAAA),
	LANTERN(Category.XRAY, "Lanterns", "Every lantern variant", 0xFFD27F),

	FREECAM(Category.OTHER, "Freecam", "Fly the camera, body stays put", 0xFFDDCB);

	public enum Category {
		STORAGE("Storage"), ENTITY("Entity"), XRAY("X-Ray"), OTHER("Other"), SETTINGS("Settings");

		public final String title;

		Category(String title) {
			this.title = title;
		}
	}

	public final Category category;
	public final String label;
	public final String description;
	public final int defaultColor;

	Module(Category category, String label, String description, int defaultColor) {
		this.category = category;
		this.label = label;
		this.description = description;
		this.defaultColor = defaultColor;
	}

	public boolean isBlock() {
		return category == Category.STORAGE || category == Category.XRAY;
	}

	public Config.ModuleSettings settings() {
		return Config.get().module(this);
	}

	public int color() {
		int color = settings().color;
		return color < 0 ? defaultColor : color;
	}

	/** True only if switched on AND in singleplayer. */
	public boolean active() {
		return Access.allowed() && settings().enabled;
	}
}
