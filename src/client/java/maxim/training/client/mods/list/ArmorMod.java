package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Armor and held item with their durability, so you see in time when a piece is about to break. */
public final class ArmorMod extends HudMod {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND,
		EquipmentSlot.OFFHAND};
	/** Sample armor for the HUD editor; made late, item stacks cannot be made before a world was loaded once. */
	private static ItemStack @Nullable [] sample;

	private final Setting.Choice layout;
	private final Setting.Choice text;
	private final Setting.Bool hand;
	private final Setting.Bool background;

	public ArmorMod() {
		super("armor", "Rüstung", "shield", true, Anchor.BOTTOM_RIGHT, 0, 0, "Deine Rüstung und das Item in der Hand mit Haltbarkeit. Rot heißt: gleich kaputt.");
		this.layout = this.choice("layout", "Anordnung", "Untereinander oder nebeneinander", 0, "Senkrecht", "Waagerecht");
		this.text = this.choice("text", "Haltbarkeit", "Wie die Haltbarkeit angezeigt wird", 0, "Prozent", "Zahl", "Aus");
		this.hand = this.bool("hand", "Hand-Items", "Zeigt auch, was du in den Händen hältst", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Anzeige", true);
	}

	private List<ItemStack> items(boolean preview) {
		List<ItemStack> out = new ArrayList<>();
		LocalPlayer player = Minecraft.getInstance().player;
		int count = this.hand.on() ? SLOTS.length : 4;
		for (int i = 0; i < count; i++) {
			ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemBySlot(SLOTS[i]);
			out.add(stack);
		}
		boolean empty = out.stream().allMatch(ItemStack::isEmpty);
		if (empty && preview && Gfx.itemsReady()) {
			if (sample == null) {
				sample = new ItemStack[]{new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
					new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY};
			}
			out.clear();
			for (int i = 0; i < count; i++) {
				out.add(sample[i]);
			}
		}
		out.removeIf(ItemStack::isEmpty);
		return out;
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || !this.items(false).isEmpty();
	}

	private String label(ItemStack stack) {
		if (!stack.isDamageableItem()) {
			return stack.getCount() > 1 ? String.valueOf(stack.getCount()) : "";
		}
		int left = stack.getMaxDamage() - stack.getDamageValue();
		return switch (this.text.index()) {
			case 0 -> Math.round(100.0F * left / stack.getMaxDamage()) + " %";
			case 1 -> String.valueOf(left);
			default -> "";
		};
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<ItemStack> items = this.items(preview);
		float icon = g.dpf(18);
		float pad = HudStyle.pad(g) * 0.75F;
		if (this.layout.index() == 0) {
			float textW = 0;
			for (ItemStack stack : items) {
				textW = Math.max(textW, g.width(this.label(stack), Fonts.SMALL_B));
			}
			float w = pad * 2 + icon + (textW > 0 ? g.dpf(6) + textW : 0);
			return new Size(w, pad * 2 + items.size() * g.dpf(22) - g.dpf(4));
		}
		float w = pad * 2;
		for (ItemStack stack : items) {
			w += Math.max(icon, g.width(this.label(stack), Fonts.TINY)) + g.dpf(6);
		}
		return new Size(w - g.dpf(6), pad * 2 + icon + (this.text.index() == 2 ? 0 : g.dpf(12)));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<ItemStack> items = this.items(preview);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float icon = g.dpf(18);
		float pad = HudStyle.pad(g) * 0.75F;
		float cx = x + pad;
		float cy = y + pad;
		for (ItemStack stack : items) {
			String label = this.label(stack);
			int color = stack.isDamageableItem() ? (stack.getBarColor() | 0xFF000000) : 0xFFF1F5F9;
			if (stack.isDamageableItem() && stack.getDamageValue() == 0) {
				color = Theme.SUCCESS;
			}
			if (this.layout.index() == 0) {
				g.item(stack, cx, cy, icon);
				if (!label.isEmpty()) {
					g.text(label, Fonts.SMALL_B, cx + icon + g.dpf(6), cy + icon / 2.0F, color);
				}
				cy += g.dpf(22);
			} else {
				float cell = Math.max(icon, g.width(label, Fonts.TINY));
				g.item(stack, cx + (cell - icon) / 2.0F, cy, icon);
				if (!label.isEmpty()) {
					g.textCenter(label, Fonts.TINY, cx + cell / 2.0F, cy + icon + g.dpf(7), color);
				}
				cx += cell + g.dpf(6);
			}
		}
	}
}
