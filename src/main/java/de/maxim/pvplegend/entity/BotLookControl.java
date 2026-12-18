package de.maxim.pvplegend.entity;

import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bots turn their head themselves (with human-like aim); vanilla look requests are ignored. */
public final class BotLookControl implements LookControl {
	@Override
	public void setLookAt(double x, double y, double z) {
	}

	@Override
	public void setLookAt(double x, double y, double z, float yMaxRotSpeed, float xMaxRotAngle) {
	}

	@Override
	public void tick() {
	}

	@Override
	public boolean isLookingAtTarget() {
		return false;
	}

	@Override
	public @Nullable Vec3 getWantedPosition() {
		return null;
	}
}
