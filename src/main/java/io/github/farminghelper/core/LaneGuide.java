package io.github.farminghelper.core;

import java.util.Arrays;

/** Learns where your lanes end by watching where you turn around, then counts down to the next end. */
public final class LaneGuide {
	/** Slower than this (in blocks per tick) counts as standing still. */
	private static final double MIN_SPEED = 0.03;
	/** Shorter walks are steps between lanes, not lanes. */
	private static final double MIN_LANE = 6;
	/** Moving this far in one tick is a teleport. */
	private static final double TELEPORT = 8;
	/** A new direction has to hold this many ticks, so a wobble is not a turn. */
	private static final int TURN_TICKS = 4;

	/** Known lane ends for the four directions: +X, -X, +Z, -Z. */
	private final double[] ends = new double[4];
	private double lastX = Double.NaN;
	private double lastZ;
	private int heading = -1;
	private int turningTo = -1;
	private int turnTicks;
	private double runFrom;
	private double runTo;
	private double speed;
	private boolean warned;

	public LaneGuide() {
		reset();
	}

	public void reset() {
		Arrays.fill(ends, Double.NaN);
		pause();
	}

	/** Call when you are not farming, so walking around is not mistaken for a lane. */
	public void pause() {
		lastX = Double.NaN;
		heading = -1;
		turningTo = -1;
		speed = 0;
	}

	/** Call once per game tick with your position. */
	public void tick(double x, double z) {
		double dx = x - lastX;
		double dz = z - lastZ;
		lastX = x;
		lastZ = z;
		if (Double.isNaN(dx)) return;
		if (Math.abs(dx) > TELEPORT || Math.abs(dz) > TELEPORT) {
			finishRun();
			return;
		}
		boolean alongX = Math.abs(dx) >= Math.abs(dz);
		double step = alongX ? dx : dz;
		if (Math.abs(step) < MIN_SPEED) {
			speed *= 0.8;
			return;
		}
		int now = (alongX ? 0 : 2) + (step > 0 ? 0 : 1);
		double position = alongX ? x : z;
		if (now != heading) {
			if (now != turningTo) {
				turningTo = now;
				turnTicks = 0;
			}
			if (++turnTicks < TURN_TICKS) return;
			finishRun();
			heading = now;
			runFrom = position;
			warned = false;
		}
		turningTo = -1;
		runTo = position;
		speed = speed == 0 ? Math.abs(step) : speed * 0.8 + Math.abs(step) * 0.2;
		// You walked past the end we knew, so it was wrong.
		if (toEnd() < -1.5) ends[heading] = Double.NaN;
	}

	private void finishRun() {
		if (heading >= 0 && Math.abs(runTo - runFrom) >= MIN_LANE) ends[heading] = runTo;
		heading = -1;
		turningTo = -1;
		speed = 0;
	}

	private double toEnd() {
		if (heading < 0) return Double.NaN;
		return (ends[heading] - runTo) * (heading % 2 == 0 ? 1 : -1);
	}

	/** Blocks to the end of this lane, or -1 if it is not known yet. */
	public double blocksLeft() {
		double left = toEnd();
		return Double.isNaN(left) ? -1 : Math.max(0, left);
	}

	/** Seconds to the end of this lane at your current speed, or -1 if it is not known. */
	public double secondsLeft() {
		double left = blocksLeft();
		return left < 0 || speed < MIN_SPEED ? -1 : left / (speed * 20);
	}

	/** True once per lane, when the end is this many seconds away. */
	public boolean shouldWarn(double seconds) {
		double left = secondsLeft();
		if (warned || left < 0 || left > seconds) return false;
		warned = true;
		return true;
	}
}
