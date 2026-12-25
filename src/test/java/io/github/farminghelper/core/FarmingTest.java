package io.github.farminghelper.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.farminghelper.core.AlertRules.Alert;
import io.github.farminghelper.core.AlertRules.Kind;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Counting, warning, guiding and planning. */
class FarmingTest {
	@Test
	void breaksDoNotLowerYourNumbers() {
		Session session = new Session();
		long now = 1_000_000;
		// One minute at 20 blocks a second, 10 crops each.
		for (int i = 0; i <= 1_200; i++, now += 50) {
			session.blockBroken(Crop.CARROT, now);
			session.cropsGained(10, 1.5, false, now);
		}
		now -= 50;
		assertEquals(20, session.blocksPerSecond(now), 0.5);
		assertEquals(12_000, session.cropsPerMinute(now), 200);
		assertEquals(12_000 * 1.5 * 60, session.coinsPerHour(now), 20_000);
		// Five minutes away, then one more block.
		session.blockBroken(Crop.WHEAT, now + 300_000);
		SessionSummary summary = session.summary("garden");
		assertEquals(60, summary.activeSeconds());
		assertEquals(Crop.CARROT, summary.crop());
		assertEquals(1_202, summary.blocks());
		assertEquals(12_010, summary.cropsPerMinute(), 1);
	}

	@Test
	void theFirstCropsDoNotLookTooFast() {
		Session session = new Session();
		for (long now = 0; now <= 5_000; now += 100) session.blockBroken(Crop.WHEAT, now);
		session.cropsGained(120, 2.5, false, 5_000);
		assertEquals(120 * 12, session.cropsPerMinute(5_000), 1);
	}

	@Test
	void theToolCounterOnlyCountsNewCrops() {
		ToolCounter counter = new ToolCounter();
		assertEquals(0, counter.update("hoe", 5_000));
		assertEquals(120, counter.update("hoe", 5_120));
		assertEquals(0, counter.update("dicer", 90_000));
		assertEquals(0, counter.update("hoe", 6_000));
		assertEquals(5, counter.update("hoe", 6_005));
	}

	@Test
	void milestoneTimeComesFromThePercentage() {
		MilestoneEta eta = new MilestoneEta();
		// 0.1% every 10 seconds, so 1% takes 100 seconds.
		long active = 0;
		for (int step = 0; step <= 10; step++) {
			for (int second = 0; second < 10; second++, active += 1_000) {
				eta.update(Crop.WHEAT, 12, 50 + step / 10.0, active);
			}
		}
		assertEquals(4_900 - 9, eta.secondsLeft(active - 1_000), 5);
		eta.update(Crop.WHEAT, 13, 0, active);
		assertEquals(-1, eta.secondsLeft(active));
	}

	@Test
	void alertsFireOnceWhenSomethingChanges() {
		AlertRules rules = new AlertRules();
		assertEquals(List.of(), rules.check(info(0, 2, false), 900, 60, 5, 0));
		assertEquals(List.of(new Alert(Kind.PEST, "Pests!", "2 alive")), rules.check(info(2, 2, false), 900, 60, 5, 50));
		assertEquals(List.of(), rules.check(info(2, 2, false), 900, 60, 5, 100));
		assertEquals(List.of(new Alert(Kind.VISITOR, "New visitor", "3 waiting")),
				rules.check(info(2, 3, false), 900, 60, 5, 150));
		// The tab list can vanish for a moment. That must not repeat old alerts.
		assertEquals(List.of(), rules.check(GardenInfo.EMPTY, 900, 60, 5, 200));
		assertEquals(List.of(), rules.check(info(2, 3, false), 900, 60, 5, 250));
		assertEquals("Visitor queue is full", rules.check(info(2, 5, true), 900, 60, 5, 300).getFirst().title());
		assertEquals(List.of(), rules.check(info(2, 5, true), 900, 60, 5, 350));
	}

	@Test
	void chatAndSidebarReportAPestOnlyOnce() {
		AlertRules rules = new AlertRules();
		rules.check(info(0, 0, false), 900, 60, 5, 0);
		assertEquals("Pest!", rules.pestAlert(new AlertRules.PestSpawn(1, "Plot - 4"), 1_000).title());
		assertEquals(List.of(), rules.check(info(1, 0, false), 900, 60, 5, 1_500));
		assertEquals(1, rules.check(info(2, 0, false), 900, 60, 5, 60_000).size());
	}

	@Test
	void warnsBeforeAContestAndWhenTheInventoryIsFull() {
		AlertRules rules = new AlertRules();
		assertEquals(List.of(), rules.check(info(0, 0, false), 61, 60, 5, 0));
		assertEquals("Contest in 1m 0s", rules.check(info(0, 0, false), 60, 60, 5, 1_000).getFirst().title());
		assertEquals(List.of(), rules.check(info(0, 0, false), 0, 60, 5, 61_000));
		assertEquals(List.of(), rules.check(info(0, 0, false), 3_599, 60, 0, 62_000));
		assertEquals(Kind.INVENTORY, rules.check(info(0, 0, false), 3_597, 60, 0, 64_000).getFirst().kind());
		assertEquals(List.of(), rules.check(info(0, 0, false), 3_590, 60, 0, 70_000));
		assertEquals("Contest in 58s", rules.check(info(0, 0, false), 58, 60, 5, 3_700_000).getFirst().title());
	}

	private static GardenInfo info(int pests, int visitors, boolean queueFull) {
		return new GardenInfo("Garden", pests, visitors, -1, queueFull, -1, List.of(), Map.of());
	}

	@Test
	void theAngleGuideTurnsTheShortWay() {
		assertEquals(2, Spot.turn(179, -179), 1e-9);
		assertEquals(-2, Spot.turn(-179, 179), 1e-9);
		assertEquals(0, Spot.turn(720, 0), 1e-9);
		Spot spot = new Spot(90, 4.5f, 10, 70, 10);
		assertEquals("good", spot.hint(90.05, 4.5, 0.1));
		assertEquals("right 1.3°, down 0.5°", spot.hint(88.7, 4.0, 0.1));
		assertEquals("left 10.0°", spot.hint(100, 4.5, 0.1));
		assertEquals(Spot.Fit.GOOD, spot.fit(450, 4.5, 0.1));
		assertEquals(Spot.Fit.CLOSE, spot.fit(90.8, 4.5, 0.1));
		assertEquals(Spot.Fit.OFF, spot.fit(95, 4.5, 0.1));
	}

	@Test
	void theArrowPointsAtTheStart() {
		Spot east = new Spot(0, 0, 10, 0, 0);
		// Facing south (0), east is on your left. Facing east (-90), it is straight ahead.
		assertEquals("←", east.arrow(0, 0, 0));
		assertEquals("↑", east.arrow(0, 0, -90));
		assertEquals("→", east.arrow(0, 0, 180));
		assertEquals("↓", east.arrow(0, 0, 90));
		assertEquals("↖", east.arrow(0, 0, -45));
	}

	@Test
	void theLaneGuideLearnsWhereLanesEnd() {
		LaneGuide guide = new LaneGuide();
		double z = 0;
		assertEquals(0, walk(guide, 0, 40, z));
		walkForward(guide, 40, z, z + 4);
		z += 4;
		assertEquals(0, walk(guide, 40, 0, z));
		walkForward(guide, 0, z, z + 4);
		z += 4;
		// Both ends are known now, so every new lane gets exactly one warning.
		assertEquals(1, walk(guide, 0, 40, z));
		walkForward(guide, 40, z, z + 4);
		z += 4;
		for (double x = 40; x > 20; x -= 0.25) guide.tick(x, z);
		assertEquals(20, guide.blocksLeft(), 0.5);
		assertEquals(20 / 5.0, guide.secondsLeft(), 0.2);
	}

	@Test
	void theLaneGuideForgetsAWrongEnd() {
		LaneGuide guide = new LaneGuide();
		walk(guide, 0, 20, 0);
		walk(guide, 20, 0, 0);
		walk(guide, 0, 30, 0);
		assertEquals(-1, guide.blocksLeft());
		walk(guide, 30, 0, 0);
		walk(guide, 0, 25, 0);
		assertEquals(5, guide.blocksLeft(), 0.5);
	}

	/** Walks along X at 5 blocks a second and returns the number of warnings. */
	private static int walk(LaneGuide guide, double from, double to, double z) {
		int warnings = 0;
		double step = to > from ? 0.25 : -0.25;
		for (double x = from; Math.abs(x - to) > 0.01; x += step) {
			guide.tick(x, z);
			if (guide.shouldWarn(1)) warnings++;
		}
		for (int i = 0; i < 5; i++) guide.tick(to, z);
		return warnings;
	}

	private static void walkForward(LaneGuide guide, double x, double from, double to) {
		for (double z = from; z < to; z += 0.25) guide.tick(x, z);
	}

	@Test
	void theAutoFarmerWalksEveryLaneAndStops() {
		// A farm of 5 lanes, 20 blocks long, 4 blocks apart, facing south. Try both ends and the middle.
		for (double start : new double[] {0, 7, 20}) {
			AutoFarmPlanner planner = new AutoFarmPlanner(0, 4);
			double x = start;
			double z = 0;
			double slideZ = 0;
			Set<Long> visited = new TreeSet<>();
			int ticks = 0;
			while (!planner.done() && ticks++ < 5_000) {
				long lane = Math.round(z / 4);
				boolean onLane = Math.abs(z - lane * 4) < 0.4;
				Set<AutoFarmPlanner.Key> keys = planner.tick(x, z, visited.add(lane * 1_000 + Math.round(x)));
				// Facing south, left is east (+X). Walls are at 0 and 20, and behind the last lane.
				if (keys.contains(AutoFarmPlanner.Key.LEFT)) x = Math.min(20, x + 0.215);
				if (keys.contains(AutoFarmPlanner.Key.RIGHT)) x = Math.max(0, x - 0.215);
				slideZ = keys.contains(AutoFarmPlanner.Key.FORWARD) ? 0.215 : slideZ * 0.546;
				z = Math.min(16.2, z + slideZ);
				assertTrue(onLane || slideZ > 0 || keys.isEmpty(), "left the lane at z=" + z);
			}
			assertEquals("Reached the end of the farm", planner.result());
			long fullLanes = 0;
			for (long lane = 0; lane < 5; lane++) {
				long key = lane * 1_000;
				if (visited.contains(key) && visited.contains(key + 10) && visited.contains(key + 20)) fullLanes++;
			}
			assertTrue(fullLanes >= (start == 7 ? 4 : 5), "lanes done from " + start + ": " + fullLanes);
		}
	}

	@Test
	void theAutoFarmerNeverRunsOnAServer() {
		int allowed = 0;
		for (int i = 0; i < 16; i++) {
			if (AutoFarmPlanner.mayRun((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0)) allowed++;
		}
		assertEquals(1, allowed);
		assertTrue(AutoFarmPlanner.mayRun(true, false, false, true));
	}

	@Test
	void theAutoFarmerStopsWithoutCrops() {
		AutoFarmPlanner planner = new AutoFarmPlanner(0, 4);
		double x = 0;
		for (int i = 0; i < 300 && !planner.done(); i++, x += 0.2) planner.tick(x, 0, false);
		assertEquals("No crops for 10 seconds", planner.result());
		assertTrue(planner.tick(x, 0, false).isEmpty());
	}

	@Test
	void settingsSurviveARestartAndDamage(@TempDir Path folder) throws Exception {
		Path file = folder.resolve("config/farminghelper.json");
		Config config = Config.load(file);
		config.pestAlert = false;
		config.spots.put("garden/WHEAT", new Spot(90, 0, 1, 2, 3));
		config.save(file);
		Config loaded = Config.load(file);
		assertFalse(loaded.alertOn(Kind.PEST));
		assertEquals(new Spot(90, 0, 1, 2, 3), loaded.spots.get("garden/WHEAT"));

		Files.writeString(file, "{\"contestWarnSeconds\": -5, \"spots\": null}");
		assertEquals(5, Config.load(file).contestWarnSeconds);
		assertTrue(Config.load(file).spots.isEmpty());

		Files.writeString(file, "{ not json");
		assertTrue(Config.load(file).hud);
		assertTrue(Files.exists(file.resolveSibling("farminghelper.json.broken")));
	}

	@Test
	void sessionsAreKeptAndDamagedLinesSkipped(@TempDir Path folder) throws Exception {
		Path file = folder.resolve("sessions.jsonl");
		SessionStore store = new SessionStore(file);
		assertEquals(List.of(), store.all());
		SessionSummary one = new SessionSummary(1, "garden", Crop.WHEAT, 600, 12_000, 60_000, false, 150_000, 2);
		store.add(one);
		Files.writeString(file, Files.readString(file) + "{broken\n\n");
		store.add(one);
		assertEquals(List.of(one, one), store.all());
		assertEquals(20, one.blocksPerSecond());
		assertEquals(6_000, one.cropsPerMinute());
		assertEquals(900_000, one.coinsPerHour());
	}

	@Test
	void theHudOnlyShowsWhatIsKnown() {
		Prices prices = new Prices();
		List<HudText.Line> empty = HudText.lines(state(null, null, prices, GardenInfo.EMPTY, null));
		assertEquals(List.of("Farming Helper", "Angle"), empty.stream()
				.map(line -> line.tone() == HudText.Tone.TITLE ? line.label() : line.label()).toList());

		Session session = new Session();
		session.blockBroken(Crop.WHEAT, 0);
		session.blockBroken(Crop.WHEAT, 1_000);
		session.cropsGained(100, 2.5, false, 1_000);
		GardenInfo info = new GardenInfo("Garden", 1, 2, 240, false, -1, List.of(Crop.WHEAT),
				Map.of(Crop.WHEAT, new GardenInfo.Milestone(12, 45.3, false)));
		List<HudText.Line> full = HudText.lines(state(session, Crop.WHEAT, prices, info, new Spot(0, 25, 0, 0, 10)));
		assertEquals(List.of("Wheat", "Speed", "Crops", "Coins", "Milestone", "Angle", "Start", "Pests", "Visitors",
				"Contest", "Session"), full.stream().map(HudText.Line::label).toList());
		assertEquals("12 at 45.3%, 5m 0s", full.get(4).value());
		assertEquals("0.0 / 25.0, good", full.get(5).value());
		assertEquals("10 blocks ↑", full.get(6).value());
		assertEquals("2, next in 4m 0s", full.get(8).value());
		assertEquals("in 10m 0s: Wheat", full.get(9).value());
	}

	private static HudText.State state(Session session, Crop crop, Prices prices, GardenInfo info, Spot spot) {
		return new HudText.State("Farming Helper", session, crop, prices, info, 300, 0, 0, 360, 25, spot, 0.1, -1, -1, 1,
				600, -1, 1_000);
	}
}
