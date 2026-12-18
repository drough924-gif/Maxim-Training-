package de.maxim.pvplegend.client;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.screen.HubScreen;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jspecify.annotations.Nullable;

/**
 * Developer preview for screenshots and manual tests. It does nothing unless the environment variable
 * {@code PVPLEGEND_PREVIEW} is set: then it opens (or creates) the singleplayer world "PvP Legend Preview" from the
 * title screen and shows the hub. The value lists the tabs to show, for example {@code 0} or {@code 0,1,9}; with
 * several tabs the hub switches every few seconds and logs each switch.
 */
final class DevPreview {
	private static final String WORLD = "PvP Legend Preview";
	private static final long SWITCH_MILLIS = 7000L;
	private static final int SETTLE_TICKS = 100;
	private static final @Nullable String VALUE = System.getenv("PVPLEGEND_PREVIEW");
	private static final int[] TABS = parse(VALUE);
	private static boolean worldRequested;
	private static int joinedTicks;
	private static int shown = -1;
	private static long shownAt;

	private DevPreview() {
	}

	static void tick(Minecraft client) {
		if (VALUE == null) {
			return;
		}
		if (client.level == null || client.player == null) {
			joinedTicks = 0;
			if (!worldRequested && client.gui.overlay() == null && client.gui.screen() instanceof TitleScreen) {
				worldRequested = true;
				openWorld(client);
			}
			return;
		}
		if (++joinedTicks < SETTLE_TICKS) {
			return;
		}
		long now = Util.getMillis();
		boolean next = shown < 0 || (shown < TABS.length - 1 && now - shownAt > SWITCH_MILLIS);
		if (next) {
			shown++;
			shownAt = now;
			client.gui.setScreen(new HubScreen(TABS[shown]));
			PvpLegend.LOG.info("PvP Legend preview: tab {}", TABS[shown]);
		}
	}

	private static void openWorld(Minecraft client) {
		try {
			if (client.getLevelSource().levelExists(WORLD)) {
				client.createWorldOpenFlows().openWorld(WORLD, () -> client.gui.setScreen(new TitleScreen()));
			} else {
				LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, LevelSettings.DifficultySettings.DEFAULT, true,
						WorldDataConfiguration.DEFAULT);
				client.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261217L, true, false),
						WorldPresets::createNormalWorldDimensions, new TitleScreen());
			}
		} catch (RuntimeException e) {
			PvpLegend.LOG.error("PvP Legend preview: could not open the preview world", e);
		}
	}

	private static int[] parse(@Nullable String value) {
		if (value == null || value.isBlank()) {
			return new int[] {HubScreen.START};
		}
		try {
			return Arrays.stream(value.split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();
		} catch (NumberFormatException e) {
			return new int[] {HubScreen.START};
		}
	}
}
