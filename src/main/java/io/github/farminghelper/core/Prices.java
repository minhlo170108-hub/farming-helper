package io.github.farminghelper.core;

import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** What one crop is worth: the NPC price, or the Bazaar instant-sell price of its enchanted form if that is higher. */
public final class Prices {
	/** The Bazaar keeps 1.25% of every sale. */
	private static final double AFTER_TAX = 0.9875;
	private volatile Map<Crop, Double> bazaar = Map.of();

	public double coinsEach(Crop crop) {
		return Math.max(crop.npcPrice, bazaar.getOrDefault(crop, 0.0));
	}

	public boolean fromBazaar(Crop crop) {
		return bazaar.getOrDefault(crop, 0.0) > crop.npcPrice;
	}

	/** Goes back to NPC prices only. */
	public void clearBazaar() {
		bazaar = Map.of();
	}

	/** Reads Hypixel's public Bazaar data. It is a few megabytes, so it is read piece by piece. */
	public void load(Reader json) throws IOException {
		Map<String, Double> sellPrices = new HashMap<>();
		JsonReader reader = new JsonReader(json);
		reader.beginObject();
		while (reader.hasNext()) {
			if (!reader.nextName().equals("products")) {
				reader.skipValue();
				continue;
			}
			reader.beginObject();
			while (reader.hasNext()) sellPrices.put(reader.nextName(), sellPrice(reader));
			reader.endObject();
		}
		reader.endObject();

		Map<Crop, Double> best = new EnumMap<>(Crop.class);
		for (Crop crop : Crop.values()) {
			double tierOne = sellPrices.getOrDefault(crop.tierOneId, 0.0) / Crop.TIER_ONE;
			double tierTwo = sellPrices.getOrDefault(crop.tierTwoId, 0.0) / Crop.TIER_TWO;
			best.put(crop, Math.max(tierOne, tierTwo) * AFTER_TAX);
		}
		bazaar = best;
	}

	private static double sellPrice(JsonReader reader) throws IOException {
		double price = 0;
		reader.beginObject();
		while (reader.hasNext()) {
			if (!reader.nextName().equals("quick_status")) {
				reader.skipValue();
				continue;
			}
			reader.beginObject();
			while (reader.hasNext()) {
				if (reader.nextName().equals("sellPrice")) price = reader.nextDouble();
				else reader.skipValue();
			}
			reader.endObject();
		}
		reader.endObject();
		return price;
	}
}
