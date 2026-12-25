package io.github.farminghelper.core;

import java.util.Locale;

/** The Garden crops: normal drops per block, NPC price, and what the Bazaar calls them. */
public enum Crop {
	WHEAT("Wheat", "THEORETICAL_HOE_WHEAT", 1, 2.5, "ENCHANTED_WHEAT", "ENCHANTED_HAY_BALE"),
	CARROT("Carrot", "THEORETICAL_HOE_CARROT", 3, 1.5, "ENCHANTED_CARROT", "ENCHANTED_GOLDEN_CARROT"),
	POTATO("Potato", "THEORETICAL_HOE_POTATO", 3, 1.5, "ENCHANTED_POTATO", "ENCHANTED_BAKED_POTATO"),
	NETHER_WART("Nether Wart", "THEORETICAL_HOE_WARTS", 2.5, 1.5, "ENCHANTED_NETHER_STALK", "MUTANT_NETHER_STALK"),
	PUMPKIN("Pumpkin", "PUMPKIN_DICER", 1, 3, "ENCHANTED_PUMPKIN", "POLISHED_PUMPKIN"),
	MELON("Melon Slice", "MELON_DICER", 5, 0.5, "ENCHANTED_MELON", "ENCHANTED_MELON_BLOCK"),
	COCOA_BEANS("Cocoa Beans", "COCO_CHOPPER", 3, 1, "ENCHANTED_COCOA", "ENCHANTED_COOKIE"),
	SUGAR_CANE("Sugar Cane", "THEORETICAL_HOE_CANE", 2, 1.5, "ENCHANTED_SUGAR", "ENCHANTED_SUGAR_CANE"),
	CACTUS("Cactus", "CACTUS_KNIFE", 2, 1.5, "ENCHANTED_CACTUS_GREEN", "ENCHANTED_CACTUS"),
	MUSHROOM("Mushroom", "FUNGI_CUTTER", 1, 3.5, "ENCHANTED_RED_MUSHROOM", "ENCHANTED_HUGE_MUSHROOM_2"),
	SUNFLOWER("Sunflower", "THEORETICAL_HOE_SUNFLOWER", 2, 2, "ENCHANTED_SUNFLOWER", "COMPACTED_SUNFLOWER"),
	MOONFLOWER("Moonflower", "THEORETICAL_HOE_SUNFLOWER", 2, 2, "ENCHANTED_MOONFLOWER", "COMPACTED_MOONFLOWER"),
	WILD_ROSE("Wild Rose", "THEORETICAL_HOE_WILD_ROSE", 2, 2, "ENCHANTED_WILD_ROSE", "COMPACTED_WILD_ROSE");

	/** How many crops go into the first and the second enchanted form. */
	public static final int TIER_ONE = 160;
	public static final int TIER_TWO = 160 * 160;

	public final String label;
	/** How the item id of this crop's farming tool starts. */
	public final String tool;
	public final double baseDrops;
	/** NPC price of one crop, from Hypixel's item list on 2026-12-25. */
	public final double npcPrice;
	public final String tierOneId;
	public final String tierTwoId;

	Crop(String label, String tool, double baseDrops, double npcPrice, String tierOneId, String tierTwoId) {
		this.label = label;
		this.tool = tool;
		this.baseDrops = baseDrops;
		this.npcPrice = npcPrice;
		this.tierOneId = tierOneId;
		this.tierTwoId = tierTwoId;
	}

	/** Finds a crop by the name the game shows, or null. */
	public static Crop byName(String name) {
		String wanted = name.trim().toLowerCase(Locale.ROOT);
		for (Crop crop : values()) {
			if (crop.label.toLowerCase(Locale.ROOT).equals(wanted)) return crop;
		}
		return wanted.equals("melon") ? MELON : null;
	}

	/** Finds the crop a farming tool is made for, or null. */
	public static Crop byTool(String itemId) {
		for (Crop crop : values()) {
			if (itemId.startsWith(crop.tool)) return crop;
		}
		return null;
	}
}
