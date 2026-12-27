package com.staffview;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Keeps a per-chunk cache of interesting blocks. Chunks are scanned once when they
 * load (a few per tick), then kept current through single-block updates.
 */
public final class BlockScanner {
	/** A block found in a chunk. {@code module} is null for spawners until their mob is read. */
	private record Target(Module module, boolean spawner, int fixedColor) {
	}

	/** {@code fixedColor} is -1 unless the block sets its own colour (shulker boxes). */
	public record Highlight(Box box, Module module, int fixedColor, double distanceSq) {
	}

	private static final long SCAN_BUDGET_NANOS = 2_000_000L;
	private static final int REBUILD_INTERVAL_TICKS = 10;

	private static final Map<Block, Target> CLASSIFIED = new HashMap<>();
	private static final LongLinkedOpenHashSet QUEUE = new LongLinkedOpenHashSet();
	private static final Long2ObjectOpenHashMap<Map<BlockPos, Target>> FOUND = new Long2ObjectOpenHashMap<>();

	private static ClientWorld world;
	private static List<Highlight> visible = List.of();
	private static int ticksSinceRebuild;
	private static boolean dirty;

	private BlockScanner() {
	}

	public static List<Highlight> visible() {
		return visible;
	}

	/** Call after a toggle, colour or range change. */
	public static void markDirty() {
		dirty = true;
	}

	static void clear() {
		QUEUE.clear();
		FOUND.clear();
		visible = List.of();
		world = null;
	}

	private static void useWorld(ClientWorld current) {
		if (world != current) {
			clear();
			world = current;
		}
	}

	static void onChunkLoad(ClientWorld current, WorldChunk chunk) {
		useWorld(current);
		QUEUE.add(chunk.getPos().toLong());
	}

	static void onChunkUnload(ClientWorld current, WorldChunk chunk) {
		useWorld(current);
		long key = chunk.getPos().toLong();
		QUEUE.remove(key);
		if (FOUND.remove(key) != null) {
			dirty = true;
		}
	}

	public static void onBlockChanged(WorldChunk chunk, BlockPos pos, BlockState state) {
		if (chunk.getWorld() != world) {
			return; // for example the integrated server's copy of the world
		}
		long key = chunk.getPos().toLong();
		if (QUEUE.contains(key)) {
			return; // the pending scan will see the new state
		}
		Target target = classify(state);
		Map<BlockPos, Target> blocks = FOUND.get(key);
		if (target != null) {
			if (blocks == null) {
				blocks = new HashMap<>();
				FOUND.put(key, blocks);
			}
			blocks.put(pos.toImmutable(), target);
			dirty = true;
		} else if (blocks != null && blocks.remove(pos) != null) {
			dirty = true;
		}
	}

	static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null) {
			visible = List.of();
			return;
		}
		useWorld(client.world);
		if (!anyBlockModuleActive()) {
			visible = List.of();
			dirty = true;
			return;
		}

		long start = System.nanoTime();
		LongIterator pending = QUEUE.iterator();
		while (pending.hasNext() && System.nanoTime() - start < SCAN_BUDGET_NANOS) {
			long key = pending.nextLong();
			pending.remove();
			scan(key);
		}

		if (++ticksSinceRebuild >= REBUILD_INTERVAL_TICKS || (dirty && ticksSinceRebuild >= 2)) {
			rebuild(client);
		}
	}

	private static boolean anyBlockModuleActive() {
		for (Module module : Module.values()) {
			if (module.isBlock() && module.active()) {
				return true;
			}
		}
		return false;
	}

	private static void scan(long key) {
		WorldChunk chunk = world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key));
		if (chunk == null) {
			FOUND.remove(key);
			return;
		}
		Map<BlockPos, Target> blocks = new HashMap<>();
		ChunkSection[] sections = chunk.getSectionArray();
		for (int i = 0; i < sections.length; i++) {
			ChunkSection section = sections[i];
			// The palette check skips most sections without looking at any blocks.
			if (section.isEmpty() || !section.hasAny(state -> classify(state) != null)) {
				continue;
			}
			int baseY = chunk.sectionIndexToCoord(i) * 16;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						Target target = classify(section.getBlockState(x, y, z));
						if (target != null) {
							BlockPos pos = new BlockPos(chunk.getPos().getStartX() + x, baseY + y,
									chunk.getPos().getStartZ() + z);
							blocks.put(pos, target);
						}
					}
				}
			}
		}
		if (blocks.isEmpty()) {
			FOUND.remove(key);
		} else {
			FOUND.put(key, blocks);
		}
		dirty = true;
	}

	private static Target classify(BlockState state) {
		Block block = state.getBlock();
		Target cached = CLASSIFIED.get(block);
		if (cached != null || CLASSIFIED.containsKey(block)) {
			return cached;
		}
		Target target = createTarget(block);
		CLASSIFIED.put(block, target);
		return target;
	}

	private static Target createTarget(Block block) {
		if (block instanceof ShulkerBoxBlock shulker) {
			DyeColor dye = shulker.getColor();
			int rgb = dye == null ? Module.SHULKER.defaultColor : dye.getEntityColor() & 0xFFFFFF;
			return new Target(Module.SHULKER, false, rgb);
		}
		if (block instanceof LanternBlock) {
			return of(Module.LANTERN);
		}
		if (block instanceof ChestBlock) {
			return of(Module.CHEST); // normal, trapped and copper chests
		}
		return switch (Registries.BLOCK.getId(block).toString()) {
			case "minecraft:ender_chest" -> of(Module.ENDER_CHEST);
			case "minecraft:barrel" -> of(Module.BARREL);
			case "minecraft:dragon_head", "minecraft:dragon_wall_head" -> of(Module.DRAGON_HEAD);
			case "minecraft:netherite_block" -> of(Module.NETHERITE);
			case "minecraft:ancient_debris" -> of(Module.DEBRIS);
			case "minecraft:diamond_block" -> of(Module.DIAMOND);
			case "minecraft:piston", "minecraft:sticky_piston" -> of(Module.PISTON);
			case "minecraft:observer" -> of(Module.OBSERVER);
			case "minecraft:spawner" -> new Target(null, true, -1);
			default -> null;
		};
	}

	private static Target of(Module module) {
		return new Target(module, false, -1);
	}

	/** Reads the mob from the spawner's block entity data. */
	private static Module spawnerModule(BlockPos pos) {
		BlockEntity blockEntity = world.getBlockEntity(pos);
		if (!(blockEntity instanceof MobSpawnerBlockEntity spawner)) {
			return null;
		}
		Entity mob = spawner.getLogic().getRenderedEntity(world, pos);
		if (mob == null) {
			// Empty spawner, or the server did not send its mob.
			return Module.SPAWNER_OTHER;
		}
		return switch (EntityType.getId(mob.getType()).toString()) {
			case "minecraft:cow" -> Module.SPAWNER_COW;
			case "minecraft:spider", "minecraft:cave_spider" -> Module.SPAWNER_SPIDER;
			case "minecraft:skeleton" -> Module.SPAWNER_SKELETON;
			case "minecraft:iron_golem" -> Module.SPAWNER_GOLEM;
			default -> Module.SPAWNER_OTHER;
		};
	}

	private static void rebuild(MinecraftClient client) {
		ticksSinceRebuild = 0;
		dirty = false;
		Config config = Config.get();
		double px = client.player.getX();
		double py = client.player.getY();
		double pz = client.player.getZ();

		List<Highlight> result = new ArrayList<>();
		for (Map<BlockPos, Target> blocks : FOUND.values()) {
			for (Map.Entry<BlockPos, Target> entry : blocks.entrySet()) {
				BlockPos pos = entry.getKey();
				double distanceSq = pos.getSquaredDistance(px, py, pz);
				Target target = entry.getValue();
				Module module = target.spawner() ? spawnerModule(pos) : target.module();
				if (module == null || !module.active()) {
					continue;
				}
				double range = module.settings().range;
				if (distanceSq > range * range) {
					continue;
				}
				result.add(new Highlight(new Box(pos), module, target.fixedColor(), distanceSq));
			}
		}
		result.sort(Comparator.comparingDouble(Highlight::distanceSq));
		int max = config.maxHighlights;
		visible = result.size() > max ? List.copyOf(result.subList(0, max)) : result;
	}
}
