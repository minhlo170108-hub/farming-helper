package io.github.farminghelper;

import io.github.farminghelper.core.Config;
import io.github.farminghelper.core.HudText;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Switches for every feature. You can also drag the numbers to another place here. */
final class SettingsScreen extends Screen {
	private static final int BUTTON_WIDTH = 150;
	private static final int BUTTON_HEIGHT = 20;
	private static final int ROW = 22;
	private static final int HEADER = 28;
	private static final int MARGIN = 10;
	private static final List<HudText.Line> EXAMPLE = List.of(new HudText.Line("Wheat (example)", "", HudText.Tone.TITLE),
			new HudText.Line("Speed", "19.8 blocks/s", HudText.Tone.NORMAL),
			new HudText.Line("Crops", "32.4K/min", HudText.Tone.NORMAL),
			new HudText.Line("Angle", "90.0 / 4.5, good", HudText.Tone.GOOD));

	private final Farming farming;
	private int left;
	private int top;
	private int row;
	private boolean dragging;
	private double grabX;
	private double grabY;

	SettingsScreen(Farming farming, Component title) {
		super(title);
		this.farming = farming;
	}

	@Override
	protected void init() {
		Config config = farming.config;
		row = 0;
		left = besidePanel();
		top = Math.max(4, (height - HEADER - 9 * ROW) / 2);
		toggle("On-screen numbers", config.hud, on -> config.hud = on);
		toggle("Alert sounds", config.sound, on -> config.sound = on);
		toggle("Pest alert", config.pestAlert, on -> config.pestAlert = on);
		toggle("Visitor alert", config.visitorAlert, on -> config.visitorAlert = on);
		toggle("Contest alert", config.contestAlert, on -> config.contestAlert = on);
		toggle("Full inventory alert", config.inventoryAlert, on -> config.inventoryAlert = on);
		toggle("Lane end sound", config.laneAlert, on -> config.laneAlert = on);
		toggle("Bazaar prices", config.bazaarPrices, farming::useBazaar);
		addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
				.bounds(left, nextRow(), BUTTON_WIDTH, BUTTON_HEIGHT).build());
	}

	/** The buttons go in the middle, or to the other side if the panel of numbers is there. */
	private int besidePanel() {
		int middle = (width - BUTTON_WIDTH) / 2;
		int panelLeft = farming.config.hudX;
		int panelRight = panelLeft + HudView.width(font, preview());
		if (panelRight + MARGIN <= middle || panelLeft >= middle + BUTTON_WIDTH + MARGIN) return middle;
		return panelLeft + panelRight < width ? width - BUTTON_WIDTH - MARGIN : MARGIN;
	}

	private int nextRow() {
		return top + HEADER + row++ * ROW;
	}

	private void toggle(String label, boolean value, Consumer<Boolean> change) {
		addRenderableWidget(CycleButton.onOffBuilder(value).create(left, nextRow(), BUTTON_WIDTH, BUTTON_HEIGHT,
				Component.literal(label), (button, on) -> change.accept(on)));
	}

	private List<HudText.Line> preview() {
		return farming.lines().isEmpty() ? EXAMPLE : farming.lines();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// Drawn first, so the buttons stay readable if you drag the panel under them.
		if (farming.config.hud) HudView.draw(graphics, font, preview(), farming.config.hudX, farming.config.hudY);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int middle = left + BUTTON_WIDTH / 2;
		graphics.centeredText(font, title, middle, top, 0xFFFFFFFF);
		graphics.centeredText(font, "Drag the panel to move it.", middle, top + 13, 0xFFAAAAAA);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		grabX = event.x() - farming.config.hudX;
		grabY = event.y() - farming.config.hudY;
		dragging = farming.config.hud && grabX >= 0 && grabY >= 0 && grabX < HudView.width(font, preview())
				&& grabY < HudView.height(preview());
		return dragging;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double moveX, double moveY) {
		if (!dragging) return super.mouseDragged(event, moveX, moveY);
		int maxX = Math.max(0, width - HudView.width(font, preview()));
		int maxY = Math.max(0, height - HudView.height(preview()));
		farming.config.hudX = Math.clamp(Math.round(event.x() - grabX), 0, maxX);
		farming.config.hudY = Math.clamp(Math.round(event.y() - grabY), 0, maxY);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public void removed() {
		farming.saveConfig();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	static boolean isOpen(Minecraft mc) {
		return mc.gui.screen() instanceof SettingsScreen;
	}
}
