package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import org.jspecify.annotations.Nullable;

/**
 * The server's scoreboard on the side, but movable and cleaner: without the red numbers if you like, in the mod's box
 * style and at a sharp whole-pixel text size. The text keeps the server's own colours.
 */
public final class ScoreboardMod extends HudMod {
	private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value)
		.reversed()
		.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);
	private static ScoreboardMod instance;

	private record Line(Component name, Component score) {
	}

	private record Board(Component title, List<Line> lines) {
	}

	private final Setting.Bool numbers;
	private final Setting.Bool title;
	private final Setting.Bool background;
	private final Setting.Bool shadow;

	public ScoreboardMod() {
		super("scoreboard", "Scoreboard", "scoreboard", Category.HUD, true, Anchor.RIGHT, 0, 0,
			"Das Scoreboard vom Server, aber verschiebbar und aufgeräumt, auf Wunsch ohne die roten Zahlen.");
		this.numbers = this.bool("numbers", "Rote Zahlen", "Zeigt die Punkte rechts neben jeder Zeile", false);
		this.title = this.bool("title", "Überschrift", "Zeigt den Titel über den Zeilen", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter dem Scoreboard", true);
		this.shadow = this.bool("shadow", "Textschatten", "Schatten hinter der Schrift wie im normalen Spiel", false);
		instance = this;
	}

	/** Whether the vanilla sidebar should stay hidden because this mod draws it. */
	public static boolean replacesVanilla() {
		return instance != null && instance.enabled();
	}

	private static @Nullable Board board() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return null;
		}
		Scoreboard scoreboard = mc.level.getScoreboard();
		Objective objective = null;
		PlayerTeam team = scoreboard.getPlayersTeam(mc.player.getScoreboardName());
		if (team != null) {
			Optional<TeamColor> color = team.getColor();
			if (color.isPresent()) {
				objective = scoreboard.getDisplayObjective(color.get().displaySlot());
			}
		}
		if (objective == null) {
			objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		}
		if (objective == null) {
			return null;
		}
		NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
		List<Line> lines = new ArrayList<>();
		for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective).stream().filter(e -> !e.isHidden()).sorted(ORDER).limit(15L).toList()) {
			Component name = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName());
			lines.add(new Line(ChatMods.NickHider.hide(name), entry.formatValue(format)));
		}
		return new Board(ChatMods.NickHider.hide(objective.getDisplayName()), lines);
	}

	private static Board sample() {
		List<Line> lines = List.of(
			new Line(Component.literal("Kills: ").append(Component.literal("12").withColor(0x55FF55)), Component.literal("4").withColor(0xFF5555)),
			new Line(Component.literal("Tode: ").append(Component.literal("3").withColor(0xFF5555)), Component.literal("3").withColor(0xFF5555)),
			new Line(Component.literal("Map: ").append(Component.literal("Arena").withColor(0xFFFF55)), Component.literal("2").withColor(0xFF5555)),
			new Line(Component.literal("Runde ").append(Component.literal("2").withColor(0x55FFFF)), Component.literal("1").withColor(0xFF5555)));
		return new Board(Component.literal("MAXIM PVP").withColor(0xFFAA00), lines);
	}

	private @Nullable Board current(boolean preview) {
		Board board = board();
		return board == null && preview ? sample() : board;
	}

	/** Text size: a whole multiple of the font's pixels, so the letters stay sharp. */
	private static int textScale(Gfx g) {
		return Math.max(1, Math.round(g.u / 0.6F * 0.75F));
	}

	@Override
	public boolean visible(boolean preview) {
		return this.current(preview) != null;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		Board board = this.current(preview);
		if (board == null) {
			return new Size(0, 0);
		}
		Font font = Minecraft.getInstance().font;
		int k = textScale(g);
		int width = this.title.on() ? font.width(board.title()) : 0;
		for (Line line : board.lines()) {
			width = Math.max(width, font.width(line.name()) + (this.numbers.on() ? font.width(" ") * 2 + font.width(line.score()) : 0));
		}
		float pad = HudStyle.pad(g);
		float rows = board.lines().size() * 10.0F * k;
		float head = this.title.on() ? 12.0F * k : 0.0F;
		return new Size(pad * 2 + width * k, pad * 2 + head + rows - k);
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		Board board = this.current(preview);
		if (board == null) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		int k = textScale(g);
		float pad = HudStyle.pad(g);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float left = x + pad;
		float right = x + size.w() - pad;
		float top = y + pad;
		if (this.title.on()) {
			float titleX = x + (size.w() - font.width(board.title()) * k) / 2.0F;
			this.text(g, font, board.title(), titleX, top, k);
			g.rect(left, top + 10.5F * k, right - left, Math.max(1, k / 2), 0x22FFFFFF);
			top += 12.0F * k;
		}
		for (Line line : board.lines()) {
			this.text(g, font, line.name(), left, top, k);
			if (this.numbers.on()) {
				this.text(g, font, line.score(), right - font.width(line.score()) * k, top, k);
			}
			top += 10.0F * k;
		}
	}

	private void text(Gfx g, Font font, Component text, float x, float y, int k) {
		g.g.pose().pushMatrix();
		g.g.pose().translate(Math.round(x), Math.round(y));
		g.g.pose().scale(k, k);
		g.g.text(font, text, 0, 0, 0xFFFFFFFF, this.shadow.on());
		g.g.pose().popMatrix();
	}
}
