package io.github.farminghelper;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Starts the mod: connects the game's events, keys and commands to {@link Farming}. */
public final class FarmingHelperClient implements ClientModInitializer {
	static final String ID = "farminghelper";
	static final Logger LOGGER = LoggerFactory.getLogger(ID);
	private static Farming farming;
	private static boolean openSettings;

	static Farming farming() {
		return farming;
	}

	@Override
	public void onInitializeClient() {
		String name = FabricLoader.getInstance().getModContainer(ID).orElseThrow().getMetadata().getName();
		farming = new Farming(name, FabricLoader.getInstance().getConfigDir());

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "keys"));
		KeyMapping settingsKey = key("settings", InputConstants.KEY_H, category);
		KeyMapping saveKey = key("save", InputConstants.KEY_J, category);
		KeyMapping autoKey = key("auto", InputConstants.KEY_K, category);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (settingsKey.consumeClick()) openSettings = true;
			while (saveKey.consumeClick()) farming.saveSpot(mc);
			while (autoKey.consumeClick()) farming.practice.toggle(mc);
			if (openSettings && mc.gui.screen() == null) {
				openSettings = false;
				mc.gui.setScreen(new SettingsScreen(farming, Component.literal(name)));
			}
			farming.tick(mc);
		});
		ClientPlayerBlockBreakEvents.AFTER
				.register((level, player, pos, state) -> farming.blockBroken(Minecraft.getInstance(), state));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) farming.gameMessage(Minecraft.getInstance(), message.getString());
		});
		ClientPlayConnectionEvents.JOIN.register((connection, sender, mc) -> mc.execute(farming::joined));
		ClientPlayConnectionEvents.DISCONNECT.register((connection, mc) -> mc.execute(() -> farming.left(mc)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(farming::left);
		ServerTickEvents.END_SERVER_TICK.register(farming.practice::regrow);

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "numbers"), (graphics, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			boolean hidden = !farming.config.hud || farming.lines().isEmpty() || SettingsScreen.isOpen(mc)
					|| mc.gui.hud.getDebugOverlay().showDebugScreen();
			if (!hidden) HudView.draw(graphics, mc.font, farming.lines(), farming.config.hudX, farming.config.hudY);
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
			dispatcher.register(commands("fh"));
			dispatcher.register(commands(ID));
		});
	}

	private static KeyMapping key(String name, int key, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + ID + "." + name, key, category));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name) {
		return command(name, mc -> openSettings = true)
				.then(command("save", farming::saveSpot))
				.then(command("forget", farming::forgetSpot))
				.then(command("sessions", farming::listSessions))
				.then(command("stop", farming::endSession))
				.then(command("auto", farming.practice::toggle))
				.then(command("practice", mc -> farming.tell(mc, "This builds a 26 by 22 block wheat farm in front of you and "
						+ "replaces the blocks there. Use a test world, then type /" + name + " practice build."))
						.then(command("build", mc -> farming.practice.build(mc, Practice.LANES, Practice.LENGTH))));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> command(String name, Consumer<Minecraft> action) {
		return ClientCommands.literal(name).executes(context -> {
			action.accept(context.getSource().getClient());
			return 1;
		});
	}
}
