package io.github.farminghelper.core;

import java.util.EnumSet;
import java.util.Set;

/**
 * Plans the key presses for the practice auto-farmer: walk a lane sideways until a wall stops you, step forward to the
 * next lane, walk back. It only makes the plan. The client decides if it may run, and that is in singleplayer only.
 */
public final class AutoFarmPlanner {
	public enum Key {
		LEFT, RIGHT, FORWARD, ATTACK
	}

	private enum State {
		LANE, NEXT_LANE, DONE
	}

	private static final double STANDING_STILL = 0.02;
	private static final int STUCK_TICKS = 5;
	private static final int NO_CROP_TICKS = 200;
	/** How far you still move after this lets go of a key: up to one step, plus 0.26 blocks of sliding. */
	private static final double SLIDE = 0.37;

	private final double yaw;
	private final double laneStep;
	private State state = State.LANE;
	private boolean goingRight;
	private boolean mayTurnBack = true;
	private boolean first = true;
	private double lanePosition;
	private double lastForward;
	private double lastSide;
	private double walked;
	private int ticksInState;
	private int stuckTicks;
	private int ticksWithoutCrop;
	private String result = "";

	/** The one rule of the auto-farmer: it runs in your own singleplayer world, never on a server. */
	public static boolean mayRun(boolean singleplayer, boolean openToOthers, boolean onServer, boolean localConnection) {
		return singleplayer && localConnection && !openToOthers && !onServer;
	}

	/** @param laneStep blocks between one lane and the next */
	public AutoFarmPlanner(double yaw, double laneStep) {
		this.yaw = Math.toRadians(yaw);
		this.laneStep = laneStep;
	}

	/** Call once per game tick. Returns the keys to hold, which is nothing once the farm is finished. */
	public Set<Key> tick(double x, double z, boolean brokeCrop) {
		double forward = -Math.sin(yaw) * x + Math.cos(yaw) * z;
		double side = -Math.cos(yaw) * x - Math.sin(yaw) * z;
		if (first) {
			first = false;
			lanePosition = forward;
			lastForward = forward;
			lastSide = side;
		}
		double moved = state == State.LANE ? Math.abs(side - lastSide) : Math.abs(forward - lastForward);
		lastForward = forward;
		lastSide = side;
		walked += moved;
		ticksInState++;
		stuckTicks = moved < STANDING_STILL ? stuckTicks + 1 : 0;
		ticksWithoutCrop = brokeCrop ? 0 : ticksWithoutCrop + 1;
		boolean stuck = ticksInState > STUCK_TICKS && stuckTicks >= STUCK_TICKS;

		if (state == State.LANE && stuck) {
			if (walked < 1 && mayTurnBack) {
				// Started next to the wall, so this lane goes the other way.
				goingRight = !goingRight;
				mayTurnBack = false;
				enter(State.LANE);
			} else {
				enter(State.NEXT_LANE);
			}
		} else if (state == State.NEXT_LANE) {
			// Measured from the first lane, so small errors do not add up.
			if (forward >= lanePosition + laneStep - SLIDE) {
				lanePosition += laneStep;
				goingRight = !goingRight;
				mayTurnBack = false;
				enter(State.LANE);
			} else if (stuck) {
				finish("Reached the end of the farm");
			}
		}
		if (state != State.DONE && ticksWithoutCrop >= NO_CROP_TICKS) finish("No crops for 10 seconds");

		return switch (state) {
			case LANE -> EnumSet.of(goingRight ? Key.RIGHT : Key.LEFT, Key.ATTACK);
			case NEXT_LANE -> EnumSet.of(Key.FORWARD, Key.ATTACK);
			case DONE -> EnumSet.noneOf(Key.class);
		};
	}

	private void enter(State next) {
		state = next;
		ticksInState = 0;
		stuckTicks = 0;
		walked = 0;
	}

	private void finish(String why) {
		state = State.DONE;
		result = why;
	}

	public boolean done() {
		return state == State.DONE;
	}

	/** Why it stopped. */
	public String result() {
		return result;
	}
}
