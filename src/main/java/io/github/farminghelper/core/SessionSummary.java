package io.github.farminghelper.core;

/** One finished farming session, as it is saved to disk. */
public record SessionSummary(long startedAt, String place, Crop crop, long activeSeconds, long blocks, double crops,
		boolean estimated, double coins, int pests) {
	public double blocksPerSecond() {
		return activeSeconds == 0 ? 0 : (double) blocks / activeSeconds;
	}

	public double cropsPerMinute() {
		return activeSeconds == 0 ? 0 : crops * 60 / activeSeconds;
	}

	public double coinsPerHour() {
		return activeSeconds == 0 ? 0 : coins * 3_600 / activeSeconds;
	}
}
