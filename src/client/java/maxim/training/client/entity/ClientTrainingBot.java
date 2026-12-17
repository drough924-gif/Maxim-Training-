package maxim.training.client.entity;

import java.util.UUID;
import maxim.training.entity.TrainingBot;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.entity.ClientAvatarState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.parrot.Parrot.Variant;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Client side training bot: renders with one of the default player skins. */
public class ClientTrainingBot extends TrainingBot implements ClientAvatarEntity {
	private final ClientAvatarState avatarState = new ClientAvatarState();
	private int skinIndex = -1;
	private PlayerSkin skin = DefaultPlayerSkin.getDefaultSkin();
	private int outlineColor = 0xFFFFFF;

	public ClientTrainingBot(EntityType<? extends TrainingBot> type, Level level) {
		super(type, level);
	}

	@Override
	public void tick() {
		super.tick();
		this.avatarState.tick(this.position(), this.getDeltaMovement());
	}

	/** Client-side glow outline (the vanilla glowing tag only works through the server). */
	public void setOutline(boolean on, int rgb) {
		this.outlineColor = rgb & 0xFFFFFF;
		if (this.isCurrentlyGlowing() != on) {
			this.setSharedFlag(FLAG_GLOWING, on);
		}
	}

	@Override
	public int getTeamColor() {
		return this.isCurrentlyGlowing() ? this.outlineColor : super.getTeamColor();
	}

	@Override
	public ClientAvatarState avatarState() {
		return this.avatarState;
	}

	@Override
	public PlayerSkin getSkin() {
		int index = Math.floorMod(this.getSkinIndex(), 18);
		if (index != this.skinIndex) {
			this.skinIndex = index;
			// DefaultPlayerSkin picks floorMod(uuid.hashCode(), 18); UUID(0, i) hashes to i
			this.skin = DefaultPlayerSkin.get(new UUID(0L, index));
		}
		return this.skin;
	}

	@Override
	public @Nullable Variant getParrotVariantOnShoulder(boolean left) {
		return null;
	}

	@Override
	public boolean showExtraEars() {
		return false;
	}
}
