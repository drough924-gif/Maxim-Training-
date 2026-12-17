package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import maxim.training.server.Kits;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Shield stun drill: break the bot's shield with the axe, then land the follow-up hit
 * (ideally with the sword) as fast as possible.
 */
public class ShieldDrill extends Drill {
	private @Nullable Arena arena;
	private @Nullable TrainingBot bot;
	private int stuns;
	private int disables;
	private int blockedHits;
	private long disableTick = -1;
	private final List<Integer> reactionTicks = new ArrayList<>();
	private int swordFollowUps;
	private int bestTicks = Integer.MAX_VALUE;

	public ShieldDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, Math.max(count, 5), variant);
	}

	@Override
	public String id() {
		return "shield";
	}

	@Override
	public String title() {
		return "Schild-Stun";
	}

	@Override
	public int accentColor() {
		return 0xFFF97316;
	}

	@Override
	protected void setup() {
		BlockPos center = BlockPos.containing(this.player.getX(), Arena.skyY(this.level, this.player.getY()), this.player.getZ());
		this.arena = Arena.build(this.blocks, center, 8, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.ORANGE).defaultBlockState());
		this.blocks.track(this.arena.bounds());
		var inv = this.player.getInventory();
		inv.setItem(0, new ItemStack(Items.DIAMOND_AXE));
		inv.setItem(1, Kits.ench(this.level, Items.DIAMOND_SWORD, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 1));
		this.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		this.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		this.player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		this.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		this.player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		this.teleport(net.minecraft.world.phys.Vec3.atBottomCenterOf(center).add(0, 1, 3), 180.0F, 0.0F);

		TrainingBot bot = ModEntities.TRAINING_BOT.create(this.level, EntitySpawnReason.EVENT);
		if (bot != null) {
			var pos = net.minecraft.world.phys.Vec3.atBottomCenterOf(center).add(0, 1, -1);
			bot.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
			bot.configure(TrainingBot.Behavior.SHIELD_WALL, this.difficulty);
			bot.setAnchor(pos);
			bot.setTarget(this.player);
			bot.setListener(this);
			bot.setSkin(this.level.getRandom().nextInt(18));
			bot.setCustomName(Component.literal("Schild-Bot").withColor(0xFFF97316));
			bot.setCustomNameVisible(true);
			bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			bot.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			bot.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			if (this.difficulty.ordinal() >= Difficulty.HARD.ordinal()) {
				bot.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
			}
			this.spawn(bot);
			this.bot = bot;
		}
		this.title("\u00a76Schild-Stun", "\u00a77Axt bricht Schild \u2192 sofort nachschlagen!", 5, 50, 10);
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		return this.arena != null ? this.arena.bounds().inflate(6.0) : null;
	}

	@Override
	protected void onTick() {
		if (this.arena != null && this.arena.fellOff(this.player.position())) {
			this.teleport(this.arena.playerSpawn(), 180.0F, 0.0F);
		}
		// a stun window that was not used in time
		if (this.disableTick >= 0 && this.ticks - this.disableTick > 40) {
			this.disableTick = -1;
		}
	}

	@Override
	public void onBotShieldDisabled(TrainingBot bot, LivingEntity attacker) {
		if (attacker != this.player) {
			return;
		}
		this.disables++;
		this.disableTick = this.ticks;
	}

	@Override
	public void onBotBlocked(TrainingBot bot, LivingEntity attacker) {
		if (attacker == this.player) {
			this.blockedHits++;
		}
	}

	@Override
	public void onBotHurt(TrainingBot bot, DamageSource source, float amount) {
		bot.setHealth(bot.getMaxHealth());
		if (source.getDirectEntity() != this.player || this.disableTick < 0 || this.ticks == this.disableTick) {
			return;
		}
		int reaction = (int) (this.ticks - this.disableTick);
		this.disableTick = -1;
		this.stuns++;
		this.reactionTicks.add(reaction);
		this.bestTicks = Math.min(this.bestTicks, reaction);
		boolean sword = this.player.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS);
		if (sword) {
			this.swordFollowUps++;
		}
		String rating = reaction <= 6 ? "\u00a7d\u00a7lPERFEKT" : reaction <= 10 ? "\u00a7a\u00a7lSTARK" : reaction <= 16 ? "\u00a7eGut" : "\u00a76Zu langsam";
		this.title(rating, "\u00a77Stun in \u00a7f" + reaction * 50 + "ms" + (sword ? "" : " \u00a78(Tipp: zum Schwert wechseln)"), 0, 20, 6);
		this.sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 0.8F + Math.max(0, 20 - reaction) * 0.05F);
		if (this.stuns >= this.count) {
			this.complete();
		}
	}

	@Override
	public void onBotHitTarget(TrainingBot bot, LivingEntity target, float damage) {
	}

	private void complete() {
		double avg = this.reactionTicks.stream().mapToInt(Integer::intValue).average().orElse(40);
		int score = (int) Math.round(Math.clamp(110 - avg * 4.5, 10, 100));
		List<String> lines = new ArrayList<>();
		lines.add(line("Stuns", this.stuns));
		lines.add(line("Ø Reaktion", Math.round(avg * 50) + "ms"));
		lines.add(line("Beste Reaktion", this.bestTicks * 50 + "ms"));
		lines.add(line("Mit Schwert", this.swordFollowUps + "/" + this.stuns));
		lines.add(line("Geblockte Schläge", this.blockedHits));
		lines.add(line("Schild gebrochen", this.disables + "x"));
		this.finish(true, score, lines);
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected List<String> hudLines() {
		List<String> lines = new ArrayList<>();
		lines.add(line("Stuns", this.stuns + "/" + this.count));
		double avg = this.reactionTicks.stream().mapToInt(Integer::intValue).average().orElse(0);
		lines.add(line("Ø Reaktion", this.reactionTicks.isEmpty() ? "-" : Math.round(avg * 50) + "ms"));
		lines.add(line("Status", this.disableTick >= 0 ? "\u00a7aJETZT SCHLAGEN!" : (this.bot != null && this.bot.isShieldDisabled() ? "Schild unten" : "Schild brechen")));
		return lines;
	}

	@Override
	protected float hudProgress() {
		return this.stuns / (float) this.count;
	}
}
