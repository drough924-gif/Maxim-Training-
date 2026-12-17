package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.core.Difficulty;
import maxim.training.entity.AimTargetEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Three targets on a grid; every hit spawns the next one somewhere else. */
public class GridshotSession extends AimSession {
	private static final int COLS = 5;
	private static final int ROWS = 4;
	private static final double DISTANCE = 12.0;

	private final long durationMs;
	private final float radius;
	private final float spreadYaw;
	private final float spreadPitch;
	/** Grid cell of every live target, in the same order as {@link #cellOf}. */
	private final List<Integer> cells = new ArrayList<>();
	private final List<AimTargetEntity> cellOf = new ArrayList<>();

	public GridshotSession(Difficulty difficulty, int optionIndex, int seconds) {
		super(AimMode.GRIDSHOT, difficulty, optionIndex, seconds);
		this.durationMs = seconds * 1000L;
		this.radius = radiusFor(difficulty.lerp(1.9F, 0.85F), DISTANCE);
		this.spreadYaw = difficulty.lerp(13.0F, 22.0F);
		this.spreadPitch = difficulty.lerp(8.0F, 13.0F);
	}

	@Override
	protected void begin(long now) {
		for (int i = 0; i < 3; i++) {
			this.spawnInFreeCell(-1);
		}
	}

	private void spawnInFreeCell(int avoid) {
		int cell;
		int tries = 0;
		do {
			cell = this.random.nextInt(COLS * ROWS);
		} while ((this.cells.contains(cell) || cell == avoid) && ++tries < 50);
		float fx = (cell % COLS) / (float) (COLS - 1) * 2.0F - 1.0F;
		float fy = (cell / COLS) / (float) (ROWS - 1) * 2.0F - 1.0F;
		float jitter = 0.18F;
		float yaw = (fx + (this.random.nextFloat() - 0.5F) * jitter) * this.spreadYaw;
		float pitch = (fy + (this.random.nextFloat() - 0.5F) * jitter) * this.spreadPitch - 2.0F;
		AimTargetEntity t = this.spawn(this.at(yaw, pitch, DISTANCE), this.radius, this.mode.color);
		this.cells.add(cell);
		this.cellOf.add(t);
	}

	@Override
	protected void liveTick(long now) {
		if (this.liveMs(now) >= this.durationMs) {
			this.finish();
		}
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		this.shots++;
		AimTargetEntity hit = this.pick(origin, dir, partialTick);
		if (hit == null) {
			this.registerMiss();
			this.missSound();
			return;
		}
		this.registerHit();
		this.hitSound(1.0F + Math.min(0.6F, this.streak * 0.02F));
		int index = this.cellOf.indexOf(hit);
		int cell = index >= 0 ? this.cells.remove(index) : -1;
		if (index >= 0) {
			this.cellOf.remove(index);
		}
		this.kill(hit);
		this.spawnInFreeCell(cell);
	}

	@Override
	protected String counter(long now) {
		return clock(this.durationMs - this.liveMs(now));
	}

	@Override
	protected String line() {
		if (this.shots == 0) {
			return "Triff die Ziele so schnell du kannst";
		}
		return "Treffer " + this.hits + "   \u00b7   Genauigkeit " + this.accuracyPercent() + " %   \u00b7   Serie " + this.streak;
	}

	@Override
	protected float progress(long now) {
		return this.liveMs(now) / (float) this.durationMs;
	}

	@Override
	protected @Nullable Result result() {
		if (this.shots == 0) {
			return null;
		}
		float seconds = this.durationMs / 1000.0F;
		float perSecond = this.hits / seconds;
		float accuracy = this.hits / (float) this.shots;
		// 4 hits per second with full accuracy is a perfect run
		int score = Math.round(100.0F * Anim.clamp01(perSecond / 4.0F) * (0.5F + 0.5F * accuracy));
		boolean success = accuracy >= 0.7F && perSecond >= this.difficulty.lerp(1.0F, 2.2F);
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("Treffer", String.valueOf(this.hits)));
		stats.add(stat("Genauigkeit", this.accuracyPercent() + " %"));
		stats.add(stat("Pro Sekunde", String.format(java.util.Locale.GERMANY, "%.2f", perSecond)));
		stats.add(stat("Fehlschüsse", String.valueOf(this.shots - this.hits)));
		stats.add(stat("\u00d8 pro Ziel", this.hits == 0 ? "-" : Math.round(this.durationMs / (float) this.hits) + " ms"));
		stats.add(stat("Beste Serie", String.valueOf(this.bestStreak)));
		return new Result(score, success, stats, null);
	}
}
