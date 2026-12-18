package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Mods that change how the camera behaves: the field of view and a quick look behind you. */
public final class CameraMods {
	private CameraMods() {
	}

	/** FOV changer: decides whether sprinting, speed effects, flying and drawing a bow change your field of view. */
	public static final class Fov extends ClientMod {
		private static Fov instance;
		private final Setting.Choice movement;
		private final Setting.Bool bow;
		private final Setting.Bool flying;

		public Fov() {
			super("fov", "Sichtfeld", "eye", Category.COMFORT, false,
				"Bestimmt, wann sich dein Sichtfeld (FOV) ändert. Ohne das Zappeln durch Speed-Tränke triffst du gleichmäßiger.");
			this.movement = this.choice("movement", "Beim Laufen", "Was das Sichtfeld beim Bewegen ändert", 1, "Normal", "Nur Sprint", "Nie");
			this.bow = this.bool("bow", "Bogen zoomt", "Beim Spannen des Bogens wird die Sicht enger", true);
			this.flying = this.bool("flying", "Fliegen weitet", "Beim Fliegen im Kreativmodus wird die Sicht weiter", true);
			instance = this;
		}

		/** The field of view factor to use, or null to let Minecraft decide (mod off). Same maths as Minecraft. */
		public static @Nullable Float modifier(AbstractClientPlayer player, boolean firstPerson, float effectScale) {
			Fov mod = instance;
			if (mod == null || !mod.enabled()) {
				return null;
			}
			float modifier = 1.0F;
			if (player.getAbilities().flying && mod.flying.on()) {
				modifier *= 1.1F;
			}
			float walkingSpeed = player.getAbilities().getWalkingSpeed();
			if (walkingSpeed != 0.0F) {
				float speedFactor = switch (mod.movement.index()) {
					case 0 -> (float) player.getAttributeValue(Attributes.MOVEMENT_SPEED) / walkingSpeed;
					// sprinting adds 30 % to the walking speed; potions and soul speed are left out
					case 1 -> player.isSprinting() ? 1.3F : 1.0F;
					default -> 1.0F;
				};
				modifier *= (speedFactor + 1.0F) / 2.0F;
			}
			if (player.isUsingItem()) {
				if (player.getUseItem().is(Items.BOW)) {
					if (mod.bow.on()) {
						float pull = Math.min(player.getTicksUsingItem() / 20.0F, 1.0F);
						modifier *= 1.0F - Mth.square(pull) * 0.15F;
					}
				} else if (firstPerson && player.isScoping()) {
					return 0.1F;
				}
			}
			return Mth.lerp(effectScale, 1.0F, modifier);
		}
	}

	/** Snaplook: while the key is held, the camera looks at you from the front (or from behind). */
	public static final class Snaplook extends ClientMod {
		private static @Nullable KeyMapping key;
		private final Setting.Choice view;
		private @Nullable CameraType previous;

		public Snaplook() {
			super("snaplook", "Snaplook", "view", Category.COMFORT, false,
				"Taste halten und kurz hinter dich schauen, zum Beispiel ob dich jemand verfolgt. Loslassen und du siehst wieder normal.");
			this.view = this.choice("view", "Ansicht", "Von wo die Kamera schaut", 0, "Von vorne", "Von hinten");
		}

		public static void bind(KeyMapping mapping) {
			key = mapping;
		}

		@Override
		public @Nullable KeyMapping key() {
			return key;
		}

		@Override
		public String hint() {
			return "Halten zum Zurückschauen";
		}

		@Override
		public void tick(Minecraft mc) {
			boolean down = key != null && key.isDown() && mc.gui.screen() == null && mc.player != null;
			if (down && this.previous == null) {
				this.previous = mc.options.getCameraType();
				mc.options.setCameraType(this.view.index() == 0 ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
			} else if (!down && this.previous != null) {
				this.restore(mc);
			}
		}

		@Override
		protected void onDisable() {
			if (this.previous != null) {
				this.restore(Minecraft.getInstance());
			}
		}

		private void restore(Minecraft mc) {
			mc.options.setCameraType(this.previous);
			this.previous = null;
		}
	}
}
