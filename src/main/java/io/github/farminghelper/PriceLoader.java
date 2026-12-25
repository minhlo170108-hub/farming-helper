package io.github.farminghelper;

import io.github.farminghelper.core.Prices;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Loads Bazaar prices from Hypixel's public data now and then. It sends nothing about you. */
final class PriceLoader {
	private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
	private static final long EVERY_MILLIS = 10 * 60_000;

	private HttpClient http;
	private long lastTry;

	void refresh(Prices prices, long now) {
		if (now - lastTry < EVERY_MILLIS) return;
		lastTry = now;
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
		HttpRequest request = HttpRequest.newBuilder(BAZAAR).timeout(Duration.ofSeconds(30)).build();
		http.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).thenAcceptAsync(response -> {
			try (Reader body = new InputStreamReader(response.body(), StandardCharsets.UTF_8)) {
				if (response.statusCode() != 200) throw new IOException("status " + response.statusCode());
				prices.load(body);
			} catch (IOException | RuntimeException problem) {
				keepOldPrices(problem);
			}
		}).exceptionally(problem -> {
			keepOldPrices(problem);
			return null;
		});
	}

	void refreshSoon() {
		lastTry = 0;
	}

	private static void keepOldPrices(Throwable problem) {
		FarmingHelperClient.LOGGER.warn("Could not load Bazaar prices, keeping the old ones: {}", problem.toString());
	}
}
