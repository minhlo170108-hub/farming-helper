package io.github.farminghelper.core;

/** A saved farming position: where you stand and where you look. */
public record Spot(float yaw, float pitch, double x, double y, double z) {
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public enum Fit {
		GOOD, CLOSE, OFF
	}

	/** Degrees to turn, the short way round. Positive is right, negative is left. */
	public static double turn(double fromYaw, double toYaw) {
		double turn = (toYaw - fromYaw) % 360;
		if (turn >= 180) return turn - 360;
		return turn < -180 ? turn + 360 : turn;
	}

	public Fit fit(double nowYaw, double nowPitch, double tolerance) {
		double off = Math.max(Math.abs(turn(nowYaw, yaw)), Math.abs(pitch - nowPitch));
		if (off <= tolerance) return Fit.GOOD;
		return off <= tolerance * 10 ? Fit.CLOSE : Fit.OFF;
	}

	/** Says how to reach the saved angle, for example "right 1.3°, down 0.2°". */
	public String hint(double nowYaw, double nowPitch, double tolerance) {
		double right = turn(nowYaw, yaw);
		double down = pitch - nowPitch;
		String hint = "";
		if (Math.abs(right) > tolerance) hint = (right > 0 ? "right " : "left ") + degrees(right);
		if (Math.abs(down) > tolerance) {
			hint += (hint.isEmpty() ? "" : ", ") + (down > 0 ? "down " : "up ") + degrees(down);
		}
		return hint.isEmpty() ? "good" : hint;
	}

	private static String degrees(double value) {
		return String.format(java.util.Locale.ROOT, "%.1f°", Math.abs(value));
	}

	public double distance(double nowX, double nowZ) {
		return Math.hypot(x - nowX, z - nowZ);
	}

	/** An arrow to this spot, as seen from where you look. */
	public String arrow(double nowX, double nowZ, double nowYaw) {
		double yawToSpot = Math.toDegrees(Math.atan2(nowX - x, z - nowZ));
		return ARROWS[Math.floorMod(Math.round(turn(nowYaw, yawToSpot) / 45), 8)];
	}
}
