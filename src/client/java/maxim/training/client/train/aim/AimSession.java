package maxim.training.client.train.aim;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import maxim.training.client.config.Stats;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.ResultScreen;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.train.Countdown;
import maxim.training.client.train.Session;
import maxim.training.client.train.Sessions;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.core.Difficulty;
import maxim.training.entity.AimTargetEntity;
import maxim.training.entity.ModEntities;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Base of the aim lab modes: countdown, pause while a menu is open, client-only targets in front
 * of the player, exact click timing, the HUD bar and the result.
 */
public abstract class AimSession extends Session {
	protected static final long MS = 1_000_000L;
	private static final float FLOATER_MS = 700.0F;
	private static int nextId = -2_000_000;

	protected final AimMode mode;
	protected final Difficulty difficulty;
	protected final int optionIndex;
	protected final int option;
	protected final Random random = new Random();
	protected final List<AimTargetEntity> targets = new ArrayList<>();
	private final List<AimTargetEntity> dying = new ArrayList<>();
	private final List<Floater> floaters = new ArrayList<>();
	private final Countdown countdown = new Countdown(3, 700);

	/** Eye position and view direction when the training started. */
	protected Vec3 eye = Vec3.ZERO;
	protected float baseYaw;
	protected boolean live;
	private long liveStart;
	private long pausedAt;
	private long pausedTotal;
	private long startedMillis;

	protected int shots;
	protected int hits;
	protected int streak;
	protected int bestStreak;

	private record Floater(String text, int color, long at) {
	}

	/** What the result screen shows. */
	protected record Result(int score, boolean success, List<TrainingResult.Stat> stats, TrainingResult.@Nullable Extra extra) {
	}

	protected AimSession(AimMode mode, Difficulty difficulty, int optionIndex, int option) {
		this.mode = mode;
		this.difficulty = difficulty;
		this.optionIndex = optionIndex;
		this.option = option;
	}

	@Override
	public String title() {
		return this.mode.label;
	}

	@Override
	public boolean blocksAttack() {
		return true;
	}

	@Override
	public void start() {
		LocalPlayer player = this.mc.player;
		if (player != null) {
			this.eye = player.getEyePosition();
			this.baseYaw = player.getYRot();
		}
		this.startedMillis = System.currentTimeMillis();
		this.countdown.restart(System.nanoTime());
		this.setup();
	}

	/** Called once at the start (before the countdown). */
	protected void setup() {
	}

	/** Called when the countdown is over. */
	protected abstract void begin(long now);

	/** Every game tick while live. */
	protected void liveTick(long now) {
	}

	/** Every frame while live. */
	protected void liveFrame(long now, float partialTick) {
	}

	/** A left click while live. */
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
	}

	/** Any other key or button while live. */
	protected void otherKey(InputConstants.Key key, long nanos) {
	}

	/** After a pause, with its length, so timers can be moved on. */
	protected void resumed(long pausedNanos) {
	}

	/** Called once when the session ends, before the result. */
	protected void cleanup() {
	}

	protected abstract String counter(long now);

	protected abstract String line();

	protected abstract float progress(long now);

	/** The result, or null when nothing was done. */
	protected abstract @Nullable Result result();

	/** Extra HUD drawing (prompts, overlays). */
	protected void drawHud(Gfx g, long now, float partialTick) {
	}

	// ------------------------------------------------------------------ flow

	@Override
	public void tick() {
		super.tick();
		long now = System.nanoTime();
		this.updateState(now);
		if (this.live && !this.paused()) {
			this.liveTick(now);
		}
		this.dying.removeIf(t -> {
			if (t.dying >= 6) {
				this.despawn(t);
				return true;
			}
			return false;
		});
	}

	private void updateState(long now) {
		if (this.mc.gui.screen() != null) {
			if (this.pausedAt == 0) {
				this.pausedAt = now;
			}
			return;
		}
		if (this.pausedAt != 0) {
			long paused = now - this.pausedAt;
			this.pausedAt = 0;
			if (this.live) {
				this.pausedTotal += paused;
				this.resumed(paused);
			} else {
				this.countdown.restart(now);
			}
		}
		if (!this.live && this.countdown.update(now)) {
			this.live = true;
			this.liveStart = now;
			this.begin(now);
		}
	}

	protected final boolean paused() {
		return this.pausedAt != 0;
	}

	/** Milliseconds of training time so far, pauses excluded. */
	protected final long liveMs(long now) {
		if (!this.live) {
			return 0;
		}
		long end = this.pausedAt != 0 ? this.pausedAt : now;
		return Math.max(0, (end - this.liveStart - this.pausedTotal) / MS);
	}

	@Override
	public void onKeyClick(InputConstants.Key key, long nanos) {
		LocalPlayer player = this.mc.player;
		if (!this.live || this.paused() || player == null) {
			return;
		}
		if (this.mc.options.keyAttack.matches(key)) {
			float pt = this.mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			this.shot(nanos, player.getEyePosition(pt), this.view(), pt);
		} else {
			this.otherKey(key, nanos);
		}
	}

	@Override
	public void stop(boolean aborted) {
		this.clearTargets();
		this.cleanup();
		if (!aborted && this.live) {
			this.showResult();
		}
	}

	// ------------------------------------------------------------------ geometry and targets

	/** Where the player looks right now (mouse movement is applied every frame). */
	protected final Vec3 view() {
		LocalPlayer player = this.mc.player;
		return player == null ? new Vec3(0, 0, 1) : Vec3.directionFromRotation(player.getXRot(), player.getYRot());
	}

	/** A point at the given angles (degrees; yaw relative to the start, pitch to the horizon). */
	protected final Vec3 at(float yawOffset, float pitch, double distance) {
		return this.eye.add(Vec3.directionFromRotation(pitch, this.baseYaw + yawOffset).scale(distance));
	}

	/** Sphere radius in blocks that looks {@code angleDeg} big from {@code distance}. */
	protected static float radiusFor(float angleDeg, double distance) {
		return (float) (distance * Math.tan(angleDeg * Mth.DEG_TO_RAD));
	}

	protected final AimTargetEntity spawn(Vec3 pos, float radius, int color) {
		AimTargetEntity t = new AimTargetEntity(ModEntities.AIM_TARGET, this.mc.level);
		t.setId(nextEntityId());
		t.snapTo(pos);
		t.radius = radius;
		t.color = color;
		if (this.mc.level != null) {
			this.mc.level.addEntity(t);
		}
		this.targets.add(t);
		return t;
	}

	/** Negative ids, so client-only entities never clash with ids from the server. */
	protected static int nextEntityId() {
		return nextId--;
	}

	/** Plays the hit animation and removes the target afterwards. */
	protected final void kill(AimTargetEntity t) {
		this.targets.remove(t);
		t.dying = 0;
		this.dying.add(t);
	}

	protected final void despawn(Entity e) {
		if (this.mc.level != null) {
			this.mc.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
		}
	}

	protected final void clearTargets() {
		for (AimTargetEntity t : this.targets) {
			this.despawn(t);
		}
		for (AimTargetEntity t : this.dying) {
			this.despawn(t);
		}
		this.targets.clear();
		this.dying.clear();
	}

	/** The nearest target on the ray, or null. */
	protected final @Nullable AimTargetEntity pick(Vec3 origin, Vec3 dir, float partialTick) {
		AimTargetEntity best = null;
		double bestT = Double.MAX_VALUE;
		for (AimTargetEntity t : this.targets) {
			double d = raySphere(origin, dir, t.getPosition(partialTick), t.radius);
			if (d >= 0.0 && d < bestT) {
				bestT = d;
				best = t;
			}
		}
		return best;
	}

	/** Distance along the ray to the sphere, or -1 when it misses. */
	protected static double raySphere(Vec3 origin, Vec3 dir, Vec3 center, double radius) {
		Vec3 oc = origin.subtract(center);
		double b = oc.dot(dir);
		double c = oc.dot(oc) - radius * radius;
		double disc = b * b - c;
		if (disc < 0.0) {
			return -1.0;
		}
		double t = -b - Math.sqrt(disc);
		if (t >= 0.0) {
			return t;
		}
		return -b + Math.sqrt(disc) >= 0.0 ? 0.0 : -1.0;
	}

	/** Angle in degrees between the view and the direction to a point. */
	protected static float angleTo(Vec3 origin, Vec3 dir, Vec3 point) {
		Vec3 to = point.subtract(origin).normalize();
		return (float) Math.toDegrees(Math.acos(Math.clamp(to.dot(dir), -1.0, 1.0)));
	}

	protected final void hitSound(float pitch) {
		this.play(SoundEvents.ARROW_HIT_PLAYER, pitch, 0.35F);
	}

	protected final void missSound() {
		this.play(SoundEvents.NOTE_BLOCK_HAT, 0.6F, 0.25F);
	}

	protected final void registerHit() {
		this.hits++;
		this.streak++;
		this.bestStreak = Math.max(this.bestStreak, this.streak);
	}

	protected final void registerMiss() {
		this.streak = 0;
	}

	protected final int accuracyPercent() {
		return this.shots == 0 ? 0 : Math.round(100.0F * this.hits / this.shots);
	}

	// ------------------------------------------------------------------ hud

	protected final void floater(String text, int color) {
		this.floaters.add(new Floater(text, color, System.nanoTime()));
	}

	@Override
	public void renderHud(Gfx g, float partialTick) {
		long now = System.nanoTime();
		this.updateState(now);
		if (this.live && !this.paused()) {
			this.liveFrame(now, partialTick);
		}
		TrainingHud.sessionBar(g, this.title(), this.difficulty, this.counter(now), this.line(), this.progress(now));
		if (!this.live) {
			this.countdown.render(g, now, this.mode.tagline, this.mode.color);
		}
		this.drawHud(g, now, partialTick);
		float fy = g.height / 2.0F + g.dpf(54);
		this.floaters.removeIf(f -> (now - f.at) / (float) MS > FLOATER_MS);
		for (Floater f : this.floaters) {
			TrainingHud.floater(g, f.text, Fonts.BODY_B, g.width / 2.0F, fy, f.color, (now - f.at) / (float) MS, FLOATER_MS);
		}
	}

	/** "0:42" from milliseconds. */
	protected static String clock(long ms) {
		long s = Math.max(0, (ms + 999) / 1000);
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	// ------------------------------------------------------------------ result

	private void showResult() {
		Result r = this.result();
		if (r == null) {
			return;
		}
		int seconds = (int) ((System.currentTimeMillis() - this.startedMillis) / 1000L);
		List<String> details = new ArrayList<>();
		for (TrainingResult.Stat s : r.stats()) {
			details.add(s.label() + "|" + s.value());
		}
		Stats.Outcome outcome = Stats.get().record(this.mode.statsKey(this.difficulty), this.mode.label, this.difficulty.ordinal(), r.success(), r.score(), details, seconds);
		AimMode m = this.mode;
		Difficulty d = this.difficulty;
		int index = this.optionIndex;
		TrainingResult result = new TrainingResult(this.mode.label, this.difficulty.label, this.difficulty.ordinal(), r.success(), r.score(), r.stats(), outcome,
			() -> Sessions.start(m.create(d, index)), r.extra());
		this.mc.gui.setScreen(new ResultScreen(result));
	}

	protected static TrainingResult.Stat stat(String label, String value) {
		return new TrainingResult.Stat(label, value);
	}
}
