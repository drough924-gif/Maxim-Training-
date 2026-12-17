package maxim.training.client.data;

import java.util.List;
import maxim.training.client.data.Techniques.Practice;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.server.drill.BowDrill;
import maxim.training.server.drill.MlgDrill;
import maxim.training.server.drill.ParkourDrill;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The drills with their texts, so the sectors and the drills page describe them the same way. */
public final class Drills {
	private Drills() {
	}

	/**
	 * @param statsKey key of the personal best (see {@code DrillState}), or null when the best is kept elsewhere
	 * @param sector   the game mode it belongs to (its item and color), or null
	 */
	public record Drill(Practice practice, String title, String text, @Nullable String statsKey, @Nullable Sector sector) {
		/** What the chosen level means for this drill, in a few words. */
		public String detail(Difficulty level) {
			boolean hard = level.ordinal() >= Difficulty.HARD.ordinal();
			return switch (this.practice) {
				case COMBO -> (hard ? "Dummy läuft" : "Dummy steht") + "  \u00b7  30 s";
				case STRAFE -> "Dummy weicht aus  \u00b7  30 s";
				case SHIELD -> hard ? "8 Stuns  \u00b7  Bot schlägt zurück" : "8 Stuns";
				case UHC -> "Dummy läuft  \u00b7  40 s";
				case MACE, CRYSTAL, CART -> "40 Sekunden";
				case POT -> "45 Sekunden";
				case BOW -> level.pick(BowDrill.DISTANCE) + " Blöcke weit  \u00b7  60 s";
				case MLG -> level.pick(MlgDrill.HEIGHT) + " Blöcke tief";
				case PARKOUR -> level.pick(ParkourDrill.JUMPS) + " Sprünge";
				default -> "";
			};
		}
	}

	/** One way to land an MLG; {@code id} is the variant the server knows. */
	public record Mlg(String id, String label, Item item) {
	}

	public static final List<Mlg> MLGS = List.of(
		new Mlg("water", "Wasser", Items.WATER_BUCKET),
		new Mlg("cobweb", "Netz", Items.COBWEB),
		new Mlg("slime", "Schleim", Items.SLIME_BLOCK),
		new Mlg("boat", "Boot", Items.OAK_BOAT),
		new Mlg("powder_snow", "Schnee", Items.POWDER_SNOW_BUCKET),
		new Mlg("vines", "Ranken", Items.TWISTING_VINES),
		new Mlg("mix", "Mix", Items.BUNDLE)
	);

	public static Mlg mlg(String id) {
		for (Mlg mlg : MLGS) {
			if (mlg.id().equals(id)) {
				return mlg;
			}
		}
		return MLGS.getFirst();
	}

	public static final Drill PARKOUR = new Drill(Practice.PARKOUR, "Parkour",
		"Ein Parcours im Himmel, nur für dich. Jeder Sprung klappt mit Sprint-Sprung, beim Beenden verschwindet alles.", "drill.parkour", null);
	public static final Drill MLG = new Drill(Practice.MLG, "MLG",
		"Aus großer Höhe fallen und dich kurz vor dem Boden retten.", "drill.mlg.water", null);
	public static final Drill BOW = new Drill(Practice.BOW, "Bogen-Training",
		"Ziele auf Abstand treffen, die sich bewegen. Richtig vorhalten ist alles.", "drill.bow", null);
	public static final Drill COMBO = new Drill(Practice.COMBO, "W-Tap-Combo",
		"Nach jedem Treffer kurz W loslassen: so trifft jeder Schlag mit Sprint.", "drill.sector.combo", null);
	public static final Drill STRAFE = new Drill(Practice.STRAFE, "Strafe-Drill",
		"Der Dummy weicht aus. Bleib dran und triff ihn trotzdem.", "drill.sector.strafe", null);
	public static final Drill SHIELD = new Drill(Practice.SHIELD, "Schild-Stun",
		"Schilde mit der Axt brechen und sofort mit dem Schwert nachsetzen.", "drill.shield", null);
	public static final Drill MACE = new Drill(Practice.MACE, "Mace-Smash",
		"Windkugel unter dich, hochfliegen und von oben smashen.", "drill.sector.mace", Sector.MACE);
	public static final Drill CRYSTAL = new Drill(Practice.CRYSTAL, "Crystal-Speed",
		"Obsidian, Kristall, schlagen: so schnell, wie es nur geht.", "drill.sector.crystal", Sector.CRYSTAL);
	public static final Drill CART = new Drill(Practice.CART, "Cart-Combo",
		"Schiene, TNT-Lore und mit dem Flammenbogen zünden.", "drill.sector.cart", Sector.CART);
	public static final Drill POT = new Drill(Practice.POT, "Pot-Management",
		"Du verlierst Leben: wirf die Heiltränke genau unter dich.", "drill.sector.pot", Sector.POT);
	public static final Drill UHC = new Drill(Practice.UHC, "Angel & Bogen",
		"Mit der Angel unterbrechen, mit dem Bogen auf Abstand treffen.", "drill.sector.uhc", Sector.UHC);
	public static final Drill HOTBAR = new Drill(Practice.HOTBAR, "Hotbar-Trainer",
		"Jeden Slot blind treffen, so schnell wie im echten Kampf.", null, null);
	public static final Drill PLACEMENT = new Drill(Practice.PLACEMENT, "Crosshair-Placement",
		"Das Fadenkreuz schon dort haben, wo der Gegner auftaucht.", null, null);

	/** Movement drills. */
	public static final List<Drill> MOVEMENT = List.of(PARKOUR, MLG, BOW);
	/** Fighting skills every mode needs. */
	public static final List<Drill> SKILLS = List.of(COMBO, STRAFE, SHIELD);
	/** The focus drills of single game modes. */
	public static final List<Drill> MODES = List.of(MACE, CRYSTAL, CART, POT, UHC);
}
