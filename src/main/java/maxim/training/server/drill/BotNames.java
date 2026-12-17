package maxim.training.server.drill;

import net.minecraft.util.RandomSource;

final class BotNames {
	private static final String[] NAMES = {"Blaze", "Viper", "Nova", "Ghost", "Titan", "Raze", "Echo", "Onyx", "Frost", "Vex", "Kairo", "Zenith"};

	private BotNames() {
	}

	static String pick(RandomSource random, int index) {
		return NAMES[(index + random.nextInt(NAMES.length)) % NAMES.length];
	}
}
