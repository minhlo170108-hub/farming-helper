package io.github.farminghelper.core;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small helpers for reading and writing game text. */
public final class Text {
	private static final Pattern FORMATTING = Pattern.compile("§.");
	private static final Pattern TIME_PART = Pattern.compile("(\\d{1,9})\\s*([dhms])");

	private Text() {
	}

	/** Removes colour codes and extra spaces. */
	public static String clean(String text) {
		return FORMATTING.matcher(text).replaceAll("").replace('\u00a0', ' ').strip();
	}

	/** Seconds in a text like "1h 5m 3s" or "15m14s", or -1 if there is no time in it. */
	public static long seconds(String text) {
		Matcher part = TIME_PART.matcher(text);
		long total = -1;
		while (part.find()) {
			long unit = switch (part.group(2)) {
				case "d" -> 86_400;
				case "h" -> 3_600;
				case "m" -> 60;
				default -> 1;
			};
			total = Math.max(total, 0) + Long.parseLong(part.group(1)) * unit;
		}
		return total;
	}

	/** Writes a time as "45s", "4m 10s" or "1h 5m". */
	public static String time(long seconds) {
		if (seconds < 0) return "?";
		if (seconds < 60) return seconds + "s";
		if (seconds < 3_600) return seconds / 60 + "m " + seconds % 60 + "s";
		return seconds / 3_600 + "h " + seconds % 3_600 / 60 + "m";
	}

	/** Writes a big number as "950", "32.4K", "4.20M" or "1.30B". */
	public static String number(double value) {
		double size = Math.abs(value);
		if (size < 1_000) return String.format(Locale.ROOT, "%.0f", value);
		if (size < 999_950) return String.format(Locale.ROOT, "%.1fK", value / 1e3);
		if (size < 999_995_000) return String.format(Locale.ROOT, "%.2fM", value / 1e6);
		return String.format(Locale.ROOT, "%.2fB", value / 1e9);
	}
}
