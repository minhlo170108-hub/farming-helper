package io.github.farminghelper;

import io.github.farminghelper.core.AlertRules;
import io.github.farminghelper.core.Config;
import io.github.farminghelper.core.ContestClock;
import io.github.farminghelper.core.Crop;
import io.github.farminghelper.core.GardenInfo;
import io.github.farminghelper.core.HudText;
import io.github.farminghelper.core.LaneGuide;
import io.github.farminghelper.core.MilestoneEta;
import io.github.farminghelper.core.Prices;
import io.github.farminghelper.core.Session;
import io.github.farminghelper.core.SessionStore;
import io.github.farminghelper.core.SessionSummary;
import io.github.farminghelper.core.Spot;
import io.github.farminghelper.core.Text;
import io.github.farminghelper.core.ToolCounter;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;

/** Follows your farming: what you break, where you stand and what the game tells you. It never presses a key. */
final class Farming {
	private static final String GARDEN = "garden";
	private static final String PRACTICE = "practice";
	private static final long SESSION_OVER_MILLIS = 5 * 60_000;
	private static final long WORTH_SAVING_SECONDS = 60;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH);

	final Config config;
	final Practice practice = new Practice(this);
	private final String modName;
	private final Path configFile;
	private final SessionStore store;
	private final Prices prices = new Prices();
	private final PriceLoader priceLoader = new PriceLoader();
	private final AlertRules alerts = new AlertRules();
	private final LaneGuide lanes = new LaneGuide();
	private final ToolCounter toolCounter = new ToolCounter();

	private MilestoneEta milestoneEta = new MilestoneEta();
	private GardenInfo info = GardenInfo.EMPTY;
	private Session session;
	private String sessionPlace;
	private Crop brokenCrop;
	private Crop toolCrop;
	private boolean toolCounts;
	private List<HudText.Line> lines = List.of();
	private int ticks;

	Farming(String modName, Path configFolder) {
		this.modName = modName;
		configFile = configFolder.resolve("farminghelper.json");
		store = new SessionStore(configFolder.resolve("farminghelper-sessions.jsonl"));
		config = loadConfig(configFile);
	}

	private static Config loadConfig(Path file) {
		try {
			return Config.load(file);
		} catch (IOException problem) {
			FarmingHelperClient.LOGGER.error("Could not read the settings, using the normal ones", problem);
			return new Config();
		}
	}

	void saveConfig() {
		try {
			config.save(configFile);
		} catch (IOException problem) {
			FarmingHelperClient.LOGGER.error("Could not save the settings", problem);
		}
	}

	/** Runs 20 times a second. */
	void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (ticks % 10 == 0) info = GardenReader.read(mc);
		if (ticks % 5 == 0) readTool(player.getInventory().getSelectedItem(), now);
		ticks++;

		boolean farming = session != null && session.farming(now);
		if (farming) {
			lanes.tick(player.getX(), player.getZ());
			if (lanes.shouldWarn(config.laneWarnSeconds) && config.laneAlert) {
				play(mc, SoundEvents.NOTE_BLOCK_HAT.value(), 1.2f);
			}
		} else {
			lanes.pause();
		}

		if (session != null) {
			GardenInfo.Milestone milestone = info.milestones().get(crop());
			if (milestone != null && !milestone.maxed()) {
				milestoneEta.update(crop(), milestone.tier(), milestone.percent(), session.activeMillis(now));
			}
			if (session.idleMillis(now) > SESSION_OVER_MILLIS) endSession(mc);
		}

		if (info.inGarden()) {
			long untilContest = ContestClock.secondsUntilNext(now / 1_000);
			alerts.check(info, untilContest, config.contestWarnSeconds, emptySlots(player), now)
					.forEach(alert -> show(mc, alert));
			if (farming && config.bazaarPrices) priceLoader.refresh(prices, now);
		}
		practice.tick(mc);
		lines = hudLines(mc, player, now);
	}

	/** Where you farm: the Garden, your own singleplayer world, or null for anywhere else. */
	private String place(Minecraft mc) {
		if (info.inGarden()) return GARDEN;
		return Practice.allowed(mc) ? PRACTICE : null;
	}

	/** The crop of the tool in your hand, or else the one you broke last. */
	private Crop crop() {
		// Sunflowers and Moonflowers share a tool, so there the broken block knows better.
		boolean sameTool = brokenCrop != null && toolCrop != null && brokenCrop.tool.equals(toolCrop.tool);
		return toolCrop == null || sameTool ? brokenCrop : toolCrop;
	}

	/** Farming tools carry a crop counter that the game shows you too. Its change is the crops you got. */
	private void readTool(ItemStack item, long now) {
		CompoundTag data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		String id = data.getStringOr("id", "");
		long count = data.getLongOr("farmed_cultivating", data.getLongOr("mined_crops", -1));
		toolCrop = Crop.byTool(id);
		toolCounts = count >= 0;
		if (!toolCounts) return;
		long gained = toolCounter.update(data.getStringOr("uuid", id), count);
		if (gained > 0 && session != null && crop() != null) {
			session.cropsGained(gained, prices.coinsEach(crop()), false, now);
		}
	}

	void blockBroken(Minecraft mc, BlockState state) {
		boolean night = mc.level != null && Math.floorMod(mc.level.getOverworldClockTime(), 24_000L) >= 12_000;
		Crop crop = CropBlocks.cropOf(state, night);
		String place = place(mc);
		if (crop == null || place == null) return;
		if (session == null) {
			session = new Session();
			sessionPlace = place;
			milestoneEta = new MilestoneEta();
		}
		long now = System.currentTimeMillis();
		brokenCrop = crop;
		session.blockBroken(crop, now);
		// Without a counter the best we can do is the normal drops, without Farming Fortune.
		if (!toolCounts) session.cropsGained(crop.baseDrops, prices.coinsEach(crop), true, now);
		practice.cropBroken();
	}

	void gameMessage(Minecraft mc, String text) {
		if (!info.inGarden()) return;
		AlertRules.PestSpawn spawn = AlertRules.pestSpawn(text);
		if (spawn == null) return;
		if (session != null) session.pestsSpawned(spawn.amount());
		show(mc, alerts.pestAlert(spawn, System.currentTimeMillis()));
	}

	void joined() {
		info = GardenInfo.EMPTY;
		alerts.reset();
		lanes.reset();
	}

	void left(Minecraft mc) {
		practice.forget(mc);
		endSession(mc);
		info = GardenInfo.EMPTY;
		brokenCrop = null;
		lines = List.of();
	}

	void useBazaar(boolean use) {
		config.bazaarPrices = use;
		if (use) priceLoader.refreshSoon();
		else prices.clearBazaar();
	}

	private static int emptySlots(LocalPlayer player) {
		return (int) player.getInventory().getNonEquipmentItems().stream().filter(ItemStack::isEmpty).count();
	}

	private void show(Minecraft mc, AlertRules.Alert alert) {
		if (!config.alertOn(alert.kind())) return;
		ChatFormatting color = switch (alert.kind()) {
			case PEST -> ChatFormatting.RED;
			case VISITOR -> ChatFormatting.GREEN;
			case CONTEST -> ChatFormatting.GOLD;
			case INVENTORY, LANE -> ChatFormatting.YELLOW;
		};
		mc.gui.hud.resetTitleTimes();
		mc.gui.hud.setSubtitle(Component.literal(alert.detail()));
		mc.gui.hud.setTitle(Component.literal(alert.title()).withStyle(color));
		play(mc, SoundEvents.NOTE_BLOCK_PLING.value(), alert.kind() == AlertRules.Kind.PEST ? 0.8f : 1.4f);
	}

	private void play(Minecraft mc, SoundEvent sound, float pitch) {
		if (config.sound) mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
	}

	void tell(Minecraft mc, String text) {
		if (mc.player == null) return;
		mc.player.sendSystemMessage(Component.literal(modName + ": ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
	}

	void saveSpot(Minecraft mc) {
		String place = place(mc);
		if (mc.player == null || place == null) {
			tell(mc, "You can save a spot in the Garden or in your own singleplayer world.");
		} else if (crop() == null) {
			tell(mc, "Hold your farming tool or break one crop first, so I know which crop this spot is for.");
		} else {
			LocalPlayer player = mc.player;
			putSpot(place, crop(), new Spot((float) Spot.turn(0, player.getYRot()), player.getXRot(), player.getX(),
					player.getY(), player.getZ()));
			tell(mc, String.format(Locale.ROOT, "Saved this start spot and angle for %s: %.1f / %.1f.", crop().label,
					Spot.turn(0, player.getYRot()), player.getXRot()));
		}
	}

	void savePracticeSpot(Spot spot) {
		putSpot(PRACTICE, Crop.WHEAT, spot);
	}

	private void putSpot(String place, Crop crop, Spot spot) {
		config.spots.put(place + "/" + crop.name(), spot);
		saveConfig();
	}

	void forgetSpot(Minecraft mc) {
		Crop crop = crop();
		boolean removed = crop != null && config.spots.remove(place(mc) + "/" + crop.name()) != null;
		if (removed) saveConfig();
		tell(mc, removed ? "Forgot the saved spot for " + crop.label + "." : "There is no saved spot for this crop.");
	}

	void endSession(Minecraft mc) {
		if (session == null) return;
		SessionSummary done = session.summary(sessionPlace);
		session = null;
		lanes.reset();
		if (done.activeSeconds() < WORTH_SAVING_SECONDS) {
			tell(mc, "Session ended. It was under a minute, so I did not save it.");
			return;
		}
		try {
			store.add(done);
			tell(mc, "Session saved: " + describe(done));
		} catch (IOException problem) {
			FarmingHelperClient.LOGGER.error("Could not save the session", problem);
			tell(mc, "I could not save this session. The game log says why.");
		}
	}

	void listSessions(Minecraft mc) {
		try {
			List<SessionSummary> all = store.all();
			if (all.isEmpty()) {
				tell(mc, "No saved sessions yet. A session is saved after a minute of farming.");
				return;
			}
			tell(mc, "Your last sessions, newest at the bottom:");
			all.subList(Math.max(0, all.size() - 10), all.size()).forEach(session -> tell(mc, describe(session)));
			all.stream().filter(session -> session.place().equals(GARDEN))
					.max(Comparator.comparingDouble(SessionSummary::coinsPerHour))
					.ifPresent(best -> tell(mc, "Best coins per hour in the Garden: " + describe(best)));
		} catch (IOException problem) {
			FarmingHelperClient.LOGGER.error("Could not read the sessions", problem);
			tell(mc, "I could not read your sessions. The game log says why.");
		}
	}

	private static String describe(SessionSummary s) {
		String about = s.estimated() ? "~" : "";
		return DATE.format(Instant.ofEpochMilli(s.startedAt()).atZone(ZoneId.systemDefault())) + ", " + s.crop().label
				+ (s.place().equals(PRACTICE) ? " (practice)" : "") + ", " + Text.time(s.activeSeconds()) + ", "
				+ String.format(Locale.ROOT, "%.1f blocks/s, ", s.blocksPerSecond()) + about + Text.number(s.crops())
				+ " crops, " + about + Text.number(s.coinsPerHour()) + " coins/h, " + s.pests() + " pests";
	}

	private List<HudText.Line> hudLines(Minecraft mc, LocalPlayer player, long now) {
		String place = place(mc);
		if (place == null || place.equals(PRACTICE) && session == null && !practice.hasFarm()) return List.of();
		Crop crop = crop();
		Spot spot = crop == null ? null : config.spots.get(place + "/" + crop.name());
		long active = session == null ? 0 : session.activeMillis(now);
		long contestLeft = info.contestSecondsLeft() >= 0 ? info.contestSecondsLeft() : ContestClock.secondsLeft(now / 1_000);
		return HudText.lines(new HudText.State(modName, session, crop, prices, info, milestoneEta.secondsLeft(active),
				player.getX(), player.getZ(), player.getYRot(), player.getXRot(), spot, config.angleTolerance,
				lanes.blocksLeft(), lanes.secondsLeft(), config.laneWarnSeconds,
				ContestClock.secondsUntilNext(now / 1_000), contestLeft, now));
	}

	List<HudText.Line> lines() {
		return lines;
	}

	GardenInfo info() {
		return info;
	}

	Session session() {
		return session;
	}
}
