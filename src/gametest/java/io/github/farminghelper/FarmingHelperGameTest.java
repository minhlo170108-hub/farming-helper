package io.github.farminghelper;

import com.mojang.authlib.GameProfile;
import io.github.farminghelper.core.Crop;
import io.github.farminghelper.core.GardenInfo;
import io.github.farminghelper.core.Session;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;

/**
 * Starts the real game. The first part lets the auto-farmer farm the whole practice farm. The second part shows the mod a
 * tab list and sidebar like the Garden's, and farms by hand there. The parts can run on their own, at the same time.
 */
public final class FarmingHelperGameTest implements FabricClientGameTest {
	/** The lines of the Garden's tab list, in the way Hypixel writes them. */
	private static final List<String> GARDEN_TAB = List.of("Area: Garden", " Server: m12AB", " ", "Visitors: (3)",
			" Emissary Carlton", " Lazy Miner", " Next Visitor: 11m", " ", "Jacob's Contest:", " Starts In: 21m 8s",
			" ○ Cactus", " ☘ Wheat", " ○ Melon", " ", "Crop Milestones:", " Wheat 31: 68.3%");

	/** "practice" or "garden" to run one part, or empty to run both. */
	private static final String PART = System.getProperty("farminghelper.part", "");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			if (!PART.equals("garden")) {
				buildFarm(context);
				autoFarmer(context, server);
			}
			if (!PART.equals("practice")) {
				buildFarm(context);
				garden(context, server);
				settings(context);
			}
		}
	}

	private static void buildFarm(ClientGameTestContext context) {
		// A small farm is enough to turn both ways and to reach the end.
		context.runOnClient(mc -> FarmingHelperClient.farming().practice.build(mc, 3, 12));
		context.waitFor(mc -> FarmingHelperClient.farming().practice.hasFarm());
		context.waitTicks(20);
		context.takeScreenshot("practice-farm");
	}

	private static void autoFarmer(ClientGameTestContext context, TestServerContext server) {
		command(context, "fh auto");
		context.waitTicks(30);
		check(context.computeOnClient(mc -> FarmingHelperClient.farming().practice.running()), "the auto-farmer runs");
		context.takeScreenshot("auto-farmer");
		context.waitFor(mc -> !FarmingHelperClient.farming().practice.running(), 700);
		double crops = crops(context);
		double endZ = context.computeOnClient(mc -> mc.player.getZ());
		System.out.println("RESULT auto-farmer broke " + crops + " wheat, stopped at z=" + endZ);
		check(crops >= 103, "at least 103 of the 108 wheat were farmed, got " + crops);
		check(context.computeOnClient(mc -> !mc.options.keyAttack.isDown() && !mc.options.keyLeft.isDown()
				&& !mc.options.keyRight.isDown() && !mc.options.keyUp.isDown()), "all keys are released");
		check(server.computeOnServer(game -> FarmingHelperClient.farming().practice.undamaged()), "the farm has no holes");
	}

	private static void garden(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("scoreboard objectives add garden dummy \"SKYBLOCK\"");
		server.runCommand("scoreboard objectives setdisplay sidebar garden");
		server.runCommand("team add place");
		server.runCommand("team modify place prefix \" ⏣ The Garden ൠ x2\"");
		server.runCommand("team join place line");
		server.runCommand("scoreboard players set line garden 1");
		server.runCommand("item replace entity @p weapon.mainhand with diamond_hoe[custom_data={id:\"THEORETICAL_HOE_WHEAT_3\","
				+ "uuid:\"test\",farmed_cultivating:5000L}]");
		server.runOnServer(FarmingHelperGameTest::sendGardenTab);
		context.waitTicks(15);

		GardenInfo info = context.computeOnClient(mc -> FarmingHelperClient.farming().info());
		System.out.println("RESULT garden info " + info);
		check(info.inGarden() && info.pests() == 2 && info.visitors() == 3, "the Garden is recognised");
		check(info.contestCrops().equals(List.of(Crop.CACTUS, Crop.WHEAT, Crop.MELON)), "the contest crops are read");
		context.takeScreenshot("garden-pest-alert");

		command(context, "fh save");
		check(context.computeOnClient(mc -> FarmingHelperClient.farming().config.spots.containsKey("garden/WHEAT")),
				"the start spot is saved for the crop of the tool");

		double start = crops(context);
		// Farm three lanes by hand: hold left click, walk to the wall, step to the next lane, walk back.
		context.getInput().holdKey(options -> options.keyAttack);
		context.getInput().holdKeyFor(options -> options.keyLeft, 65);
		context.getInput().holdKeyFor(options -> options.keyUp, 18);
		context.getInput().holdKeyFor(options -> options.keyRight, 65);
		context.getInput().holdKeyFor(options -> options.keyUp, 18);
		context.getInput().holdKey(options -> options.keyLeft);
		context.waitTicks(15);
		double before = crops(context);
		check(before == start, "with a tool counter, broken blocks are not counted as crops, got " + (before - start));
		double speed = context.computeOnClient(mc -> FarmingHelperClient.farming().session().blocksPerSecond(System.currentTimeMillis()));
		check(speed > 5, "blocks per second while farming by hand, got " + speed);
		server.runCommand("item replace entity @p weapon.mainhand with diamond_hoe[custom_data={id:\"THEORETICAL_HOE_WHEAT_3\","
				+ "uuid:\"test\",farmed_cultivating:5120L}]");
		context.waitTicks(15);
		double after = crops(context);
		check(after - before == 120, "the tool counter added 120 crops, got " + (after - before));
		check(context.computeOnClient(mc -> FarmingHelperClient.farming().lines().stream()
				.anyMatch(line -> line.label().equals("Lane end"))), "the lane guide learned where the lane ends");
		System.out.println("RESULT screen " + context.computeOnClient(mc -> FarmingHelperClient.farming().lines()));
		context.takeScreenshot("garden-numbers");
		context.getInput().releaseKey(options -> options.keyLeft);
		context.getInput().releaseKey(options -> options.keyAttack);
	}

	private static double crops(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			Session session = FarmingHelperClient.farming().session();
			return session == null ? 0 : session.crops();
		});
	}

	/** Sends made-up tab list entries, which is also how Hypixel fills its tab list. */
	private static void sendGardenTab(MinecraftServer server) {
		List<Entry> entries = new ArrayList<>();
		for (int i = 0; i < GARDEN_TAB.size(); i++) {
			UUID id = new UUID(7, i);
			entries.add(new Entry(id, new GameProfile(id, "!A-" + (char) ('a' + i)), true, 0, GameType.SURVIVAL,
					Component.literal(GARDEN_TAB.get(i)), false, 100 - i, null));
		}
		ClientboundPlayerInfoUpdatePacket packet = new ClientboundPlayerInfoUpdatePacket(EnumSet.of(Action.ADD_PLAYER,
				Action.UPDATE_LISTED, Action.UPDATE_DISPLAY_NAME, Action.UPDATE_LIST_ORDER), List.of());
		try {
			Field field = ClientboundPlayerInfoUpdatePacket.class.getDeclaredField("entries");
			field.setAccessible(true);
			field.set(packet, entries);
		} catch (ReflectiveOperationException problem) {
			throw new IllegalStateException(problem);
		}
		server.getPlayerList().getPlayers().forEach(player -> player.connection.send(packet));
	}

	private static void settings(ClientGameTestContext context) {
		command(context, "fh");
		context.waitForScreen(SettingsScreen.class);
		context.waitTicks(5);
		context.takeScreenshot("settings");
		context.clickScreenButton("Done");
		context.waitTicks(2);
	}

	private static void command(ClientGameTestContext context, String command) {
		context.runOnClient(mc -> mc.getConnection().sendCommand(command));
		context.waitTick();
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Failed: " + what);
		System.out.println("CHECKED " + what);
	}
}
