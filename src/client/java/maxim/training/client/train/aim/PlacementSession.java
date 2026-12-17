package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import maxim.training.entity.AimTargetEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Crosshair placement: heads pop up at eye height somewhere left or right. Good placement means
 * the crosshair already waits at head height, so only a sideways flick is needed. Measures the
 * height error at the moment a head appears and the time to hit it.
 */
public class PlacementSession extends AimSession {
	/** Height error (degrees) that still counts as perfect. */
	private static final float PERFECT = 1.5F;

	private final int total;
	private final float angle;
	private final float maxYaw;
	private final long timeoutMs;

	private @Nullable AimTargetEntity current;
	private float currentPitch;
	private long appearAt;
	private long shownAt;
	private int spawned;
	private int timeouts;
	private int perfect;
	/** Height error at the appearance of every head, negative = crosshair above it. */
	private final List<Float> errors = new ArrayList<>();
	private final List<Integer> times = new ArrayList<>();

	public PlacementSession(Difficulty difficulty, int optionIndex, int count) {
		super(AimMode.PLACEMENT, difficulty, optionIndex, count);
		this.total = count;
		this.angle = difficulty.lerp(1.6F, 0.8F);
		this.maxYaw = difficulty.lerp(50.0F, 80.0F);
		this.timeoutMs = Math.round(difficulty.lerp(2600.0F, 1200.0F));
	}

	@Override
	protected void begin(long now) {
		this.appearAt = now + 400L * MS;
	}

	private void schedule(long now) {
		this.appearAt = now + (500L + this.random.nextInt(1100)) * MS;
	}

	private void spawnHead() {
		LocalPlayer player = this.mc.player;
		if (player == null) {
			return;
		}
		// somewhere in front of the start direction, but always a real flick away from the view
		float offset = 0.0F;
		for (int attempt = 0; attempt < 24; attempt++) {
			offset = (this.random.nextFloat() * 2.0F - 1.0F) * this.maxYaw;
			if (Math.abs(Mth.wrapDegrees(this.baseYaw + offset - player.getYRot())) >= 15.0F) {
				break;
			}
		}
		double dist = 8.0 + this.random.nextDouble() * 6.0;
		double dy = (this.random.nextDouble() * 2.0 - 1.0) * 0.12;
		Vec3 eyes = player.getEyePosition();
		Vec3 pos = eyes.add(Vec3.directionFromRotation(0.0F, this.baseYaw + offset).scale(dist)).add(0.0, dy, 0.0);
		this.currentPitch = (float) -Math.toDegrees(Math.atan2(dy, dist));
		this.current = this.spawn(pos, radiusFor(this.angle, dist), this.mode.color);
		this.spawned++;
		this.shownAt = 0;
		this.appearAt = 0;
	}

	@Override
	protected void liveFrame(long now, float partialTick) {
		LocalPlayer player = this.mc.player;
		if (this.current != null && this.shownAt == 0 && player != null) {
			// spawned last frame, drawn in this one: this is the moment that counts
			this.shownAt = now;
			this.errors.add(player.getXRot() - this.currentPitch);
		}
		if (this.current == null && this.appearAt != 0 && now >= this.appearAt && this.spawned < this.total) {
			this.spawnHead();
		}
	}

	@Override
	protected void liveTick(long now) {
		if (this.current != null && this.shownAt != 0 && (now - this.shownAt) / MS > this.timeoutMs) {
			this.despawn(this.current);
			this.targets.remove(this.current);
			this.current = null;
			this.timeouts++;
			this.registerMiss();
			this.missSound();
			this.floater("Zu langsam", Theme.DANGER);
			this.next(now);
		}
	}

	private void next(long now) {
		if (this.spawned >= this.total) {
			this.finish();
		} else {
			this.schedule(now);
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		if (this.appearAt != 0) {
			this.appearAt += pausedNanos;
		}
		if (this.shownAt != 0) {
			this.shownAt += pausedNanos;
		}
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		this.shots++;
		AimTargetEntity t = this.current;
		if (t == null || this.shownAt == 0 || raySphere(origin, dir, t.getPosition(partialTick), t.radius) < 0.0) {
			this.registerMiss();
			this.missSound();
			return;
		}
		this.registerHit();
		int ms = (int) Math.max(0, (nanos - this.shownAt) / MS);
		this.times.add(ms);
		float error = this.errors.isEmpty() ? 0.0F : this.errors.getLast();
		if (Math.abs(error) <= PERFECT) {
			this.perfect++;
			this.floater("Höhe perfekt   \u00b7   " + ms + " ms", Theme.SUCCESS);
		} else {
			String side = error < 0.0F ? "zu hoch" : "zu tief";
			int color = Math.abs(error) <= PERFECT * 3.0F ? Theme.WARN : Theme.DANGER;
			this.floater(String.format(Locale.GERMANY, "%.1f\u00b0 %s   \u00b7   %d ms", Math.abs(error), side, ms), color);
		}
		this.hitSound(Math.abs(error) <= PERFECT ? 1.3F : 1.0F);
		this.kill(t);
		this.current = null;
		this.next(System.nanoTime());
	}

	// ------------------------------------------------------------------ numbers

	private float averageError() {
		if (this.errors.isEmpty()) {
			return 0.0F;
		}
		float sum = 0.0F;
		for (float e : this.errors) {
			sum += Math.abs(e);
		}
		return sum / this.errors.size();
	}

	private int averageTime() {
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
		return (this.hits + this.timeouts) + " / " + this.total;
	}

	@Override
	protected String line() {
		if (this.errors.isEmpty()) {
			return "Fadenkreuz immer auf Kopfhöhe halten";
		}
		String error = String.format(Locale.GERMANY, "\u00d8 Höhenfehler %.1f\u00b0", this.averageError());
		String time = this.times.isEmpty() ? "" : "   \u00b7   \u00d8 " + this.averageTime() + " ms";
		return error + time + "   \u00b7   Perfekt " + this.perfect;
	}

	@Override
	protected float progress(long now) {
		return (this.hits + this.timeouts) / (float) this.total;
	}

	@Override
	protected @Nullable Result result() {
		if (this.errors.isEmpty()) {
			return null;
		}
		float avgError = this.averageError();
		int avgTime = this.averageTime();
		int done = this.hits + this.timeouts;
		float hitRate = done == 0 ? 0.0F : this.hits / (float) done;
		float placement = Anim.clamp01(1.0F - avgError / 12.0F);
		float speed = this.times.isEmpty() ? 0.0F : Anim.clamp01((1400.0F - avgTime) / 900.0F);
		int score = Math.round(100.0F * hitRate * (0.55F * placement + 0.45F * speed));
		boolean success = hitRate >= 0.8F && avgError <= this.difficulty.lerp(6.0F, 2.5F);
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("\u00d8 Höhenfehler", String.format(Locale.GERMANY, "%.1f\u00b0", avgError)));
		stats.add(stat("Perfekte Höhe", this.perfect + " / " + this.errors.size()));
		stats.add(stat("\u00d8 Zeit", this.times.isEmpty() ? "\u2013" : avgTime + " ms"));
		stats.add(stat("Getroffen", this.hits + " / " + done));
		stats.add(stat("Genauigkeit", this.accuracyPercent() + " %"));
		stats.add(stat("Zu langsam", String.valueOf(this.timeouts)));
		return new Result(score, success, stats, new Charts.Signed("HÖHE BEIM ERSCHEINEN", List.copyOf(this.errors), PERFECT, "zu hoch", "zu tief"));
	}
}
