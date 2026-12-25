package io.github.farminghelper.core;

import java.util.List;
import java.util.Map;

/** What the tab list and the sidebar say right now. A value of -1 means the game does not show it. */
public record GardenInfo(String area, int pests, int visitors, long nextVisitorSeconds, boolean visitorQueueFull,
		long contestSecondsLeft, List<Crop> contestCrops, Map<Crop, Milestone> milestones) {
	public static final GardenInfo EMPTY = new GardenInfo("", -1, -1, -1, false, -1, List.of(), Map.of());

	public record Milestone(int tier, double percent, boolean maxed) {
	}

	public boolean inGarden() {
		return area.endsWith("Garden");
	}
}
