package io.github.farminghelper.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Decides when to warn you. Each alert fires once when something changes, not again and again. */
public final class AlertRules {
	public enum Kind {
		PEST, VISITOR, CONTEST, INVENTORY, LANE
	}

	public record Alert(Kind kind, String title, String detail) {
	}

	public record PestSpawn(int amount, String place) {
	}

	private static final Pattern ONE_PEST = Pattern.compile("\\w+! A .{0,4}Pest has appeared in (.+)!");
	private static final Pattern MORE_PESTS = Pattern.compile("\\w+! (\\d{1,3}) .{0,4}Pests? have spawned in (.+)!");
	/** The chat message and the sidebar report the same pest, so ignore the second one for a moment. */
	private static final long SAME_PEST_MILLIS = 5_000;
	private static final long FULL_FOR_MILLIS = 2_000;
	private static final long FULL_AGAIN_MILLIS = 30_000;

	private int lastPests;
	private int lastVisitors;
	private boolean queueWasFull;
	private boolean contestWarned;
	private long lastPestAlert;
	private long fullSince;
	private long lastFullAlert;

	public AlertRules() {
		reset();
	}

	/** Forgets everything. Call this when you change worlds. */
	public void reset() {
		lastPests = 0;
		lastVisitors = -1;
		queueWasFull = false;
		contestWarned = false;
		lastPestAlert = Long.MIN_VALUE / 2;
		fullSince = -1;
		lastFullAlert = Long.MIN_VALUE / 2;
	}

	/** Reads a chat message about new pests, or returns null if it is about something else. */
	public static PestSpawn pestSpawn(String message) {
		String text = Text.clean(message);
		Matcher m = ONE_PEST.matcher(text);
		if (m.matches()) return new PestSpawn(1, m.group(1));
		m = MORE_PESTS.matcher(text);
		return m.matches() ? new PestSpawn(Integer.parseInt(m.group(1)), m.group(2)) : null;
	}

	public Alert pestAlert(PestSpawn spawn, long now) {
		lastPestAlert = now;
		return new Alert(Kind.PEST, spawn.amount() == 1 ? "Pest!" : spawn.amount() + " pests!", spawn.place());
	}

	public List<Alert> check(GardenInfo info, long secondsToContest, int contestWarnSeconds, int emptySlots, long now) {
		List<Alert> alerts = new ArrayList<>();

		if (info.pests() >= 0) {
			if (info.pests() > lastPests && now - lastPestAlert > SAME_PEST_MILLIS) {
				lastPestAlert = now;
				alerts.add(new Alert(Kind.PEST, "Pests!", info.pests() + " alive"));
			}
			lastPests = info.pests();
		}

		if (info.visitors() >= 0) {
			String waiting = info.visitors() + " waiting";
			if (info.visitorQueueFull() && !queueWasFull) {
				alerts.add(new Alert(Kind.VISITOR, "Visitor queue is full", waiting));
			} else if (lastVisitors >= 0 && info.visitors() > lastVisitors) {
				alerts.add(new Alert(Kind.VISITOR, "New visitor", waiting));
			}
			lastVisitors = info.visitors();
			queueWasFull = info.visitorQueueFull();
		}

		if (secondsToContest > contestWarnSeconds) {
			contestWarned = false;
		} else if (!contestWarned) {
			contestWarned = true;
			String crops = info.contestCrops().stream().map(crop -> crop.label).collect(Collectors.joining(", "));
			alerts.add(new Alert(Kind.CONTEST, "Contest in " + Text.time(secondsToContest), crops));
		}

		if (emptySlots > 0) {
			fullSince = -1;
		} else if (fullSince < 0) {
			fullSince = now;
		} else if (now - fullSince >= FULL_FOR_MILLIS && now - lastFullAlert >= FULL_AGAIN_MILLIS) {
			lastFullAlert = now;
			alerts.add(new Alert(Kind.INVENTORY, "Inventory full", "New crops may be lost"));
		}
		return alerts;
	}
}
