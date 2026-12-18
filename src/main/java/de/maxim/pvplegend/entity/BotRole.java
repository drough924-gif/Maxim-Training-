package de.maxim.pvplegend.entity;

/** What a bot is for. */
public enum BotRole {
	/** Fights its owner like a real player (1v1, 1v2, ...). */
	FIGHTER,
	/** Moving aim target: never attacks, never takes damage. Used for crosshair tracking. */
	TARGET,
	/** Combo / technique dummy: takes hits but never dies, walks back to its spot. */
	DUMMY,
	/** Dummy that always holds a shield up (for shield-break and stun-slam drills). */
	SHIELD;

	public static BotRole byId(int id) {
		BotRole[] values = values();
		return id >= 0 && id < values.length ? values[id] : DUMMY;
	}
}
