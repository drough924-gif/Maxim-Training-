package maxim.training.client.mods.list;

import java.util.Locale;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * What am I looking at (like WAILA): the block or creature under the crosshair with its item, its name and one useful
 * detail: for blocks the right tool and how long breaking takes, for creatures their health in hearts.
 */
public final class LookAtMod extends HudMod {
	private final Setting.Bool blocks;
	private final Setting.Bool entities;
	private final Setting.Bool details;
	private final Setting.Bool background;
	private boolean has;
	private ItemStack icon = ItemStack.EMPTY;
	private @Nullable String iconKey;
	private String name = "";
	private String detail = "";
	private int detailColor = Theme.TEXT_2;
	/** Health in hearts, or a negative number for things without health. */
	private float hearts = -1.0F;
	private float maxHearts;

	public LookAtMod() {
		super("waila", "Blick-Info", "scan_eye", false, Anchor.TOP, 0, 60,
			"Zeigt oben, worauf du schaust (wie WAILA): Block oder Wesen mit Bild und Namen. Bei Blöcken siehst du, ob dein Werkzeug "
				+ "passt und wie lange das Abbauen dauert, bei Wesen ihr Leben in Herzen.");
		this.blocks = this.bool("blocks", "Blöcke", "Zeigt Infos zu dem Block, auf den du schaust", true);
		this.entities = this.bool("entities", "Wesen", "Zeigt Infos zu Spielern, Mobs und Items", true);
		this.details = this.bool("details", "Details", "Werkzeug und Abbauzeit bei Blöcken, Leben bei Wesen", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Info", true);
	}

	@Override
	public void tick(Minecraft mc) {
		this.has = false;
		this.hearts = -1.0F;
		this.iconKey = null;
		this.detail = "";
		HitResult hit = mc.hitResult;
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		if (hit == null || level == null || player == null) {
			return;
		}
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK && this.blocks.on()) {
			this.block(level, player, blockHit.getBlockPos());
		} else if (hit instanceof EntityHitResult entityHit && this.entities.on()) {
			this.entity(entityHit.getEntity());
		}
	}

	private void block(ClientLevel level, LocalPlayer player, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) {
			return;
		}
		this.has = true;
		this.name = state.getBlock().getName().getString();
		this.icon = state.getCloneItemStack(level, pos, false);
		if (this.icon.isEmpty()) {
			this.iconKey = "box";
		}
		if (!this.details.on()) {
			return;
		}
		float progress = state.getDestroyProgress(player, level, pos);
		if (state.getDestroySpeed(level, pos) < 0.0F || progress <= 0.0F) {
			this.detail = "Unzerstörbar";
			this.detailColor = Theme.DANGER;
			return;
		}
		String tool = tool(state);
		ItemStack held = player.getMainHandItem();
		boolean fits = tool != null && (state.requiresCorrectToolForDrops() ? held.isCorrectToolForDrops(state) : held.getDestroySpeed(state) > 1.0F);
		String time = progress >= 1.0F ? "sofort" : seconds((int) Math.ceil(1.0F / progress));
		if (tool == null) {
			this.detail = "Mit der Hand  " + time;
			this.detailColor = Theme.TEXT_2;
		} else if (fits) {
			this.detail = tool + "  " + time;
			this.detailColor = Theme.SUCCESS;
		} else if (state.requiresCorrectToolForDrops()) {
			this.detail = tool + " nötig  " + time;
			this.detailColor = Theme.DANGER;
		} else {
			this.detail = tool + " ist besser  " + time;
			this.detailColor = Theme.WARN;
		}
	}

	private void entity(Entity entity) {
		this.has = true;
		if (entity instanceof ItemEntity item) {
			ItemStack stack = item.getItem();
			this.icon = stack;
			this.name = stack.getHoverName().getString() + (stack.getCount() > 1 ? " ×" + stack.getCount() : "");
			return;
		}
		this.name = ChatFormatting.stripFormatting(entity.getDisplayName().getString());
		ItemStack pick = entity.getPickResult();
		this.icon = pick != null ? pick : ItemStack.EMPTY;
		if (this.icon.isEmpty()) {
			this.iconKey = entity instanceof Player ? "user" : "bot";
		}
		if (this.details.on() && entity instanceof LivingEntity living) {
			this.hearts = living.getHealth() / 2.0F;
			this.maxHearts = living.getMaxHealth() / 2.0F;
		}
	}

	/** The tool that breaks {@code state} fastest, as a German word; null when the hand is as good as any tool. */
	private static @Nullable String tool(BlockState state) {
		if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
			return "Spitzhacke";
		}
		if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
			return "Axt";
		}
		if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
			return "Schaufel";
		}
		if (state.is(BlockTags.MINEABLE_WITH_HOE)) {
			return "Hacke";
		}
		if (state.is(BlockTags.SWORD_EFFICIENT) || state.is(BlockTags.SWORD_INSTANTLY_MINES)) {
			return "Schwert";
		}
		return null;
	}

	private static String seconds(int ticks) {
		return String.format(Locale.GERMANY, "%.1f s", ticks / 20.0F);
	}

	private static String hearts(float hearts) {
		return hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.format(Locale.GERMANY, "%.1f", hearts);
	}

	// ------------------------------------------------------------------ drawing

	private record View(@Nullable ItemStack stack, @Nullable Item sample, @Nullable String iconKey, String name, String detail, int detailColor,
		float hearts, float maxHearts) {
	}

	private View view(boolean preview) {
		if (!this.has && preview) {
			return new View(null, Items.OBSIDIAN, null, "Obsidian", "Spitzhacke  9,4 s", Theme.SUCCESS, -1.0F, 0.0F);
		}
		return new View(this.icon, null, this.iconKey, this.name, this.detail, this.detailColor, this.hearts, this.maxHearts);
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || this.has;
	}

	private static boolean twoLines(View view) {
		return !view.detail().isEmpty() || view.hearts() >= 0.0F;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		View view = this.view(preview);
		float pad = HudStyle.pad(g);
		float w = g.width(view.name(), Fonts.BODY_B);
		if (!view.detail().isEmpty()) {
			w = Math.max(w, g.width(view.detail(), Fonts.SMALL));
		}
		if (view.hearts() >= 0.0F) {
			w = Math.max(w, g.dpf(14) + g.width(hearts(view.hearts()) + " / " + hearts(view.maxHearts()), Fonts.SMALL_B));
		}
		float icon = twoLines(view) ? g.dpf(22) : g.dpf(16);
		return new Size(pad * 2 + icon + g.dpf(8) + w, twoLines(view) ? g.dpf(40) : g.dpf(26));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		View view = this.view(preview);
		Rect r = new Rect(x, y, size.w(), size.h());
		if (this.background.on()) {
			HudStyle.box(g, r);
		}
		float pad = HudStyle.pad(g);
		boolean two = twoLines(view);
		float icon = two ? g.dpf(22) : g.dpf(16);
		float iconX = x + pad;
		float iconY = r.cy() - icon / 2.0F;
		if (view.sample() != null) {
			g.item(view.sample(), iconX, iconY, icon, Theme.VIOLET);
		} else if (view.stack() != null && !view.stack().isEmpty()) {
			g.item(view.stack(), iconX, iconY, icon);
		} else if (view.iconKey() != null) {
			g.iconC(view.iconKey(), iconX + icon / 2.0F, r.cy(), Math.round(icon * 0.8F), Theme.TEXT_2);
		}
		float tx = iconX + icon + g.dpf(8);
		if (!two) {
			g.text(view.name(), Fonts.BODY_B, tx, r.cy(), Theme.TEXT);
			return;
		}
		g.text(view.name(), Fonts.BODY_B, tx, y + pad + g.dpf(6), Theme.TEXT);
		float line2 = y + size.h() - pad - g.dpf(6);
		if (view.hearts() >= 0.0F) {
			g.iconC("heart", tx + g.dpf(5), line2, g.dp(11), Theme.DANGER);
			g.text(hearts(view.hearts()) + " / " + hearts(view.maxHearts()), Fonts.SMALL_B, tx + g.dpf(14), line2, Theme.TEXT_2);
		} else {
			g.text(view.detail(), Fonts.SMALL, tx, line2, view.detailColor());
		}
	}
}
