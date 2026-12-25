package io.github.farminghelper.core;

import java.util.EnumMap;
import java.util.Map;

/** Counts one farming session. Only time spent farming counts, so breaks do not lower your numbers. */
public final class Session {
	/** A pause longer than this is a break. */
	static final long BREAK_MILLIS = 10_000;

	private final Map<Crop, Long> blocksByCrop = new EnumMap<>(Crop.class);
	private final RateTracker blockRate = new RateTracker(5_000);
	private final RateTracker cropRate = new RateTracker(60_000);
	private final RateTracker coinRate = new RateTracker(60_000);
	private long startedAt = -1;
	private long lastBlockAt;
	private long activeMillis;
	private long blocks;
	private double crops;
	private double coins;
	private int pests;
	private boolean estimated;

	public void blockBroken(Crop crop, long now) {
		if (!farming(now)) {
			// The tool counter arrives a moment later, but the farming starts here.
			cropRate.begin(now);
			coinRate.begin(now);
		}
		if (startedAt < 0) {
			startedAt = now;
		} else {
			activeMillis += activeSince(now);
		}
		lastBlockAt = now;
		blocks++;
		blocksByCrop.merge(crop, 1L, Long::sum);
		blockRate.add(now, 1);
	}

	/** Adds crops. Use {@code estimate} when the tool has no counter and the amount is worked out. */
	public void cropsGained(double amount, double coinsEach, boolean estimate, long now) {
		crops += amount;
		coins += amount * coinsEach;
		estimated |= estimate;
		cropRate.add(now, amount);
		coinRate.add(now, amount * coinsEach);
	}

	public void pestsSpawned(int amount) {
		if (started()) pests += amount;
	}

	public boolean started() {
		return startedAt >= 0;
	}

	public boolean farming(long now) {
		return started() && now - lastBlockAt <= BREAK_MILLIS;
	}

	public long idleMillis(long now) {
		return started() ? now - lastBlockAt : 0;
	}

	public long activeMillis(long now) {
		return started() ? activeMillis + activeSince(now) : 0;
	}

	private long activeSince(long now) {
		long gap = now - lastBlockAt;
		return gap >= 0 && gap <= BREAK_MILLIS ? gap : 0;
	}

	/** The crop you broke most. */
	public Crop mainCrop() {
		return blocksByCrop.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
	}

	public double blocksPerSecond(long now) {
		return blockRate.perSecond(now);
	}

	public double cropsPerMinute(long now) {
		return cropRate.perSecond(now) * 60;
	}

	public double coinsPerHour(long now) {
		return coinRate.perSecond(now) * 3_600;
	}

	public boolean estimated() {
		return estimated;
	}

	public double crops() {
		return crops;
	}

	public double coins() {
		return coins;
	}

	public int pests() {
		return pests;
	}

	public SessionSummary summary(String place) {
		return new SessionSummary(startedAt, place, mainCrop(), Math.round(activeMillis / 1_000.0), blocks,
				Math.round(crops), estimated, Math.round(coins), pests);
	}
}
