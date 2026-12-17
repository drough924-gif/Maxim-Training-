package maxim.training.client.train.aim;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.entity.ClientTrainingBot;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bots that run, strafe and jump around the player like real opponents. They only exist on this
 * client, more can be added or removed during the session (arrow keys by default). Counts the
 * time the crosshair is on a bot, the bot under the crosshair gets a green outline.
 */
public class BotTrackingSession extends AimSession {
	public static final int MAX_BOTS = 8;
	private static final double RANGE = 64.0;
	private static final int OUTLINE = 0x4ADE80;
	private static final int[] FLOOR_SEARCH = {0, -1, 1, -2, 2, -3, 3, -4, -5, -6};

	private final long durationMs;
	private final List<ClientTrainingBot> bots = new ArrayList<>();
	private @Nullable ClientTrainingBot tracked;
	private int mostBots;

	private long lastFrame;
	private long onNanos;
	private long totalNanos;
	private long currentRun;
	private long bestRun;

	/** {@code seconds} 0 trains until the player stops. */
	public BotTrackingSession(Difficulty difficulty, int optionIndex, int seconds) {
		super(AimMode.BOTS, difficulty, optionIndex, seconds);
		this.durationMs = seconds * 1000L;
	}

	@Override
	public boolean finishOnStop() {
		return this.durationMs == 0;
	}

	@Override
	protected void begin(long now) {
		int count = Math.clamp(ModConfig.get().trackerBots, 1, MAX_BOTS);
		for (int i = 0; i < count; i++) {
			this.addBot();
		}
		this.lastFrame = now;
	}

	// ------------------------------------------------------------------ bots

	private void addBot() {
		ClientLevel level = this.mc.level;
		LocalPlayer player = this.mc.player;
		if (level == null || player == null || this.bots.size() >= MAX_BOTS) {
			return;
		}
		ClientTrainingBot bot = new ClientTrainingBot(ModEntities.TRAINING_BOT, level);
		bot.setId(nextEntityId());
		bot.configure(TrainingBot.Behavior.TRACKER, this.difficulty);
		bot.setClientOnly(true);
		bot.setSkin(this.random.nextInt(18));
		this.place(bot, player);
		level.addEntity(bot);
		this.bots.add(bot);
		this.mostBots = Math.max(this.mostBots, this.bots.size());
	}

	private void removeBot() {
		if (this.bots.isEmpty()) {
			return;
		}
		ClientTrainingBot bot = this.bots.removeLast();
		if (bot == this.tracked) {
			this.tracked = null;
		}
		this.despawn(bot);
	}

	/** Puts the bot on the ground a few blocks in front of the player, facing him. */
	private void place(ClientTrainingBot bot, LocalPlayer player) {
		Vec3 pos = player.position();
		for (int attempt = 0; attempt < 16; attempt++) {
			float spread = attempt < 8 ? 55.0F : 180.0F;
			float yaw = player.getYRot() + (this.random.nextFloat() * 2.0F - 1.0F) * spread;
			double dist = 5.5 + this.random.nextDouble() * 3.0;
			Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
			double x = player.getX() + dir.x * dist;
			double z = player.getZ() + dir.z * dist;
			double y = this.floor(x, player.getY(), z);
			if (!Double.isNaN(y)) {
				pos = new Vec3(x, y, z);
				break;
			}
		}
		float face = (float) (Mth.atan2(player.getZ() - pos.z, player.getX() - pos.x) * Mth.RAD_TO_DEG) - 90.0F;
		bot.snapTo(pos, face, 0.0F);
		bot.setYHeadRot(face);
		bot.setYBodyRot(face);
		bot.setDeltaMovement(Vec3.ZERO);
	}

	/** Standing height near {@code y}: solid ground with two free blocks above, else NaN. */
	private double floor(double x, double y, double z) {
		ClientLevel level = this.mc.level;
		if (level == null) {
			return Double.NaN;
		}
		int bx = Mth.floor(x);
		int by = Mth.floor(y);
		int bz = Mth.floor(z);
		for (int dy : FLOOR_SEARCH) {
			BlockPos ground = new BlockPos(bx, by + dy - 1, bz);
			BlockState below = level.getBlockState(ground);
			if (below.getCollisionShape(level, ground).isEmpty() || !this.free(ground.above()) || !this.free(ground.above(2))) {
				continue;
			}
			return ground.getY() + below.getCollisionShape(level, ground).max(Direction.Axis.Y);
		}
		return Double.NaN;
	}

	private boolean free(BlockPos pos) {
		ClientLevel level = this.mc.level;
		return level != null && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
	}

	// ------------------------------------------------------------------ flow

	@Override
	protected void liveTick(long now) {
		if (this.durationMs > 0 && this.liveMs(now) >= this.durationMs) {
			this.finish();
			return;
		}
		LocalPlayer player = this.mc.player;
		if (player == null) {
			return;
		}
		for (ClientTrainingBot bot : this.bots) {
			// lost bots (fell down, got stuck far away) come back in front of the player
			if (bot.distanceToSqr(player) > 28.0 * 28.0 || Math.abs(bot.getY() - player.getY()) > 8.0) {
				this.place(bot, player);
			}
		}
	}

	@Override
	protected void liveFrame(long now, float partialTick) {
		long dt = Math.min(now - this.lastFrame, 100L * MS);
		this.lastFrame = now;
		LocalPlayer player = this.mc.player;
		ClientLevel level = this.mc.level;
		if (player == null || level == null) {
			return;
		}
		Vec3 origin = player.getEyePosition(partialTick);
		Vec3 end = origin.add(this.view().scale(RANGE));
		double limit = RANGE;
		BlockHitResult block = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (block.getType() != HitResult.Type.MISS) {
			limit = block.getLocation().distanceTo(origin);
		}
		ClientTrainingBot hit = null;
		double best = limit;
		for (ClientTrainingBot bot : this.bots) {
			AABB box = bot.getBoundingBox().move(bot.getPosition(partialTick).subtract(bot.position())).inflate(0.05);
			if (box.contains(origin)) {
				hit = bot;
				break;
			}
			Optional<Vec3> point = box.clip(origin, end);
			if (point.isPresent()) {
				double d = point.get().distanceTo(origin);
				if (d < best) {
					best = d;
					hit = bot;
				}
			}
		}
		if (hit != this.tracked) {
			if (this.tracked != null) {
				this.tracked.setOutline(false, OUTLINE);
			}
			if (hit != null) {
				hit.setOutline(true, OUTLINE);
			}
			this.tracked = hit;
		}
		if (this.bots.isEmpty()) {
			return;
		}
		this.totalNanos += dt;
		if (hit != null) {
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

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		LocalPlayer player = this.mc.player;
		if (player != null) {
			player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
		}
		if (this.bots.isEmpty()) {
			return;
		}
		this.shots++;
		if (this.tracked != null) {
			this.registerHit();
			this.tracked.animateHurt(0.0F);
			this.hitSound(1.0F + Math.min(this.streak, 10) * 0.04F);
		} else {
			this.registerMiss();
			this.missSound();
		}
	}

	@Override
	protected void otherKey(InputConstants.Key key, long nanos) {
		if (MaximTrainingClient.botAdd.matches(key)) {
			if (this.bots.size() >= MAX_BOTS) {
				this.floater("Maximal " + MAX_BOTS + " Bots", Theme.WARN);
				return;
			}
			this.addBot();
			this.play(SoundEvents.NOTE_BLOCK_PLING, 1.4F, 0.35F);
			this.floater("+1 Bot   \u00b7   " + this.bots.size(), Theme.SUCCESS);
		} else if (MaximTrainingClient.botRemove.matches(key) && !this.bots.isEmpty()) {
			this.removeBot();
			this.play(SoundEvents.NOTE_BLOCK_BASS, 0.9F, 0.35F);
			this.floater("\u22121 Bot   \u00b7   " + this.bots.size(), Theme.TEXT_2);
		}
	}

	@Override
	protected void cleanup() {
		for (ClientTrainingBot bot : this.bots) {
			this.despawn(bot);
		}
		this.bots.clear();
		this.tracked = null;
	}

	// ------------------------------------------------------------------ hud

	/** Short key name, arrows for the default keys. */
	static String keyLabel(KeyMapping mapping) {
		String name = mapping.saveString();
		return switch (name) {
			case "key.keyboard.up" -> "\u2191";
			case "key.keyboard.down" -> "\u2193";
			default -> mapping.getTranslatedKeyMessage().getString();
		};
	}

	private int percent() {
		return this.totalNanos == 0 ? 0 : Math.round(100.0F * this.onNanos / this.totalNanos);
	}

	@Override
	protected String counter(long now) {
		long ms = this.liveMs(now);
		return this.durationMs == 0 ? clock(ms) : clock(this.durationMs - ms);
	}

	@Override
	protected String line() {
		String bots = this.bots.size() == 1 ? "1 Bot" : this.bots.size() + " Bots";
		if (this.totalNanos == 0) {
			return bots + "   \u00b7   Fadenkreuz auf den Bots halten";
		}
		return "Auf den Bots " + this.percent() + " %   \u00b7   " + bots + "   \u00b7   Serie " + String.format(Locale.GERMANY, "%.1f s", this.currentRun / 1e9);
	}

	@Override
	protected float progress(long now) {
		return this.durationMs == 0 ? 0.0F : this.liveMs(now) / (float) this.durationMs;
	}

	@Override
	protected void drawHud(Gfx g, long now, float partialTick) {
		if (!this.live) {
			return;
		}
		// key hints above the hotbar
		String add = keyLabel(MaximTrainingClient.botAdd);
		String remove = keyLabel(MaximTrainingClient.botRemove);
		float cy = g.height - g.dpf(92);
		float w = g.dpf(56) + g.width(add, Fonts.TINY) + g.width(remove, Fonts.TINY) + g.width("Bot dazu", Fonts.SMALL) + g.width("Bot weg", Fonts.SMALL);
		float x = Math.round(g.width / 2.0F - w / 2.0F);
		x = TrainingHud.hint(g, x, cy, add, "Bot dazu");
		TrainingHud.hint(g, x + g.dpf(18), cy, remove, "Bot weg");
		if (this.bots.isEmpty()) {
			String text = "Keine Bots \u2013 dr\u00fccke " + add;
			float tw = g.width(text, Fonts.BODY_B) + g.dpf(36);
			Rect r = new Rect(Math.round(g.width / 2.0F - tw / 2.0F), g.height / 2.0F + g.dpf(30), tw, g.dpf(40));
			TrainingHud.card(g, r, this.mode.color);
			g.textCenter(text, Fonts.BODY_B, r.cx(), r.cy(), Theme.TEXT);
		}
	}

	// ------------------------------------------------------------------ result

	@Override
	protected @Nullable Result result() {
		if (this.totalNanos < 2000L * MS) {
			return null;
		}
		int pct = this.percent();
		int score = Math.clamp(Math.round(pct * 1.1F), 0, 100);
		boolean success = pct >= Math.round(this.difficulty.lerp(40.0F, 60.0F));
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("Auf den Bots", pct + " %"));
		stats.add(stat("Zeit drauf", String.format(Locale.GERMANY, "%.1f s", this.onNanos / 1e9)));
		stats.add(stat("Längste Serie", String.format(Locale.GERMANY, "%.1f s", this.bestRun / 1e9)));
		stats.add(stat("Bots (max.)", String.valueOf(this.mostBots)));
		if (this.shots > 0) {
			stats.add(stat("Klick-Treffer", this.hits + " / " + this.shots));
			stats.add(stat("Beste Hit-Serie", String.valueOf(this.bestStreak)));
		} else {
			stats.add(stat("Dauer", clock(this.totalNanos / MS)));
		}
		return new Result(score, success, stats, null);
	}
}
