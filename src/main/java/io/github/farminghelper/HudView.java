package io.github.farminghelper;

import io.github.farminghelper.core.HudText;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws the lines of numbers on a dark panel. */
final class HudView {
	static final int PADDING = 4;
	private static final int LINE = 10;
	private static final int GAP = 6;
	private static final int PANEL = 0x90000000;
	private static final int LABEL = 0xFFAAAAAA;

	private HudView() {
	}

	static int width(Font font, List<HudText.Line> lines) {
		int widest = 0;
		int labels = labelWidth(font, lines);
		for (HudText.Line line : lines) {
			int width = line.tone() == HudText.Tone.TITLE ? font.width(line.label()) : labels + font.width(line.value());
			widest = Math.max(widest, width);
		}
		return widest + 2 * PADDING;
	}

	static int height(List<HudText.Line> lines) {
		return lines.size() * LINE + 2 * PADDING - 1;
	}

	private static int labelWidth(Font font, List<HudText.Line> lines) {
		return lines.stream().filter(line -> line.tone() != HudText.Tone.TITLE).mapToInt(line -> font.width(line.label()))
				.max().orElse(0) + GAP;
	}

	/** Draws the panel. It is pushed back onto the screen if the saved position no longer fits. */
	static void draw(GuiGraphicsExtractor graphics, Font font, List<HudText.Line> lines, int wantedX, int wantedY) {
		int width = width(font, lines);
		int height = height(lines);
		int x = Math.clamp(wantedX, 0, Math.max(0, graphics.guiWidth() - width));
		int y = Math.clamp(wantedY, 0, Math.max(0, graphics.guiHeight() - height));
		graphics.fill(x, y, x + width, y + height, PANEL);
		int labels = labelWidth(font, lines);
		int lineY = y + PADDING;
		for (HudText.Line line : lines) {
			if (line.tone() == HudText.Tone.TITLE) {
				graphics.text(font, line.label(), x + PADDING, lineY, color(line.tone()), true);
			} else {
				graphics.text(font, line.label(), x + PADDING, lineY, LABEL, true);
				graphics.text(font, line.value(), x + PADDING + labels, lineY, color(line.tone()), true);
			}
			lineY += LINE;
		}
	}

	private static int color(HudText.Tone tone) {
		return switch (tone) {
			case TITLE -> 0xFFFFD45E;
			case NORMAL -> 0xFFFFFFFF;
			case GOOD -> 0xFF7CE38B;
			case WARN -> 0xFFFFC857;
			case BAD -> 0xFFFF6B6B;
		};
	}
}
