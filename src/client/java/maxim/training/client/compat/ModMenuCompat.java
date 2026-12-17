package maxim.training.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import maxim.training.client.screen.HubScreen;

/**
 * Mod Menu integration (optional): the config button of the mod list opens the training hub
 * with its "Hallo Maxim" greeting. Only loaded when Mod Menu is installed.
 */
public class ModMenuCompat implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return HubScreen::from;
	}
}
