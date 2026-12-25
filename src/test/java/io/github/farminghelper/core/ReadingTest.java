package io.github.farminghelper.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Reading game text, times and prices. */
class ReadingTest {
	private static final List<String> TAB = List.of("§b§lArea: §r§7Garden", " Server: §8m12AB", "",
			"§e§lVisitors: §r§f(3)", " §r§aEmissary Carlton", " §r§6Madame Eleanor Q. Goldsworth III", " §r§9Lazy Miner",
			" Next Visitor: §r§b11m", "", "§e§lJacob's Contest:", " Starts In: §e21m 8s", " §e○ §fCactus",
			" §6\uE012 §fCarrot", " §e○ §fMelon", "", "§e§lCrop Milestones:", " Cocoa Beans 31: §r§368%",
			" Potato 32: §r§397.7%", " Wheat 46: §r§c§lMAX");

	@Test
	void readsTheGardenTabList() {
		GardenInfo info = GardenParser.parse(TAB, List.of("§7⏣ §aThe Garden §4§l\uE07F§7 x8"));
		assertTrue(info.inGarden());
		assertEquals(3, info.visitors());
		assertEquals(660, info.nextVisitorSeconds());
		assertFalse(info.visitorQueueFull());
		assertEquals(-1, info.contestSecondsLeft());
		assertEquals(List.of(Crop.CACTUS, Crop.CARROT, Crop.MELON), info.contestCrops());
		assertEquals(new GardenInfo.Milestone(31, 68, false), info.milestones().get(Crop.COCOA_BEANS));
		assertEquals(new GardenInfo.Milestone(32, 97.7, false), info.milestones().get(Crop.POTATO));
		assertTrue(info.milestones().get(Crop.WHEAT).maxed());
		assertEquals(8, info.pests());
	}

	@Test
	void readsARunningContestAndAFullQueue() {
		GardenInfo info = GardenParser.parse(List.of("Area: Garden", "Visitors: (5)", " Next Visitor: Queue Full!",
				"Jacob's Contest: 19m left", " ○ Cocoa Beans GOLD", " ☘ Wheat", " ○ Nether Wart", "Pests:"), List.of());
		assertEquals(19 * 60, info.contestSecondsLeft());
		assertEquals(List.of(Crop.COCOA_BEANS, Crop.WHEAT, Crop.NETHER_WART), info.contestCrops());
		assertTrue(info.visitorQueueFull());
		assertEquals(-1, info.nextVisitorSeconds());
		assertEquals(-1, info.pests());
	}

	@Test
	void countsPestsFromTheSidebar() {
		assertEquals(0, pests(" §7⏣ §aThe Garden"));
		assertEquals(1, pests(" §7⏣ §cThe Garden §4§lൠ§7 x1"));
		// The plot line only counts your own plot, so it must never replace the number for the whole Garden.
		assertEquals(-1, pests(" §aPlot §7- §b4 §4§l\uE018§7 x2"));
		assertEquals(8, pests(" §aPlot §7- §b4 §4§l\uE018§7 x2", " §7⏣ §cThe Garden §4§l\uE07F§7 x8"));
		assertEquals(8, pests(" §7⏣ §cThe Garden §4§l\uE07F§7 x8", " §aPlot §7- §b22a"));
		assertEquals(-1, pests("Purse: 12,345"));
	}

	private static int pests(String... lines) {
		return GardenParser.parse(List.of(), List.of(lines)).pests();
	}

	@Test
	void otherIslandsAreNotTheGarden() {
		assertFalse(GardenParser.parse(List.of("Area: Hub"), List.of("⏣ Village")).inGarden());
		assertFalse(GardenInfo.EMPTY.inGarden());
	}

	@Test
	void readsAndWritesTimesAndNumbers() {
		assertEquals(3_903, Text.seconds("1h 5m 3s"));
		assertEquals(914, Text.seconds("15m14s"));
		assertEquals(-1, Text.seconds("Queue Full!"));
		assertEquals("45s", Text.time(45));
		assertEquals("4m 10s", Text.time(250));
		assertEquals("1h 5m", Text.time(3_903));
		assertEquals("950", Text.number(950));
		assertEquals("32.4K", Text.number(32_400));
		assertEquals("1.00M", Text.number(999_960));
		assertEquals("4.20M", Text.number(4_200_000));
	}

	@Test
	void contestsStartAtQuarterPast() {
		long tenOClock = 1_798_106_400L - 1_798_106_400L % 3_600;
		assertEquals(15 * 60, ContestClock.secondsUntilNext(tenOClock));
		assertEquals(0, ContestClock.secondsUntilNext(tenOClock + 15 * 60));
		assertEquals(3_599, ContestClock.secondsUntilNext(tenOClock + 15 * 60 + 1));
		assertEquals(-1, ContestClock.secondsLeft(tenOClock + 14 * 60));
		assertEquals(20 * 60, ContestClock.secondsLeft(tenOClock + 15 * 60));
		assertEquals(60, ContestClock.secondsLeft(tenOClock + 34 * 60));
		assertEquals(-1, ContestClock.secondsLeft(tenOClock + 35 * 60));
	}

	@Test
	void readsPestMessages() {
		assertEquals(new AlertRules.PestSpawn(1, "Plot - 4"),
				AlertRules.pestSpawn("§6§lGROSS! §7A §6\uE07F Pest §7has appeared in §aPlot §7- §b4§7!"));
		assertEquals(new AlertRules.PestSpawn(4, "The Barn"),
				AlertRules.pestSpawn("YUCK! 4 \uE018 Pest have spawned in The Barn!"));
		assertNull(AlertRules.pestSpawn("[MVP+] Someone: A Pest has appeared in my house"));
	}

	@Test
	void usesTheBetterPrice() throws Exception {
		Prices prices = new Prices();
		assertEquals(2.5, prices.coinsEach(Crop.WHEAT));
		prices.load(new StringReader("""
				{"success":true,"lastUpdated":1,"products":{
				"ENCHANTED_WHEAT":{"product_id":"x","sell_summary":[{"amount":1}],"quick_status":{"sellPrice":480.0,"buyPrice":9}},
				"ENCHANTED_CARROT":{"quick_status":{"sellPrice":80.0}}}}"""));
		assertEquals(480.0 / 160 * 0.9875, prices.coinsEach(Crop.WHEAT), 1e-9);
		assertTrue(prices.fromBazaar(Crop.WHEAT));
		assertEquals(1.5, prices.coinsEach(Crop.CARROT));
		assertFalse(prices.fromBazaar(Crop.CARROT));
	}
}
