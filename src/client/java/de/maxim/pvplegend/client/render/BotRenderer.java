package de.maxim.pvplegend.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.maxim.pvplegend.entity.PvpBot;
import java.util.Locale;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

/**
 * Draws a training bot exactly like a player: one of the nine default skins (wide arms), armor, held items, shield
 * and bow poses and stuck arrows.
 */
public final class BotRenderer extends LivingEntityRenderer<PvpBot, AvatarRenderState, PlayerModel> {
	private static final PlayerSkin[] SKINS = new PlayerSkin[PvpBot.NAMES.length];

	static {
		for (int i = 0; i < SKINS.length; i++) {
			Identifier id = Identifier.withDefaultNamespace("entity/player/wide/" + PvpBot.NAMES[i].toLowerCase(Locale.ROOT));
			SKINS[i] = new PlayerSkin(new ClientAsset.ResourceTexture(id), null, null, PlayerModelType.WIDE, true);
		}
	}

	public BotRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		this.addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new PlayerModel(part, false)),
				context.getEquipmentRenderer()));
		this.addLayer(new PlayerItemInHandLayer<>(this));
		this.addLayer(new ArrowLayer<>(this, context));
	}

	@Override
	public Identifier getTextureLocation(AvatarRenderState state) {
		return state.skin.body().texturePath();
	}

	@Override
	protected void scale(AvatarRenderState state, PoseStack poseStack) {
		poseStack.scale(0.9375F, 0.9375F, 0.9375F);
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new AvatarRenderState();
	}

	@Override
	public void extractRenderState(PvpBot bot, AvatarRenderState state, float partialTicks) {
		super.extractRenderState(bot, state, partialTicks);
		HumanoidMobRenderer.extractHumanoidRenderState(bot, state, partialTicks, this.itemModelResolver);
		state.leftArmPose = armPose(bot, HumanoidArm.LEFT);
		state.rightArmPose = armPose(bot, HumanoidArm.RIGHT);
		state.skin = SKINS[bot.getSkinIndex()];
		state.arrowCount = bot.getArrowCount();
		state.id = bot.getId();
		state.showCape = false;
		state.isSpectator = false;
	}

	private static HumanoidModel.ArmPose armPose(PvpBot bot, HumanoidArm arm) {
		ItemStack main = bot.getItemInHand(InteractionHand.MAIN_HAND);
		ItemStack off = bot.getItemInHand(InteractionHand.OFF_HAND);
		HumanoidModel.ArmPose mainPose = armPose(bot, main, InteractionHand.MAIN_HAND);
		HumanoidModel.ArmPose offPose = armPose(bot, off, InteractionHand.OFF_HAND);
		if (mainPose.isTwoHanded()) {
			offPose = off.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		}
		return bot.getMainArm() == arm ? mainPose : offPose;
	}

	private static HumanoidModel.ArmPose armPose(PvpBot bot, ItemStack stack, InteractionHand hand) {
		if (stack.isEmpty()) {
			return HumanoidModel.ArmPose.EMPTY;
		}
		if (!bot.isSwinging() && stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) {
			return HumanoidModel.ArmPose.CROSSBOW_HOLD;
		}
		if (bot.getUsedItemHand() == hand && bot.getUseItemRemainingTicks() > 0) {
			ItemUseAnimation animation = stack.getUseAnimation();
			if (animation == ItemUseAnimation.BLOCK) {
				return HumanoidModel.ArmPose.BLOCK;
			}
			if (animation == ItemUseAnimation.BOW) {
				return HumanoidModel.ArmPose.BOW_AND_ARROW;
			}
			if (animation == ItemUseAnimation.CROSSBOW) {
				return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
			}
			if (animation == ItemUseAnimation.SPEAR) {
				return HumanoidModel.ArmPose.SPEAR;
			}
		}
		return HumanoidMobRenderer.usesSpearPose(stack, hand.asArm(bot.getMainArm()), bot) ? HumanoidModel.ArmPose.SPEAR
				: HumanoidModel.ArmPose.ITEM;
	}
}
