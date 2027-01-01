package com.reystin.ninelives.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.BadgeStyle;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Клиентский слой рендера 3D-бейджей Nine Lives над/вокруг скина игрока.
 * Поддерживает 8 воксельных моделей, 4 позиции, 4 стиля окружения, плавное
 * вращение, покачивание, emissive-свечение и клиентские тумблеры настроек.
 */
public final class OverheadBadgeRenderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** Базовый масштаб модели в мире при scale = 1.00× (сбалансирован с шириной головы игрока 0.5 бл.). */
	private static final float BASE_MODEL_SCALE = 0.74f;

	public OverheadBadgeRenderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
			AvatarRenderState state, float yRot, float xRot) {
		NLClientConfig config = NLClientConfig.get();
		if (ClientState.isModDisabled() || !config.overheadBadges) return;
		if (state.distanceToCameraSq > BadgeRenderData.MAX_RENDER_DIST_SQ) return;

		String badgeId = state.getData(BadgeRenderData.ACTIVE_BADGE);
		if (badgeId == null || badgeId.isEmpty()) return;
		Badge badge = Badge.byId(badgeId);
		if (badge == null) return;

		BadgeStyle style = state.getData(BadgeRenderData.BADGE_STYLE);
		if (style == null) style = BadgeStyle.DEFAULT;
		Badge3DModels.BadgeRig rig = Badge3DModels.rig(badge);
		if (rig == null) return;

		boolean anim = config.animations;
		float t = anim ? state.ageInTicks : 0f;
		float effectiveSpin = anim ? style.spinSpeed() : 0f;
		float bob = anim ? Mth.sin(t * 0.11f) * 0.032f : 0f;

		ModelPart head = this.getParentModel().head;

		poseStack.pushPose();
		// Якорь на смещении головы (учитывает приседание), но БЕЗ pitch/roll наклона головы.
		poseStack.translate(head.x / 16.0f, head.y / 16.0f, head.z / 16.0f);

		applyPositionOffset(poseStack, style, t, anim, effectiveSpin, bob);

		float scale = BASE_MODEL_SCALE * style.scale();
		poseStack.scale(scale, scale, scale);

		// Вращение самой 3D-модели вокруг вертикальной оси Y.
		poseStack.pushPose();
		float modelYawDeg = effectiveSpin > 0f ? (t * 2.4f * effectiveSpin) : 28.0f;
		poseStack.rotateDegrees(Axis.YP, modelYawDeg);

		rig.applyAnimation(t, anim);

		// Основная воксельная модель (освещается светом мира, тест глубины включён).
		collector.submitModelPart(
				rig.root(), poseStack, RenderTypes.entityCutout(Badge3DModels.TEXTURE),
				packedLight, OverlayTexture.NO_OVERLAY, null);

		// Светящиеся в темноте акценты (глаза, самоцветы, огонь, нимб короны, ядро).
		if (style.glow() && !rig.emissiveRoot().isEmpty()) {
			collector.order(1).submitModelPart(
					rig.emissiveRoot(), poseStack, RenderTypes.eyes(Badge3DModels.EMISSIVE_TEXTURE),
					LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
		}
		poseStack.popPose();

		// Эффект окружения (уважает клиентский тумблер «Частицы»).
		if (config.particles && style.effect() != BadgeStyle.Effect.NONE) {
			submitEffect(poseStack, collector, packedLight, style, rig.palette(), t, anim, effectiveSpin);
		}

		poseStack.popPose();
	}

	private static void applyPositionOffset(PoseStack poseStack, BadgeStyle style,
			float t, boolean anim, float effectiveSpin, float bob) {
		float hOff = style.heightOffset();
		switch (style.position()) {
			case ABOVE_HEAD -> poseStack.translate(0.0f, -(0.50f + 0.42f + hOff) + bob, 0.0f);
			case ORBIT_HEAD -> {
				float orbitAngle = (anim && effectiveSpin > 0f) ? (t * 0.055f * effectiveSpin) : 0.72f;
				float radius = 0.56f + 0.08f * (style.scale() - 1.0f);
				float ox = Mth.cos(orbitAngle) * radius;
				float oz = Mth.sin(orbitAngle) * radius;
				float oy = -(0.38f + hOff) + Mth.sin(orbitAngle) * 0.09f + bob;
				poseStack.translate(ox, oy, oz);
			}
			case SHOULDER_RIGHT -> poseStack.translate(-0.52f, -(0.28f + hOff) + bob, -0.02f);
			case BACK_HALO -> poseStack.translate(0.0f, -(0.30f + hOff) + bob, 0.46f);
		}
	}

	private static void submitEffect(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
			BadgeStyle style, Badge3DModels.Palette palette, float t, boolean anim, float effectiveSpin) {
		RenderType fxType = style.glow()
				? RenderTypes.entityTranslucentEmissive(Badge3DModels.EMISSIVE_TEXTURE)
				: RenderTypes.entityCutout(Badge3DModels.TEXTURE);
		int fxLight = style.glow() ? LightCoordsUtil.FULL_BRIGHT : packedLight;
		boolean spin = anim && effectiveSpin > 0f;

		switch (style.effect()) {
			case SPARKLES -> submitSparkles(poseStack, collector, fxType, fxLight, palette, t, anim, spin, effectiveSpin, 5);
			case HALO_RING -> {
				submitHaloRing(poseStack, collector, fxType, fxLight, palette.primaryArgb(), t, spin, effectiveSpin);
				submitSparkles(poseStack, collector, fxType, fxLight, palette, t, anim, spin, effectiveSpin, 3);
			}
			case ORBIT_RUNES -> submitOrbitRunes(poseStack, collector, fxType, fxLight, palette, t, anim, spin, effectiveSpin);
			case NONE -> {
			}
		}
	}

	private static void submitSparkles(PoseStack poseStack, SubmitNodeCollector collector, RenderType fxType,
			int fxLight, Badge3DModels.Palette palette, float t, boolean anim, boolean spin, float rate, int count) {
		ModelPart cube = Badge3DModels.sparkleCube();
		for (int i = 0; i < count; i++) {
			float phase = (float) (i * Math.PI * 2.0 / count);
			float angle = phase + (spin ? t * (0.048f + (i % 2) * 0.014f) * rate : 0.4f);
			float radius = 0.44f + (i % 3) * 0.055f;
			float yOff = ((i % 2 == 0) ? -0.15f : 0.13f) + (spin ? Mth.sin(t * 0.13f + phase) * 0.055f : 0f);
			float pulse = anim ? (0.58f + 0.42f * (0.5f + 0.5f * Mth.sin(t * 0.21f + phase * 1.7f))) : 0.85f;
			int tint = (i % 2 == 0) ? palette.primaryArgb() : palette.secondaryArgb();

			poseStack.pushPose();
			poseStack.translate(Mth.cos(angle) * radius, yOff, Mth.sin(angle) * radius);
			poseStack.rotateDegrees(Axis.YP, spin ? (t * 4.5f * rate + i * 47f) : (i * 35f));
			poseStack.rotateDegrees(Axis.XP, 45.0f);
			poseStack.scale(pulse, pulse, pulse);
			collector.order(1).submitModelPart(cube, poseStack, fxType, fxLight, OverlayTexture.NO_OVERLAY, null, tint);
			poseStack.popPose();
		}
	}

	private static void submitHaloRing(PoseStack poseStack, SubmitNodeCollector collector, RenderType fxType,
			int fxLight, int primaryArgb, float t, boolean spin, float rate) {
		poseStack.pushPose();
		poseStack.rotateDegrees(Axis.ZP, 10.0f);
		poseStack.rotateDegrees(Axis.YP, spin ? (-t * 2.2f * rate) : 18.0f);
		collector.order(1).submitModelPart(
				Badge3DModels.haloRing(), poseStack, fxType, fxLight, OverlayTexture.NO_OVERLAY, null, primaryArgb);
		poseStack.popPose();
	}

	private static void submitOrbitRunes(PoseStack poseStack, SubmitNodeCollector collector, RenderType fxType,
			int fxLight, Badge3DModels.Palette palette, float t, boolean anim, boolean spin, float rate) {
		ModelPart rune = Badge3DModels.orbitRune();
		poseStack.pushPose();
		poseStack.rotateDegrees(Axis.ZP, -12.0f);
		for (int i = 0; i < 3; i++) {
			float phase = (float) (i * Math.PI * 2.0 / 3.0);
			float angle = phase + (spin ? -t * 0.055f * rate : 0.3f);
			float radius = 0.50f;
			int tint = (i == 0) ? palette.primaryArgb() : palette.secondaryArgb();

			poseStack.pushPose();
			poseStack.translate(Mth.cos(angle) * radius, spin ? Mth.sin(t * 0.14f + phase) * 0.045f : 0f,
					Mth.sin(angle) * radius);
			poseStack.rotateDegrees(Axis.YP, spin ? (t * 5.0f * rate + i * 60f) : (25f + i * 40f));
			collector.order(1).submitModelPart(rune, poseStack, fxType, fxLight, OverlayTexture.NO_OVERLAY, null, tint);
			poseStack.popPose();
		}
		poseStack.popPose();
	}
}
