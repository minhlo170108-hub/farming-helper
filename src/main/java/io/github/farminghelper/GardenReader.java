package io.github.farminghelper;

import io.github.farminghelper.core.GardenInfo;
import io.github.farminghelper.core.GardenParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Collects the text the game already shows you in the tab list and the sidebar. */
final class GardenReader {
	/** The order in which the game draws the tab list. */
	private static final Comparator<PlayerInfo> TAB_ORDER = Comparator
			.<PlayerInfo>comparingInt(player -> -player.getTabListOrder())
			.thenComparingInt(player -> player.getGameMode() == GameType.SPECTATOR ? 1 : 0)
			.thenComparing(player -> player.getTeam() == null ? "" : player.getTeam().getName())
			.thenComparing(player -> player.getProfile().name(), String::compareToIgnoreCase);

	private GardenReader() {
	}

	static GardenInfo read(Minecraft mc) {
		ClientPacketListener connection = mc.getConnection();
		if (connection == null || mc.level == null) return GardenInfo.EMPTY;
		List<String> tab = connection.getListedOnlinePlayers().stream().sorted(TAB_ORDER).limit(80)
				.map(GardenReader::name).toList();

		List<String> sidebar = new ArrayList<>();
		Scoreboard scoreboard = mc.level.getScoreboard();
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective != null) {
			for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective)) {
				if (entry.isHidden()) continue;
				// Servers put the text before and after a filler name, so the name itself is not part of the line.
				PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
				sidebar.add(team == null ? entry.ownerName().getString()
						: team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString());
			}
		}
		return GardenParser.parse(tab, sidebar);
	}

	private static String name(PlayerInfo player) {
		Component shown = player.getTabListDisplayName();
		return shown != null ? shown.getString() : player.getProfile().name();
	}
}
