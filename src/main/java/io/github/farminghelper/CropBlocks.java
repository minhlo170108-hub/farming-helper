package io.github.farminghelper;

import io.github.farminghelper.core.Crop;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Tells which Garden crop a block is. */
final class CropBlocks {
	private CropBlocks() {
	}

	/** The crop, or null if this is no crop or it is not ripe yet. */
	static Crop cropOf(BlockState state, boolean night) {
		Block block = state.getBlock();
		if (block instanceof CropBlock crop && !crop.isMaxAge(state)) return null;
		if (block == Blocks.WHEAT) return Crop.WHEAT;
		if (block == Blocks.CARROTS) return Crop.CARROT;
		if (block == Blocks.POTATOES) return Crop.POTATO;
		if (block == Blocks.NETHER_WART) return state.getValue(NetherWartBlock.AGE) == 3 ? Crop.NETHER_WART : null;
		if (block == Blocks.COCOA) return state.getValue(CocoaBlock.AGE) == 2 ? Crop.COCOA_BEANS : null;
		if (block == Blocks.PUMPKIN || block == Blocks.CARVED_PUMPKIN) return Crop.PUMPKIN;
		if (block == Blocks.MELON) return Crop.MELON;
		if (block == Blocks.SUGAR_CANE) return Crop.SUGAR_CANE;
		if (block == Blocks.CACTUS) return Crop.CACTUS;
		if (block == Blocks.RED_MUSHROOM || block == Blocks.BROWN_MUSHROOM) return Crop.MUSHROOM;
		// The same plant is a Sunflower by day and a Moonflower by night.
		if (block == Blocks.SUNFLOWER) return night ? Crop.MOONFLOWER : Crop.SUNFLOWER;
		return block == Blocks.ROSE_BUSH ? Crop.WILD_ROSE : null;
	}
}
