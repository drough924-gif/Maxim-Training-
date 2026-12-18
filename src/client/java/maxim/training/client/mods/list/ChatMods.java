package maxim.training.client.mods.list;

import com.mojang.authlib.GameProfile;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;

/** Chat mods: a tidier chat, the nick hider and keys that send a ready-made text. */
public final class ChatMods {
	private ChatMods() {
	}

	/** Stacks repeated messages into one with a counter, adds the time to each message and keeps a longer history. */
	public static final class Chat extends ClientMod {
		private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
		private static final int[] HISTORY = {100, 500, 1000};
		private static Chat instance;
		private final Setting.Bool stack;
		private final Setting.Bool time;
		private final Setting.Choice history;
		/** The last message as the server sent it, how often it came in a row, and the chat line made from it. */
		private @Nullable String lastText;
		private int lastCount;
		private @Nullable GuiMessage lastMessage;
		/** The message on its way into the chat, between {@link #decorate} and {@link #added}. */
		private @Nullable String pendingText;
		private int pendingCount;

		public Chat() {
			super("chat", "Chat", "text", Category.COMFORT, false,
				"Ein aufgeräumter Chat: Gleiche Nachrichten hintereinander werden zu einer mit Zähler, auf Wunsch mit Uhrzeit, "
					+ "und du kannst viel weiter nach oben scrollen.");
			this.stack = this.bool("stack", "Gleiche stapeln", "Dieselbe Nachricht mehrmals hintereinander wird zu einer mit (2×)", true);
			this.time = this.bool("time", "Uhrzeit", "Zeigt vor jeder Nachricht, wann sie kam", false);
			this.history = this.choice("history", "Verlauf", "Gespeicherte Nachrichten (sonst 100)", 1, "100",
				"500", "1000");
			instance = this;
		}

		/** How many messages and lines the chat keeps; {@code vanilla} while the mod is off. */
		public static int historyLimit(int vanilla) {
			Chat mod = instance;
			return mod != null && mod.enabled() ? Math.max(vanilla, HISTORY[mod.history.index()]) : vanilla;
		}

		/**
		 * Called with every message before the chat stores it: adds the time and the repeat counter. {@code messages}
		 * is the chat's message list, newest first.
		 */
		public static Component decorate(Component contents, List<GuiMessage> messages) {
			Chat mod = instance;
			if (mod == null) {
				return contents;
			}
			mod.pendingText = null;
			if (!mod.enabled()) {
				mod.lastMessage = null;
				return contents;
			}
			String text = contents.getString();
			int count = 1;
			GuiMessage last = mod.lastMessage;
			if (mod.stack.on() && last != null && text.equals(mod.lastText) && !messages.isEmpty() && messages.getFirst() == last) {
				count = mod.lastCount + 1;
			}
			mod.pendingText = text;
			mod.pendingCount = count;
			if (!mod.time.on() && count == 1) {
				return contents;
			}
			MutableComponent out = Component.empty();
			if (mod.time.on()) {
				out.append(Component.literal(LocalTime.now().format(TIME) + " ").withStyle(ChatFormatting.DARK_GRAY));
			}
			out.append(contents);
			if (count > 1) {
				out.append(Component.literal(" (" + count + "×)").withStyle(ChatFormatting.GRAY));
			}
			return out;
		}

		/**
		 * Called once the chat shows {@code message}, right before it adds it: a repeated message replaces the one before.
		 */
		public static void added(GuiMessage message, List<GuiMessage> messages, List<GuiMessage.Line> lines) {
			Chat mod = instance;
			if (mod == null || mod.pendingText == null) {
				return;
			}
			GuiMessage previous = mod.lastMessage;
			if (mod.pendingCount > 1 && previous != null) {
				messages.removeIf(m -> m == previous);
				lines.removeIf(line -> line.parent() == previous);
			}
			mod.lastText = mod.pendingText;
			mod.lastCount = mod.pendingCount;
			mod.lastMessage = message;
			mod.pendingText = null;
		}

		@Override
		protected void onDisable() {
			this.lastMessage = null;
			this.lastText = null;
		}
	}

	/**
	 * Nick hider: shows another name instead of yours, but only on your own screen. Handy for videos and streams.
	 */
	public static final class NickHider extends ClientMod {
		private static NickHider instance;
		private final Setting.Text nick;
		private final Setting.Bool skin;
		private @Nullable String patternName;
		private @Nullable Pattern pattern;

		public NickHider() {
			super("nick_hider", "Nick Hider", "mask", Category.COMFORT, false,
				"Zeigt auf deinem Bildschirm einen anderen Namen statt deinem: im Chat, in der Tab-Liste, über deinem Kopf, in Titeln "
					+ "und im Scoreboard. Perfekt für Videos und Streams. Andere Spieler sehen weiter deinen echten Namen.");
			this.nick = this.text("nick", "Name", "So heißt du auf deinem Bildschirm", "Du", 16, "Neuer Name");
			this.skin = this.bool("skin", "Skin verstecken", "Zeigt dir bei dir selbst den Standard-Skin", false);
			instance = this;
		}

		/** Your name with the nick in its place, keeping colours and click actions; unchanged while the mod is off. */
		public static Component hide(Component text) {
			NickHider mod = instance;
			if (mod == null || !mod.enabled()) {
				return text;
			}
			Pattern pattern = mod.pattern();
			if (pattern == null || !pattern.matcher(text.getString()).find()) {
				return text;
			}
			String nick = Matcher.quoteReplacement(mod.nick.text().strip());
			MutableComponent out = Component.empty();
			text.visitWithoutResult((style, part) -> {
				out.append(Component.literal(pattern.matcher(part).replaceAll(nick)).setStyle(style));
				return Optional.empty();
			}, Style.EMPTY);
			return out;
		}

		/** Whether {@code profile} is you and the mod hides your skin. */
		public static boolean hidesSkin(GameProfile profile) {
			NickHider mod = instance;
			return mod != null && mod.enabled() && mod.skin.on() && isSelf(profile);
		}

		/** Whether {@code profile} is the player on this PC. */
		public static boolean isSelf(GameProfile profile) {
			Minecraft mc = Minecraft.getInstance();
			LocalPlayer player = mc.player;
			if (player != null) {
				return profile.id().equals(player.getUUID());
			}
			return profile.name().equalsIgnoreCase(mc.getUser().getName());
		}

		/** Your name as a whole word, any case; null when there is nothing to replace. */
		private @Nullable Pattern pattern() {
			Minecraft mc = Minecraft.getInstance();
			String name = mc.player != null ? mc.player.getGameProfile().name() : mc.getUser().getName();
			String nick = this.nick.text().strip();
			if (name.isEmpty() || nick.isEmpty() || nick.equals(name)) {
				return null;
			}
			if (!name.equals(this.patternName)) {
				this.pattern = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
				this.patternName = name;
			}
			return this.pattern;
		}
	}

	/** Auto text keys: each key sends its own ready-made message or command, like "gg" after a round. */
	public static final class TextKeys extends ClientMod {
		private static final int SLOTS = 3;
		private static final KeyMapping[] KEYS = new KeyMapping[SLOTS];
		private final Setting.Text[] texts = new Setting.Text[SLOTS];
		private long lastSent;

		public TextKeys() {
			super("text_keys", "Text-Tasten", "send", Category.COMFORT, false,
				"Schickt auf Knopfdruck einen fertigen Text in den Chat, zum Beispiel „gg“ nach einer Runde oder einen Befehl wie /spawn. "
					+ "Höchstens einmal pro Sekunde, damit dich kein Server wegen Spam rauswirft.");
			String[] examples = {"gg", "/spawn", "Gute Runde!"};
			for (int i = 0; i < SLOTS; i++) {
				this.texts[i] = this.text("text_" + (i + 1), "Text " + (i + 1), "Mit / vorne ein Befehl", i == 0 ? "gg" : "", 100,
					"zum Beispiel " + examples[i]);
			}
		}

		public static void bind(int slot, KeyMapping key) {
			KEYS[slot] = key;
		}

		@Override
		public List<KeySlot> keySlots() {
			List<KeySlot> slots = new ArrayList<>();
			for (int i = 0; i < SLOTS; i++) {
				if (KEYS[i] != null) {
					String text = this.texts[i].text().strip();
					slots.add(new KeySlot("Taste " + (i + 1), KEYS[i], text.isEmpty() ? "Noch kein Text" : "Sendet „" + text + "“"));
				}
			}
			return slots;
		}

		@Override
		protected void onEnable() {
			// presses made while the mod was off do not count
			for (KeyMapping key : KEYS) {
				while (key != null && key.consumeClick()) {
					continue;
				}
			}
		}

		@Override
		public void tick(Minecraft mc) {
			for (int i = 0; i < SLOTS; i++) {
				while (KEYS[i] != null && KEYS[i].consumeClick()) {
					this.send(mc, this.texts[i].text().strip());
				}
			}
		}

		private void send(Minecraft mc, String text) {
			LocalPlayer player = mc.player;
			long now = System.currentTimeMillis();
			if (text.isEmpty() || player == null || mc.gui.screen() != null || now - this.lastSent < 1000L) {
				return;
			}
			this.lastSent = now;
			if (text.startsWith("/")) {
				player.connection.sendCommand(text.substring(1));
			} else {
				player.connection.sendChat(text);
			}
		}
	}
}
