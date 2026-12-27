package com.staffview;

import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;

/** Decides which entity module, if any, applies to an entity. */
public final class EntityEsp {
	/** Entity types treated as NPCs. Add the ids used by your NPC mod or plugin here. */
	private static final Set<String> NPC_TYPES = Set.of("minecraft:mannequin");

	private EntityEsp() {
	}

	/** The module if this entity should have vanilla's glowing outline, else null. */
	public static Module glowFor(Entity entity) {
		Module module = moduleFor(entity);
		return module != null && module.settings().glow ? module : null;
	}

	/** Returns the module that highlights this entity, or null. */
	public static Module moduleFor(Entity entity) {
		if (!Access.allowed()) {
			return null;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || entity == client.player) {
			return null;
		}
		Module module = categorize(client, entity);
		if (module == null || !module.active()) {
			return null;
		}
		double range = module.settings().range;
		return entity.squaredDistanceTo(client.player) <= range * range ? module : null;
	}

	private static Module categorize(MinecraftClient client, Entity entity) {
		if (isNpc(client, entity)) {
			return Module.NPC;
		}
		if (entity instanceof VillagerEntity) {
			return Module.VILLAGER;
		}
		if (entity instanceof AbstractMinecartEntity) {
			return Module.MINECART;
		}
		if (entity instanceof ArmorStandEntity) {
			return Module.ARMOR_STAND;
		}
		if (entity instanceof ItemFrameEntity) {
			return Module.ITEM_FRAME;
		}
		return null;
	}

	private static boolean isNpc(MinecraftClient client, Entity entity) {
		String id = EntityType.getId(entity.getType()).toString();
		if (NPC_TYPES.contains(id) || id.substring(id.indexOf(':') + 1).contains("npc")) {
			return true;
		}
		// A player model that is missing from the tab list is normally a plugin NPC.
		return entity instanceof PlayerEntity
				&& client.getNetworkHandler() != null
				&& client.getNetworkHandler().getPlayerListEntry(entity.getUuid()) == null;
	}
}
