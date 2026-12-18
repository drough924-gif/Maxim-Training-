package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.common.Difficulty;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Targets, hit tests and statistics of one aim round. Targets live on a sphere around the player's starting eye
 * position; their place is stored as yaw/pitch so every mode can be described in degrees (like Aim Lab's FOV-based
 * scenarios). All times are trainer-clock milliseconds, so pauses don't count.
 */
public final class AimEngine {
	public enum Mode {
		GRIDSHOT("Gridshot", "Drei Ziele gleichzeitig. Triff so schnell du kannst: trainiert Tempo und sauberes Klicken."),
		FLICK("Flicks", "Ein Ziel springt durch dein Sichtfeld. Trainiert schnelle, genaue Bewegungen auf neue Gegner."),
		MICRO("Mikro-Flicks", "Kleine Ziele dicht beieinander. Trainiert Feinmotorik und ruhige Hände."),
		TRACKING("Tracking", "Ein Ziel strafed wie ein echter Gegner. Halte das Fadenkreuz die ganze Zeit drauf."),
		PLACEMENT("Kopfhöhe", "Ziele tauchen auf Kopfhöhe auf. Wer das Fadenkreuz dort hält, muss nur noch zur Seite ziehen.");

		public final String label;
		public final String description;

		Mode(String label, String description) {
			this.label = label;
			this.description = description;
		}

		public boolean clicks() {
			return this != TRACKING;
		}
	}

	/** One target. */
	public static final class Orb {
		public float yaw;
		public float pitch;
		public float distance;
		public float radius;
		public long born;
		public long lifetime;
		float yawSpeed;
		float pitchPhase;
		long nextTurn;
		int cell = -1;
		/** Angle between crosshair and target when it appeared (crosshair placement). */
		float spawnError;
		float spawnVertical;
		/** 0..1, how strongly the target glows (tracking: crosshair on it). */
		public float glow;
		public Vec3 position = Vec3.ZERO;
	}

	/** Visual effect of a hit or a timeout. */
	public record Burst(Vec3 position, float radius, long start, boolean hit) {
	}

	public final Mode mode;
	public final Difficulty difficulty;
	private final RandomSource random = RandomSource.create();
	private final List<Orb> orbs = new ArrayList<>();
	private final List<Burst> bursts = new ArrayList<>();
	private Vec3 anchor = Vec3.ZERO;
	private float baseYaw;
	private long lastFrame = -1L;
	private int lastCell = -1;

	// Statistics
	public int shots;
	public int hits;
	public int timeouts;
	public long hitTimeTotal;
	public long fastest = Long.MAX_VALUE;
	public double points;
	public long trackOn;
	public long trackTotal;
	public double errorTotal;
	public double verticalTotal;
	public int errorSamples;
	public int streak;
	public int bestStreak;
	public long lastMiss = -10000L;
	public long lastHit = -10000L;

	public AimEngine(Mode mode, Difficulty difficulty) {
		this.mode = mode;
		this.difficulty = difficulty;
	}

	public List<Orb> orbs() {
		return this.orbs;
	}

	public List<Burst> bursts() {
		return this.bursts;
	}

	/** Places the first targets around the given eye position and view direction. */
	public void begin(Vec3 eye, float yaw, float pitch, long now) {
		this.anchor = eye;
		this.baseYaw = yaw;
		this.orbs.clear();
		this.bursts.clear();
		this.lastFrame = now;
		int count = this.mode == Mode.GRIDSHOT ? 3 : 1;
		for (int i = 0; i < count; i++) {
			this.spawn(now, yaw, pitch);
		}
	}

	/** Removes all targets (between sensitivity rounds). */
	public void clear() {
		this.orbs.clear();
	}

	// ------------------------------------------------------------------------------------------------------------
	// Per frame
	// ------------------------------------------------------------------------------------------------------------

	public void frame(Vec3 eye, float viewYaw, float viewPitch, long now) {
		long delta = this.lastFrame < 0L ? 0L : Math.max(0L, now - this.lastFrame);
		this.lastFrame = now;
		float seconds = delta / 1000.0F;
		Vec3 look = Vec3.directionFromRotation(viewPitch, viewYaw);
		for (int i = this.orbs.size() - 1; i >= 0; i--) {
			Orb orb = this.orbs.get(i);
			if (this.mode == Mode.TRACKING) {
				this.moveTracking(orb, seconds, now);
			}
			orb.position = this.position(orb);
			boolean onTarget = hitDistance(eye, look, orb.position, orb.radius) >= 0.0;
			orb.glow = Math.clamp(orb.glow + (onTarget ? seconds * 8.0F : -seconds * 5.0F), 0.0F, 1.0F);
			if (this.mode == Mode.TRACKING) {
				this.trackTotal += delta;
				if (onTarget) {
					this.trackOn += delta;
				}
			}
			if (orb.lifetime > 0L && now - orb.born > orb.lifetime) {
				this.orbs.remove(i);
				this.timeouts++;
				this.streak = 0;
				this.bursts.add(new Burst(orb.position, orb.radius, now, false));
				this.spawn(now, viewYaw, viewPitch);
			}
		}
		this.bursts.removeIf(burst -> now - burst.start > 400L);
	}

	private void moveTracking(Orb orb, float seconds, long now) {
		float t = this.difficulty.t();
		float maxSpeed = Mth.lerp(t, 16.0F, 68.0F);
		if (now >= orb.nextTurn) {
			float direction = orb.yawSpeed == 0.0F ? (this.random.nextBoolean() ? 1.0F : -1.0F) : -Math.signum(orb.yawSpeed);
			if (this.random.nextFloat() < 0.25F) {
				direction = -direction;
			}
			orb.yawSpeed = direction * maxSpeed * (0.65F + this.random.nextFloat() * 0.35F);
			float minGap = Mth.lerp(t, 1.1F, 0.3F);
			float maxGap = Mth.lerp(t, 2.2F, 0.9F);
			orb.nextTurn = now + (long) ((minGap + this.random.nextFloat() * (maxGap - minGap)) * 1000.0F);
		}
		orb.yaw += orb.yawSpeed * seconds;
		float limit = 32.0F;
		if (Math.abs(orb.yaw) > limit) {
			orb.yaw = Math.signum(orb.yaw) * limit;
			orb.yawSpeed = -orb.yawSpeed;
		}
		orb.pitchPhase += seconds;
		float bob = Mth.lerp(t, 0.0F, 5.0F);
		orb.pitch = -2.0F + bob * (float) Math.sin(orb.pitchPhase * 2.3F);
		if (this.difficulty.ordinal() >= Difficulty.HARD.ordinal()) {
			// occasional jumps: a short arc upwards
			float jump = (float) Math.max(0.0, Math.sin(orb.pitchPhase * 1.7F) - 0.75) * 4.0F * 6.0F;
			orb.pitch -= jump;
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Clicks
	// ------------------------------------------------------------------------------------------------------------

	/** A shot along the current view. Returns whether a target was hit. */
	public boolean click(Vec3 eye, float viewYaw, float viewPitch, long now) {
		if (!this.mode.clicks()) {
			return false;
		}
		this.shots++;
		Vec3 look = Vec3.directionFromRotation(viewPitch, viewYaw);
		Orb best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Orb orb : this.orbs) {
			double distance = hitDistance(eye, look, this.position(orb), orb.radius);
			if (distance >= 0.0 && distance < bestDistance) {
				best = orb;
				bestDistance = distance;
			}
		}
		if (best == null) {
			this.streak = 0;
			this.lastMiss = now;
			return false;
		}
		long time = Math.max(1L, now - best.born);
		this.hits++;
		this.streak++;
		this.bestStreak = Math.max(this.bestStreak, this.streak);
		this.hitTimeTotal += time;
		this.fastest = Math.min(this.fastest, time);
		this.lastHit = now;
		this.points += this.pointsFor(best, time);
		this.orbs.remove(best);
		this.bursts.add(new Burst(this.position(best), best.radius, now, true));
		this.spawn(now, viewYaw, viewPitch);
		return true;
	}

	private double pointsFor(Orb orb, long time) {
		return switch (this.mode) {
			case GRIDSHOT -> 100.0;
			case FLICK -> 100.0 * Math.clamp(650.0 / time, 0.5, 2.0);
			case MICRO -> 100.0 * Math.clamp(450.0 / time, 0.5, 2.0);
			case PLACEMENT -> 100.0 * Math.clamp(700.0 / time, 0.5, 2.0) * Math.clamp(1.0 - orb.spawnVertical / 40.0, 0.25, 1.0);
			case TRACKING -> 0.0;
		};
	}

	// ------------------------------------------------------------------------------------------------------------
	// Spawning
	// ------------------------------------------------------------------------------------------------------------

	private void spawn(long now, float viewYaw, float viewPitch) {
		float t = this.difficulty.t();
		Orb orb = new Orb();
		orb.born = now;
		switch (this.mode) {
			case GRIDSHOT -> {
				float spacingYaw = Mth.lerp(t, 6.5F, 9.0F);
				float spacingPitch = Mth.lerp(t, 5.5F, 7.0F);
				int cell = this.freeCell();
				orb.cell = cell;
				orb.yaw = (cell % 5 - 2) * spacingYaw;
				orb.pitch = -4.0F + (cell / 5 - 2) * spacingPitch;
				orb.distance = 10.0F;
				orb.radius = Mth.lerp(t, 0.62F, 0.32F);
			}
			case FLICK -> {
				float maxYaw = Mth.lerp(t, 28.0F, 55.0F);
				this.placeAwayFrom(orb, viewYaw, viewPitch, maxYaw, -22.0F, 14.0F, 10.0F);
				orb.distance = 10.0F;
				orb.radius = Mth.lerp(t, 0.55F, 0.24F);
				orb.lifetime = this.difficulty == Difficulty.BEGINNER ? 0L : (long) Mth.lerp(t, 3200.0F, 950.0F);
			}
			case MICRO -> {
				float maxYaw = Mth.lerp(t, 7.0F, 11.0F);
				this.placeAwayFrom(orb, viewYaw, viewPitch, maxYaw, -9.0F, 5.0F, 2.0F);
				orb.distance = 10.0F;
				orb.radius = Mth.lerp(t, 0.26F, 0.12F);
				orb.lifetime = this.difficulty == Difficulty.BEGINNER ? 0L : (long) Mth.lerp(t, 2600.0F, 700.0F);
			}
			case TRACKING -> {
				orb.yaw = 0.0F;
				orb.pitch = -2.0F;
				orb.distance = Mth.lerp(t, 7.0F, 9.0F);
				orb.radius = Mth.lerp(t, 0.62F, 0.3F);
				orb.nextTurn = now;
			}
			case PLACEMENT -> {
				float maxYaw = Mth.lerp(t, 40.0F, 70.0F);
				float relative = this.relativeYaw(viewYaw);
				float yaw;
				int tries = 0;
				do {
					yaw = (this.random.nextFloat() * 2.0F - 1.0F) * maxYaw;
					tries++;
				} while (Math.abs(yaw - relative) < 18.0F && tries < 20);
				orb.yaw = yaw;
				orb.pitch = 0.0F;
				orb.distance = 7.0F + this.random.nextFloat() * 7.0F;
				orb.radius = Mth.lerp(t, 0.42F, 0.2F) * orb.distance / 10.0F;
				orb.lifetime = (long) Mth.lerp(t, 4000.0F, 1100.0F);
				orb.spawnVertical = Math.abs(viewPitch);
				orb.spawnError = (float) Math.toDegrees(angle(Vec3.directionFromRotation(viewPitch, viewYaw),
						Vec3.directionFromRotation(0.0F, this.baseYaw + yaw)));
				this.verticalTotal += orb.spawnVertical;
				this.errorTotal += orb.spawnError;
				this.errorSamples++;
			}
		}
		orb.position = this.position(orb);
		this.orbs.add(orb);
	}

	private int freeCell() {
		int cell;
		int tries = 0;
		do {
			cell = this.random.nextInt(25);
			tries++;
		} while ((this.cellTaken(cell) || cell == this.lastCell) && tries < 50);
		this.lastCell = cell;
		return cell;
	}

	private boolean cellTaken(int cell) {
		for (Orb orb : this.orbs) {
			if (orb.cell == cell) {
				return true;
			}
		}
		return false;
	}

	private void placeAwayFrom(Orb orb, float viewYaw, float viewPitch, float maxYaw, float minPitch, float maxPitch, float minDistance) {
		float relative = this.relativeYaw(viewYaw);
		int tries = 0;
		do {
			orb.yaw = (this.random.nextFloat() * 2.0F - 1.0F) * maxYaw;
			orb.pitch = minPitch + this.random.nextFloat() * (maxPitch - minPitch);
			tries++;
		} while (Math.hypot(orb.yaw - relative, orb.pitch - viewPitch) < minDistance && tries < 30);
	}

	private float relativeYaw(float viewYaw) {
		return Mth.wrapDegrees(viewYaw - this.baseYaw);
	}

	private Vec3 position(Orb orb) {
		return this.anchor.add(Vec3.directionFromRotation(orb.pitch, this.baseYaw + orb.yaw).scale(orb.distance));
	}

	// ------------------------------------------------------------------------------------------------------------
	// Results
	// ------------------------------------------------------------------------------------------------------------

	public float accuracy() {
		return this.shots == 0 ? 0.0F : this.hits / (float) this.shots;
	}

	public double averageTime() {
		return this.hits == 0 ? 0.0 : this.hitTimeTotal / (double) this.hits;
	}

	public float tracking() {
		return this.trackTotal == 0L ? 0.0F : this.trackOn / (float) this.trackTotal;
	}

	public double averageVertical() {
		return this.errorSamples == 0 ? 0.0 : this.verticalTotal / this.errorSamples;
	}

	/** Final score: points scaled by accuracy (tracking: percent on target × 100). */
	public int score() {
		if (this.mode == Mode.TRACKING) {
			return Math.round(this.tracking() * 10000.0F);
		}
		return (int) Math.round(this.points * this.accuracy());
	}

	/** Score of a round for the sensitivity finder, roughly 0..1. */
	public double normalizedScore(long roundMillis) {
		if (this.mode == Mode.TRACKING) {
			return this.tracking();
		}
		double perSecond = this.hits / Math.max(1.0, roundMillis / 1000.0);
		return Math.clamp(perSecond / 1.6, 0.0, 1.2) * this.accuracy();
	}

	// ------------------------------------------------------------------------------------------------------------
	// Geometry
	// ------------------------------------------------------------------------------------------------------------

	/** Distance along the ray to a sphere, or -1 when the ray misses it. */
	public static double hitDistance(Vec3 origin, Vec3 direction, Vec3 center, double radius) {
		Vec3 toCenter = center.subtract(origin);
		double along = toCenter.dot(direction);
		if (along < 0.0) {
			return -1.0;
		}
		double distanceSq = toCenter.lengthSqr() - along * along;
		return distanceSq <= radius * radius ? along : -1.0;
	}

	private static double angle(Vec3 a, Vec3 b) {
		return Math.acos(Math.clamp(a.dot(b), -1.0, 1.0));
	}
}
