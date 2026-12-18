package de.maxim.pvplegend.client.trainer;

import org.jspecify.annotations.Nullable;

/** A trainer that shows aim targets in the world. */
public interface AimView {
	/** The engine whose targets are drawn, or null between rounds. */
	@Nullable AimEngine engine();

	/** Current time on the engine's clock (for hit and fade effects). */
	long engineTime();
}
