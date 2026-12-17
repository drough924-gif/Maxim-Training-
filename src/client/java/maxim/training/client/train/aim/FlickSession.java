package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import maxim.training.entity.AimTargetEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One target at a time. Flick mode spreads them wide (always at least a real flick away), the
 * precision mode uses tiny targets close to each other. Measures the time to kill every target.
 */
public class FlickSession extends AimSession {
	protected static final double DISTANCE = 12.0;

	protected final float radius;
	protected final int total;
	protected int spawned;
	protected @Nullable AimTargetEntity current;
	/** When the current target was first drawn (0 until then) and when it was spawned. */
	protected long shownAt;
	protected long spawnedAt;
	protected float curYaw;
	protected float curPitch;
	protected final List<Integer> times = new ArrayList<>();

	public FlickSession(AimMode mode, Difficulty difficulty, int optionIndex, int count) {
		super(mode, difficulty, optionIndex, count);
		this.total = count;
		float angle = mode == AimMode.MICRO ? difficulty.lerp(0.75F, 0.32F) : difficulty.lerp(1.7F, 0.75F);
		this.radius = radiusFor(angle, DISTANCE);
	}

	@Override
	protected void begin(long now) {
		this.next(now);
	}

	/** Spawns the next target or finishes. */
	protected void next(long now) {
		if (this.spawned >= this.total) {
			this.finish();
			return;
		}
		this.spawned++;
		this.pickAngles();
		this.current = this.spawn(this.at(this.curYaw, this.curPitch, DISTANCE), this.radius, this.mode.color);
		this.spawnedAt = now;
		this.shownAt = 0;
	}

	private void pickAngles() {
		if (this.mode == AimMode.MICRO) {
			float dy = (2.5F + this.random.nextFloat() * 6.0F) * (this.random.nextBoolean() ? 1 : -1);
			float dp = (1.0F + this.random.nextFloat() * 3.5F) * (this.random.nextBoolean() ? 1 : -1);
			this.curYaw = Math.clamp(this.curYaw + dy, -16.0F, 16.0F);
			this.curPitch = Math.clamp(this.curPitch + dp, -9.0F, 7.0F);
			return;
		}
		float maxYaw = this.difficulty.lerp(38.0F, 70.0F);
		float maxPitch = this.difficulty.lerp(12.0F, 24.0F);
		float yaw;
		float pitch;
		int tries = 0;
		do {
			yaw = (this.random.nextFloat() * 2.0F - 1.0F) * maxYaw;
			pitch = (this.random.nextFloat() * 2.0F - 1.0F) * maxPitch - 3.0F;
		} while (Math.hypot(yaw - this.curYaw, pitch - this.curPitch) < 16.0 && ++tries < 30);
		this.curYaw = yaw;
		this.curPitch = pitch;
	}

	@Override
	protected void liveFrame(long now, float partialTick) {
		if (this.current != null && this.shownAt == 0) {
			this.shownAt = now;
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		this.spawnedAt += pausedNanos;
		if (this.shownAt != 0) {
			this.shownAt += pausedNanos;
		}
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		this.shots++;
		AimTargetEntity target = this.current;
		if (target == null || this.pick(origin, dir, partialTick) != target) {
			this.registerMiss();
			this.missSound();
			return;
		}
		this.registerHit();
		int ttk = (int) Math.max(0L, (nanos - (this.shownAt != 0 ? this.shownAt : this.spawnedAt)) / MS);
		this.times.add(ttk);
		this.kill(target);
		this.current = null;
		this.hitSound(0.9F + 0.6F * Anim.clamp01((1100.0F - ttk) / 800.0F));
		this.onHit(ttk);
		this.next(nanos);
	}

	/** Called after every hit, before the next target. */
	protected void onHit(int ttk) {
		this.floater(ttk + " ms", ttkColor(ttk));
	}

	protected static int ttkColor(int ttk) {
		return ttk < 450 ? Theme.SUCCESS : ttk < 700 ? 0xFF86EFAC : ttk < 950 ? Theme.WARN : 0xFFFB923C;
	}

	protected final int averageTime() {
		if (this.times.isEmpty()) {
			return 0;
		}
		long sum = 0;
		for (int t : this.times) {
			sum += t;
		}
		return (int) (sum / this.times.size());
	}

	@Override
	protected String counter(long now) {
		return this.hits + " / " + this.total;
	}

	@Override
	protected String line() {
		if (this.times.isEmpty()) {
			return this.mode == AimMode.MICRO ? "Ruhig bleiben, dann klicken" : "Schnell hin, sauber stoppen, klicken";
		}
		return "\u00d8 " + this.averageTime() + " ms   \u00b7   Genauigkeit " + this.accuracyPercent() + " %   \u00b7   Serie " + this.streak;
	}

	@Override
	protected float progress(long now) {
		return this.hits / (float) this.total;
	}

	@Override
	protected @Nullable Result result() {
		if (this.times.isEmpty()) {
			return null;
		}
		int avg = this.averageTime();
		int best = Integer.MAX_VALUE;
		int worst = 0;
		for (int t : this.times) {
			best = Math.min(best, t);
			worst = Math.max(worst, t);
		}
		float accuracy = this.hits / (float) Math.max(1, this.shots);
		boolean micro = this.mode == AimMode.MICRO;
		float speed = micro ? Anim.clamp01((1000.0F - avg) / 700.0F) : Anim.clamp01((1150.0F - avg) / 750.0F);
		int score = Math.round(100.0F * (0.25F + 0.75F * speed) * (float) Math.pow(accuracy, 1.5));
		float limit = micro ? this.difficulty.lerp(1000.0F, 600.0F) : this.difficulty.lerp(1100.0F, 650.0F);
		boolean success = accuracy >= 0.75F && avg <= limit;
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("\u00d8 Zeit pro Ziel", avg + " ms"));
		stats.add(stat("Schnellstes", best + " ms"));
		stats.add(stat("Langsamstes", worst + " ms"));
		stats.add(stat("Genauigkeit", this.accuracyPercent() + " %"));
		stats.add(stat("Fehlschüsse", String.valueOf(this.shots - this.hits)));
		stats.add(stat("Beste Serie", String.valueOf(this.bestStreak)));
		return new Result(score, success, stats, new Charts.Bars("ZEIT PRO ZIEL", "ms", List.copyOf(this.times), 600, FlickSession::ttkColor));
	}
}
