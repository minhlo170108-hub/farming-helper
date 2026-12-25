package io.github.farminghelper.core;

import java.util.ArrayDeque;

/** Answers "how many per second, lately?" by looking at the last few seconds only. */
public final class RateTracker {
	private record Sample(long at, double amount) {
	}

	private final ArrayDeque<Sample> samples = new ArrayDeque<>();
	private final long windowMillis;
	private long runStart;
	private boolean begun;
	private double sum;

	public RateTracker(long windowMillis) {
		this.windowMillis = windowMillis;
	}

	/** Marks the start of a run, so the time until the first amount arrives counts too. */
	public void begin(long now) {
		dropOld(now);
		if (!samples.isEmpty()) return;
		runStart = now;
		begun = true;
	}

	public void add(long now, double amount) {
		dropOld(now);
		if (samples.isEmpty() && !begun) runStart = now;
		begun = false;
		samples.addLast(new Sample(now, amount));
		sum += amount;
	}

	public double perSecond(long now) {
		dropOld(now);
		if (samples.isEmpty()) return 0;
		// At the start of a run, divide by the time so far. Otherwise the first seconds look too slow.
		long span = Math.clamp(now - runStart, 1_000, windowMillis);
		return sum * 1_000 / span;
	}

	private void dropOld(long now) {
		while (!samples.isEmpty() && samples.peekFirst().at <= now - windowMillis) {
			sum -= samples.removeFirst().amount;
		}
		if (samples.isEmpty()) sum = 0;
	}
}
