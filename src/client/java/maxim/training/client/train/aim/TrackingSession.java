package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.screen.TrainingResult;
import maxim.training.core.Difficulty;
import maxim.training.entity.AimTargetEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A target that strafes like an opponent (sudden direction changes, a bit of up and down). The
 * score is the share of time the crosshair stays on it, measured every frame.
 */
public class TrackingSession extends AimSession {
	private static final double DISTANCE = 10.0;

	private final long durationMs;
	private final float radius;
	private final float range;
	private final float speed;
	private final int holdMin;
	private final int holdMax;
	private @Nullable AimTargetEntity target;
	private float yaw;
	private float velocity;
	private long nextTurnMs;
	private float wave;

	private long lastFrame;
	private long onNanos;
	private long totalNanos;
	private long currentRun;
	private long bestRun;
	private boolean onTarget;

	public TrackingSession(Difficulty difficulty, int optionIndex, int seconds) {
		super(AimMode.TRACKING, difficulty, optionIndex, seconds);
		this.durationMs = seconds * 1000L;
		this.radius = radiusFor(difficulty.lerp(2.4F, 1.1F), DISTANCE);
		this.range = difficulty.lerp(18.0F, 30.0F);
		this.speed = difficulty.lerp(14.0F, 36.0F);
		this.holdMin = Math.round(difficulty.lerp(900.0F, 300.0F));
		this.holdMax = Math.round(difficulty.lerp(2000.0F, 1100.0F));
	}

	@Override
	protected void begin(long now) {
		this.velocity = this.random.nextBoolean() ? this.speed : -this.speed;
		this.nextTurnMs = this.holdMin + this.random.nextInt(this.holdMax - this.holdMin + 1);
		this.target = this.spawn(this.position(), this.radius, this.mode.color);
		this.lastFrame = now;
	}

	private Vec3 position() {
		float amp = this.difficulty.lerp(2.5F, 7.0F);
		float pitch = amp * Mth.sin(this.wave) - 2.0F;
		return this.at(this.yaw, pitch, DISTANCE);
	}

	@Override
	protected void liveTick(long now) {
		long ms = this.liveMs(now);
		if (ms >= this.durationMs) {
			this.finish();
			return;
		}
		// strafe: keep the speed, flip direction at random moments and at the edges
		if (ms >= this.nextTurnMs) {
			float jitter = 0.8F + this.random.nextFloat() * 0.4F;
			this.velocity = -Math.signum(this.velocity) * this.speed * jitter;
			this.nextTurnMs = ms + this.holdMin + this.random.nextInt(this.holdMax - this.holdMin + 1);
		}
		this.yaw += this.velocity * 0.05F;
		if (Math.abs(this.yaw) > this.range) {
			this.yaw = Math.signum(this.yaw) * this.range;
			this.velocity = -this.velocity;
		}
		this.wave += this.difficulty.lerp(0.05F, 0.12F);
		if (this.target != null) {
			this.target.setPos(this.position());
			float goal = this.onTarget ? 1.0F : 0.0F;
			this.target.highlight += Math.clamp(goal - this.target.highlight, -0.34F, 0.34F);
		}
	}

	@Override
	protected void liveFrame(long now, float partialTick) {
		long dt = Math.min(now - this.lastFrame, 100L * MS);
		this.lastFrame = now;
		LocalPlayer player = this.mc.player;
		if (player == null || this.target == null) {
			return;
		}
		Vec3 origin = player.getEyePosition(partialTick);
		this.onTarget = raySphere(origin, this.view(), this.target.getPosition(partialTick), this.target.radius) >= 0.0;
		this.totalNanos += dt;
		if (this.onTarget) {
			this.onNanos += dt;
			this.currentRun += dt;
			this.bestRun = Math.max(this.bestRun, this.currentRun);
		} else {
			this.currentRun = 0;
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		this.lastFrame += pausedNanos;
	}

	private int percent() {
		return this.totalNanos == 0 ? 0 : Math.round(100.0F * this.onNanos / this.totalNanos);
	}

	@Override
	protected String counter(long now) {
		return clock(this.durationMs - this.liveMs(now));
	}

	@Override
	protected String line() {
		if (this.totalNanos == 0) {
			return "Halte das Fadenkreuz auf dem Ziel";
		}
		return "Auf dem Ziel " + this.percent() + " %   \u00b7   Serie " + String.format(Locale.GERMANY, "%.1f s", this.currentRun / 1e9);
	}

	@Override
	protected float progress(long now) {
		return this.liveMs(now) / (float) this.durationMs;
	}

	@Override
	protected @Nullable Result result() {
		if (this.totalNanos == 0) {
			return null;
		}
		int pct = this.percent();
		int score = Math.clamp(Math.round(pct * 1.1F), 0, 100);
		boolean success = pct >= Math.round(this.difficulty.lerp(45.0F, 65.0F));
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("Auf dem Ziel", pct + " %"));
		stats.add(stat("Zeit drauf", String.format(Locale.GERMANY, "%.1f s", this.onNanos / 1e9)));
		stats.add(stat("Längste Serie", String.format(Locale.GERMANY, "%.1f s", this.bestRun / 1e9)));
		stats.add(stat("Dauer", this.durationMs / 1000 + " s"));
		return new Result(score, success, stats, null);
	}
}
