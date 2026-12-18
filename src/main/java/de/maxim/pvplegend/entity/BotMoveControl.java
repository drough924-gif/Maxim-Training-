package de.maxim.pvplegend.entity;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Drives a bot exactly like a player's keyboard: forward/strafe inputs in [-1, 1] and the full movement speed
 * attribute (which already contains sprint and speed effects). Vanilla mob movement would scale the input by the
 * speed a second time, which makes mobs much slower than players.
 */
public class BotMoveControl extends MoveControl<PvpBot> {
	private float forward;
	private float strafe;

	public BotMoveControl(PvpBot bot) {
		super(bot);
	}

	public void setInput(float forward, float strafe) {
		this.forward = forward;
		this.strafe = strafe;
	}

	@Override
	public void tick() {
		float scale = this.mob.isUsingItem() ? 0.2F : 1.0F;
		this.mob.setSpeed((float) this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
		this.mob.setZza(this.forward * scale);
		this.mob.setXxa(this.strafe * scale);
	}
}
