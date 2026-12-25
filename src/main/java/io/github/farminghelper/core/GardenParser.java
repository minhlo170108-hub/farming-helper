package io.github.farminghelper.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the Garden information that Hypixel already shows in the tab list and the sidebar. */
public final class GardenParser {
	private static final Pattern AREA = Pattern.compile("Area: (.+)");
	private static final Pattern VISITORS = Pattern.compile("Visitors: \\((\\d{1,4})\\)");
	private static final Pattern NEXT_VISITOR = Pattern.compile("Next Visitor: (.+)");
	private static final Pattern CONTEST = Pattern.compile("Jacob's Contest:(.*)");
	/** "○ Wheat", or a Farming Fortune symbol in front for the boosted crop. Results can follow the name. */
	private static final Pattern CONTEST_CROP = Pattern.compile("[^\\p{Alnum}\\s]\\s*(\\p{Alpha}+(?: \\p{Alpha}+)?).*");
	private static final Pattern MILESTONE = Pattern.compile("([\\p{Alpha} ]+) (\\d{1,4}): (?:(\\d+(?:\\.\\d+)?)%|(MAX))");
	/** Only the line for the whole Garden. "Plot - 4" has its own count, which changes when you walk to another plot. */
	private static final Pattern GARDEN_PESTS = Pattern.compile(".*?The Garden(?:\\s+\\S+\\s+x(\\d{1,4}))?");

	private GardenParser() {
	}

	public static GardenInfo parse(List<String> tabLines, List<String> sidebarLines) {
		String area = "";
		int visitors = -1;
		long nextVisitor = -1;
		boolean queueFull = false;
		long contestLeft = -1;
		List<Crop> contestCrops = new ArrayList<>();
		Map<Crop, GardenInfo.Milestone> milestones = new EnumMap<>(Crop.class);
		boolean inContest = false;

		for (String raw : tabLines) {
			String line = Text.clean(raw);
			Matcher m;
			if ((m = CONTEST.matcher(line)).matches()) {
				inContest = true;
				contestLeft = Text.seconds(m.group(1));
				continue;
			}
			if (inContest) {
				Crop crop = contestCrop(line);
				if (crop != null) {
					if (contestCrops.size() < 3) contestCrops.add(crop);
					continue;
				}
				// The contest block ends at the first empty line or at the next heading.
				if (line.isEmpty() || line.endsWith(":")) inContest = false;
			}
			if ((m = AREA.matcher(line)).matches()) {
				area = m.group(1).strip();
			} else if ((m = VISITORS.matcher(line)).matches()) {
				visitors = Integer.parseInt(m.group(1));
			} else if ((m = NEXT_VISITOR.matcher(line)).matches()) {
				queueFull = m.group(1).startsWith("Queue Full");
				nextVisitor = Text.seconds(m.group(1));
			} else if ((m = MILESTONE.matcher(line)).matches()) {
				Crop crop = Crop.byName(m.group(1));
				if (crop != null) {
					boolean maxed = m.group(4) != null;
					double percent = maxed ? 100 : Double.parseDouble(m.group(3));
					milestones.put(crop, new GardenInfo.Milestone(Integer.parseInt(m.group(2)), percent, maxed));
				}
			}
		}
		return new GardenInfo(area, pests(sidebarLines), visitors, nextVisitor, queueFull, contestLeft,
				List.copyOf(contestCrops), Map.copyOf(milestones));
	}

	private static Crop contestCrop(String line) {
		Matcher m = CONTEST_CROP.matcher(line);
		if (!m.matches()) return null;
		Crop crop = Crop.byName(m.group(1));
		// "Wheat GOLD" is a crop with a result behind it, so try the first word too.
		return crop != null ? crop : Crop.byName(m.group(1).split(" ")[0]);
	}

	/** The sidebar shows "The Garden" and adds a pest symbol with "x3" when pests are alive. */
	private static int pests(List<String> sidebarLines) {
		for (String raw : sidebarLines) {
			Matcher m = GARDEN_PESTS.matcher(Text.clean(raw));
			if (m.matches()) return m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
		}
		return -1;
	}
}
