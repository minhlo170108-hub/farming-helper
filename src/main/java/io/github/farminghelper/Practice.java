package io.github.farminghelper;

import io.github.farminghelper.core.AutoFarmPlanner;
import io.github.farminghelper.core.AutoFarmPlanner.Key;
import io.github.farminghelper.core.Spot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The practice farm and the auto-farmer. Both work only in your own singleplayer world. Hypixel does not allow mods that
 * play for you, so {@link #allowed} is asked again on every single tick, and there is no setting to turn that off.
 */
final class Practice {
	static final int LANES = 5;
	static final int LENGTH = 24;
	/** One path block and three rows of wheat. */
	private static final int LANE_STEP = 4;
	private static final int HEIGHT = 4;
	/** At this angle the crosshair crosses all three rows of wheat. */
	private static final float PITCH = 28;
	private static final int REGROW_TICKS = 200;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	/** Takes 25 seconds to break by hand. You hold left click all the time, so a soft path would get holes. */
	private static final BlockState PATH = Blocks.IRON_BLOCK.defaultBlockState();
	private static final BlockState SOIL = Blocks.FARMLAND.defaultBlockState()
			.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
	private static final BlockState WHEAT = ((CropBlock) Blocks.WHEAT).getStateForAge(CropBlock.MAX_AGE);

	private record Farm(ServerLevel level, int lanes, int length, List<BlockPos> crops, AABB box, Map<BlockPos, Long> brokenAt) {
	}

	private final Farming farming;
	/** Written by the client and read by the game's own server thread. */
	private volatile Farm farm;
	private AutoFarmPlanner planner;
	private float startYaw;
	private boolean brokeCrop;

	Practice(Farming farming) {
		this.farming = farming;
	}

	/** True only in your own singleplayer world that is not open to others. On every server this is false. */
	static boolean allowed(Minecraft mc) {
		IntegratedServer server = mc.getSingleplayerServer();
		ClientPacketListener connection = mc.getConnection();
		return AutoFarmPlanner.mayRun(mc.hasSingleplayerServer() && server != null, server != null && server.isPublished(),
				mc.getCurrentServer() != null, connection != null && connection.getConnection().isMemoryConnection());
	}

	void toggle(Minecraft mc) {
		if (planner != null) {
			stop(mc, "Auto-farmer stopped.");
		} else if (mc.player == null || !allowed(mc)) {
			farming.tell(mc, "The auto-farmer only works in your own singleplayer world. On servers you farm yourself.");
		} else {
			startYaw = mc.player.getYRot();
			planner = new AutoFarmPlanner(startYaw, LANE_STEP);
			brokeCrop = false;
			farming.tell(mc, "Auto-farmer started. Use the same key or command to stop it.");
		}
	}

	void tick(Minecraft mc) {
		if (planner == null) return;
		LocalPlayer player = mc.player;
		if (player == null || !allowed(mc)) {
			stop(mc, "Auto-farmer stopped. It only works in your own singleplayer world.");
		} else if (mc.gui.screen() != null) {
			stop(mc, "Auto-farmer stopped because a menu opened.");
		} else if (Math.abs(Spot.turn(startYaw, player.getYRot())) > 5) {
			stop(mc, "Auto-farmer stopped because you moved the camera.");
		} else {
			Set<Key> keys = planner.tick(player.getX(), player.getZ(), brokeCrop);
			brokeCrop = false;
			press(mc, keys);
			if (planner.done()) stop(mc, "Auto-farmer stopped: " + planner.result() + ".");
		}
	}

	private static void press(Minecraft mc, Set<Key> keys) {
		mc.options.keyLeft.setDown(keys.contains(Key.LEFT));
		mc.options.keyRight.setDown(keys.contains(Key.RIGHT));
		mc.options.keyUp.setDown(keys.contains(Key.FORWARD));
		mc.options.keyAttack.setDown(keys.contains(Key.ATTACK));
	}

	private void stop(Minecraft mc, String why) {
		planner = null;
		press(mc, Set.of());
		farming.tell(mc, why);
	}

	void cropBroken() {
		brokeCrop = true;
	}

	boolean running() {
		return planner != null;
	}

	boolean hasFarm() {
		return farm != null;
	}

	/** For the game test: true if no path or wall block is missing. */
	boolean undamaged() {
		Farm farm = this.farm;
		if (farm == null) return false;
		BlockPos corner = BlockPos.containing(farm.box.minX, farm.box.minY, farm.box.minZ);
		int solid = 0;
		for (int x = 0; x <= farm.length + 1; x++) {
			for (int z = 0; z <= farm.lanes * LANE_STEP + 1; z++) {
				for (int y = 0; y < 3; y++) if (farm.level.getBlockState(corner.offset(x, y, z)) == PATH) solid++;
			}
		}
		int border = 2 * (farm.length + 2) + 2 * farm.lanes * LANE_STEP;
		return solid == 3 * border + farm.lanes * farm.length;
	}

	/** Forgets the farm when you leave the world. */
	void forget(Minecraft mc) {
		if (planner != null) press(mc, Set.of());
		planner = null;
		farm = null;
	}

	/** Builds a small wheat farm in front of you, facing south, and puts you at its start. */
	void build(Minecraft mc, int lanes, int length) {
		if (mc.player == null || !allowed(mc)) {
			farming.tell(mc, "The practice farm only works in your own singleplayer world.");
			return;
		}
		if (planner != null) stop(mc, "Auto-farmer stopped to build a new farm.");
		IntegratedServer server = mc.getSingleplayerServer();
		UUID id = mc.player.getUUID();
		server.execute(() -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) return;
			ServerLevel level = player.level();
			BlockPos start = player.blockPosition();
			if (start.getY() - 1 < level.getMinY() || start.getY() + HEIGHT > level.getMaxY()) {
				mc.execute(() -> farming.tell(mc, "There is no room for a farm here. Go a bit higher or lower."));
				return;
			}
			farm = place(level, start, lanes, length);
			double x = start.getX() + 0.5;
			double z = start.getZ() + 0.5;
			player.teleportTo(level, x, start.getY(), z, Set.of(), 0, PITCH, true);
			mc.execute(() -> {
				farming.savePracticeSpot(new Spot(0, PITCH, x, start.getY(), z));
				farming.tell(mc, "Practice farm ready. Hold left click and walk left, or start the auto-farmer.");
			});
		});
	}

	private static Farm place(ServerLevel level, BlockPos start, int lanes, int length) {
		int depth = lanes * LANE_STEP;
		List<BlockPos> crops = new ArrayList<>();
		for (int x = -1; x <= length; x++) {
			for (int z = -1; z <= depth; z++) {
				boolean wall = x < 0 || x == length || z < 0 || z == depth;
				for (int up = HEIGHT; up >= 0; up--) {
					BlockState block = wall && up < 2 ? PATH : Blocks.AIR.defaultBlockState();
					level.setBlock(start.offset(x, up, z), block, FLAGS);
				}
				boolean soil = !wall && z % LANE_STEP != 0;
				level.setBlock(start.offset(x, -1, z), soil ? SOIL : PATH, FLAGS);
				// An invisible light above the path keeps the wheat alive under a roof too.
				if (!wall && !soil) level.setBlock(start.offset(x, 2, z), Blocks.LIGHT.defaultBlockState(), FLAGS);
				if (soil) crops.add(start.offset(x, 0, z));
			}
		}
		crops.forEach(crop -> level.setBlock(crop, WHEAT, FLAGS));
		AABB box = new AABB(start.getX() - 1, start.getY() - 1, start.getZ() - 1, start.getX() + length + 1,
				start.getY() + HEIGHT, start.getZ() + depth + 1);
		return new Farm(level, lanes, length, List.copyOf(crops), box, new HashMap<>());
	}

	/** Grows broken wheat back after ten seconds, like crops in the Garden. Runs on the game's own server thread. */
	void regrow(MinecraftServer server) {
		Farm farm = this.farm;
		if (farm == null || server.getTickCount() % 20 != 0) return;
		long now = server.getTickCount();
		for (BlockPos crop : farm.crops) {
			if (!farm.level.isLoaded(crop) || !farm.level.getBlockState(crop).isAir()) {
				farm.brokenAt.remove(crop);
				continue;
			}
			// If the soil is gone, you took the farm apart, so leave that spot alone.
			Block soil = farm.level.getBlockState(crop.below()).getBlock();
			if (soil != Blocks.FARMLAND && soil != Blocks.DIRT) continue;
			if (now - farm.brokenAt.computeIfAbsent(crop, position -> now) < REGROW_TICKS) continue;
			farm.level.setBlock(crop.below(), SOIL, FLAGS);
			farm.level.setBlock(crop, WHEAT, FLAGS);
			farm.brokenAt.remove(crop);
		}
		// Clear the dropped wheat, so it cannot pile up and slow the game down.
		farm.level.getEntitiesOfClass(ItemEntity.class, farm.box,
				item -> item.getItem().is(Items.WHEAT) || item.getItem().is(Items.WHEAT_SEEDS)).forEach(Entity::discard);
	}
}
