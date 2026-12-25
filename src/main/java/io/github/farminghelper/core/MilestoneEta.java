package io.github.farminghelper.core;

/** Works out the time to the next crop milestone from how fast its percentage goes up while you farm. */
public final class MilestoneEta {
	private Crop crop;
	private int tier = -1;
	private double lastPercent;
	private double firstPercent;
	private long firstAt = -1;
	private long lastAt = -1;

	/** Call often. {@code activeMillis} is farming time, so breaks do not change the answer. */
	public void update(Crop newCrop, int newTier, double percent, long activeMillis) {
		if (newCrop != crop || newTier != tier || percent < lastPercent) {
			crop = newCrop;
			tier = newTier;
			lastPercent = percent;
			firstAt = -1;
			lastAt = -1;
			return;
		}
		if (percent == lastPercent) return;
		// The number on screen is rounded, so only measure between the moments when it changes.
		if (firstAt < 0) {
			firstAt = activeMillis;
			firstPercent = percent;
		}
		lastAt = activeMillis;
		lastPercent = percent;
	}

	/** Seconds of farming left, or -1 while there is not enough data yet. */
	public long secondsLeft(long activeMillis) {
		if (lastAt <= firstAt || lastPercent <= firstPercent) return -1;
		double percentPerMilli = (lastPercent - firstPercent) / (lastAt - firstAt);
		double left = (100 - lastPercent) / percentPerMilli - (activeMillis - lastAt);
		return Math.max(0, Math.round(left / 1_000));
	}
}
