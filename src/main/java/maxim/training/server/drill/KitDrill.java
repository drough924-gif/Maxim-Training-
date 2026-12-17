package maxim.training.server.drill;

import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.server.Drill;
import maxim.training.server.Kits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;

/**
 * Gives the kit of a sector right where the player stands (for free practice and for the hotbar
 * trainer). "Beenden" gives the real inventory back.
 */
public class KitDrill extends Drill {
	private final Sector sector;

	public KitDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, count, variant);
		this.sector = Sector.byId(variant);
	}

	@Override
	public String id() {
		return "kit";
	}

	@Override
	public String title() {
		return "Kit: " + this.sector.label;
	}

	@Override
	public int accentColor() {
		return this.sector.color;
	}

	@Override
	protected void setup() {
		this.player.removeEffect(MobEffects.NIGHT_VISION);
		Kits.givePlayer(this.player, this.sector);
	}

	@Override
	protected void onTick() {
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return true;
	}

	@Override
	public void onPlayerWouldDie(DamageSource source) {
		this.healPlayerFully();
	}

	@Override
	protected List<String> hudLines() {
		return List.of(line("Inventar", "gesichert"), line("Beenden", "gibt es zurück"));
	}
}
