package io.github.farminghelper.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;

/** Your settings and saved spots. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public boolean hud = true;
	public int hudX = 6;
	public int hudY = 6;
	public boolean pestAlert = true;
	public boolean visitorAlert = true;
	public boolean contestAlert = true;
	public boolean inventoryAlert = true;
	public boolean laneAlert = true;
	public boolean sound = true;
	public boolean bazaarPrices = true;
	public int contestWarnSeconds = 60;
	public double laneWarnSeconds = 1;
	public double angleTolerance = 0.1;
	/** Saved spots, by place and crop, for example "garden/WHEAT". */
	public Map<String, Spot> spots = new TreeMap<>();

	public boolean alertOn(AlertRules.Kind kind) {
		return switch (kind) {
			case PEST -> pestAlert;
			case VISITOR -> visitorAlert;
			case CONTEST -> contestAlert;
			case INVENTORY -> inventoryAlert;
			case LANE -> laneAlert;
		};
	}

	/** Loads the settings. A damaged file is kept next to the new one, so your saved spots are not lost. */
	public static Config load(Path file) throws IOException {
		if (!Files.exists(file)) return new Config();
		try {
			Config config = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
			if (config != null) return config.repaired();
		} catch (JsonParseException damaged) {
			Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		}
		return new Config();
	}

	/** Puts values that make no sense back into range, in case the file was edited by hand. */
	private Config repaired() {
		if (spots == null) spots = new TreeMap<>();
		spots.values().removeIf(spot -> spot == null);
		hudX = Math.max(0, hudX);
		hudY = Math.max(0, hudY);
		contestWarnSeconds = Math.clamp(contestWarnSeconds, 5, 1_800);
		laneWarnSeconds = Double.isFinite(laneWarnSeconds) ? Math.clamp(laneWarnSeconds, 0.2, 10) : 1;
		angleTolerance = Double.isFinite(angleTolerance) ? Math.clamp(angleTolerance, 0.01, 5) : 0.1;
		return this;
	}

	/** Writes to a second file first, so a crash cannot leave half a settings file. */
	public void save(Path file) throws IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(temporary, GSON.toJson(this), StandardCharsets.UTF_8);
		Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
	}
}
