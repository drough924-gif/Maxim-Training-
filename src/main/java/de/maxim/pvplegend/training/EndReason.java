package de.maxim.pvplegend.training;

/** Why a training session ended. Every reason leads to the same clean-up; some change what the player is told. */
public enum EndReason {
	/** The player pressed "Beenden" (or the stop key). */
	STOPPED,
	/** The training reached its natural end (all rounds played, fight won or lost). */
	FINISHED,
	/** A new training replaced this one. */
	REPLACED,
	/** The player left the server. */
	DISCONNECT,
	/** The player changed dimension (portal, command). */
	DIMENSION,
	/** The player really died (/kill or the void); everything is restored after the respawn. */
	DEATH,
	/** The server shuts down. */
	SERVER_STOP,
	/** Something went wrong; the session cleaned up after itself. */
	ERROR
}
