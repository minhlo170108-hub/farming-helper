package io.github.farminghelper.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Turns the numbers into the lines you see on screen. Lines without data are left out. */
public final class HudText {
	public enum Tone {
		TITLE, NORMAL, GOOD, WARN, BAD
	}

	public record Line(String label, String value, Tone tone) {
	}

	/** Everything the HUD needs. {@code session} and {@code spot} can be null. */
	public record State(String title, Session session, Crop crop, Prices prices, GardenInfo info, long milestoneSeconds,
			double x, double z, double yaw, double pitch, Spot spot, double angleTolerance, double laneBlocks,
			double laneSeconds, double laneWarnSeconds, long secondsToContest, long contestSecondsLeft, long now) {
	}

	private HudText() {
	}

	public static List<Line> lines(State s) {
		List<Line> lines = new ArrayList<>();
		lines.add(new Line(s.crop == null ? s.title : s.crop.label, "", Tone.TITLE));
		boolean started = s.session != null && s.session.started();

		if (started) {
			String about = s.session.estimated() ? "~" : "";
			add(lines, "Speed", format("%.1f blocks/s", s.session.blocksPerSecond(s.now)));
			add(lines, "Crops", about + Text.number(s.session.cropsPerMinute(s.now)) + "/min");
			String source = s.crop != null && s.prices.fromBazaar(s.crop) ? " (Bazaar)" : " (NPC)";
			add(lines, "Coins", about + Text.number(s.session.coinsPerHour(s.now)) + "/h" + source);
		}
		GardenInfo.Milestone milestone = s.crop == null ? null : s.info.milestones().get(s.crop);
		if (milestone != null) {
			String eta = s.milestoneSeconds < 0 ? "" : ", " + Text.time(s.milestoneSeconds);
			add(lines, "Milestone", milestone.maxed() ? milestone.tier() + ", maxed"
					: format("%d at %.1f%%", milestone.tier(), milestone.percent()) + eta);
		}

		String angle = format("%.1f / %.1f", Spot.turn(0, s.yaw), s.pitch);
		if (s.spot == null) {
			add(lines, "Angle", angle);
		} else {
			Tone tone = switch (s.spot.fit(s.yaw, s.pitch, s.angleTolerance)) {
				case GOOD -> Tone.GOOD;
				case CLOSE -> Tone.WARN;
				case OFF -> Tone.BAD;
			};
			lines.add(new Line("Angle", angle + ", " + s.spot.hint(s.yaw, s.pitch, s.angleTolerance), tone));
			double distance = s.spot.distance(s.x, s.z);
			if (distance >= 2) {
				add(lines, "Start", format("%.0f blocks ", distance) + s.spot.arrow(s.x, s.z, s.yaw));
			}
		}
		if (s.laneBlocks >= 0) {
			boolean soon = s.laneSeconds >= 0 && s.laneSeconds <= s.laneWarnSeconds;
			String time = s.laneSeconds < 0 ? "" : format(", %.1fs", s.laneSeconds);
			lines.add(new Line("Lane end", format("%.0f blocks", s.laneBlocks) + time, soon ? Tone.WARN : Tone.NORMAL));
		}

		if (s.info.pests() >= 0) {
			lines.add(new Line("Pests", Integer.toString(s.info.pests()), s.info.pests() > 0 ? Tone.BAD : Tone.NORMAL));
		}
		if (s.info.visitors() >= 0) {
			String next = s.info.nextVisitorSeconds() < 0 ? "" : ", next in " + Text.time(s.info.nextVisitorSeconds());
			lines.add(new Line("Visitors", s.info.visitors() + (s.info.visitorQueueFull() ? ", queue full" : next),
					s.info.visitorQueueFull() ? Tone.WARN : Tone.NORMAL));
		}
		if (s.info.inGarden()) {
			String crops = s.info.contestCrops().stream().map(crop -> crop.label).collect(Collectors.joining(", "));
			String when = s.contestSecondsLeft >= 0 ? Text.time(s.contestSecondsLeft) + " left"
					: "in " + Text.time(s.secondsToContest);
			lines.add(new Line("Contest", when + (crops.isEmpty() ? "" : ": " + crops),
					s.contestSecondsLeft >= 0 ? Tone.GOOD : Tone.NORMAL));
		}
		if (started) {
			String about = s.session.estimated() ? "~" : "";
			add(lines, "Session", Text.time(s.session.activeMillis(s.now) / 1_000) + ", " + about
					+ Text.number(s.session.crops()) + " crops, " + about + Text.number(s.session.coins()) + " coins");
		}
		return lines;
	}

	private static void add(List<Line> lines, String label, String value) {
		lines.add(new Line(label, value, Tone.NORMAL));
	}

	private static String format(String pattern, Object... values) {
		return String.format(Locale.ROOT, pattern, values);
	}
}
