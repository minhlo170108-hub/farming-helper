package io.github.farminghelper.core;

/** Jacob's contests start at quarter past every hour and last one SkyBlock day, which is 20 minutes. */
public final class ContestClock {
	private static final long HOUR = 3_600;
	private static final long START = 15 * 60;
	private static final long LENGTH = 20 * 60;

	private ContestClock() {
	}

	public static long secondsUntilNext(long epochSeconds) {
		return Math.floorMod(START - epochSeconds, HOUR);
	}

	/** Seconds left in the running contest, or -1 if none is running. */
	public static long secondsLeft(long epochSeconds) {
		long left = START + LENGTH - Math.floorMod(epochSeconds, HOUR);
		return left > 0 && left <= LENGTH ? left : -1;
	}
}
