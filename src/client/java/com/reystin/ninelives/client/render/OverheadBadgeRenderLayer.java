package com.reystin.ninelives.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.BadgeStyle;
import com.reystin.ninelives.core.BadgeVfxMath;
import net.minecraft.client.Minecraft;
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
import org.joml.Matrix4f;

/**
 * Клиентский слой рендера 3D-бейджей Nine Lives над/вокруг скина игрока.
 * Поддерживает 8 воксельных моделей, 4 позиции, 4 стиля окружения, плавное
 * вращение, динамический наклон, мягкий billboard-bloom, emissive-свечение
 * и клиентские тумблеры настроек.
 */
public final class OverheadBadgeRenderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** Базовый масштаб модели в мире при scale = 1.00× (сбалансирован с шириной головы игрока 0.5 бл.). */
	private static final float BASE_MODEL_SCALE = 0.74f;
	/** Полуразмер радиального billboard-ореола в единицах масштаба модели. */
	private static final float GLOW_HALF_EXTENT = 0.66f;
	/** Смещение bloom-квада вдоль оси взгляда за центр модели, чтобы depth test вырезал силуэт. */
	private static final float GLOW_DEPTH_OFFSET = -0.22f;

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

		// Мягкий радиальный billboard-bloom позади модели (рендерится ДО модели, только при glow == true).
		if (style.glow()) {
			submitBillboardGlow(poseStack, collector, rig.palette().primaryArgb(), state.isUpsideDown);
		}

		// Вращение и лёгкий динамический наклон 3D-модели, чтобы грани по-разному ловили свет мира.
		poseStack.pushPose();
		boolean animateSpin = BadgeVfxMath.shouldAnimate(anim, style.spinSpeed());
		float modelYawDeg = animateSpin ? (t * 2.4f * effectiveSpin) : 28.0f;
		poseStack.rotateDegrees(Axis.YP, modelYawDeg);
		poseStack.rotateDegrees(Axis.XP, BadgeVfxMath.tiltXDeg(t, animateSpin));
		poseStack.rotateDegrees(Axis.ZP, BadgeVfxMath.tiltZDeg(t, animateSpin));

		rig.applyAnimation(t, animateSpin);

		// Основная воксельная модель (самосветящиеся модели вроде живого пламени не гаснут в темноте при glow == true).
		int bodyLight = (style.glow() && rig.selfLit()) ? LightCoordsUtil.FULL_BRIGHT : packedLight;
		collector.submitModelPart(
				rig.root(), poseStack, RenderTypes.entityCutout(Badge3DModels.TEXTURE),
				bodyLight, OverlayTexture.NO_OVERLAY, null);

		// Светящиеся в темноте акценты (глаза, самоцветы, пламя, нимб короны, ядро).
		// Используем rig.hasEmissive() вместо emissiveRoot().isEmpty(), т.к. кубы лежат в дочерних частях!
		if (style.glow() && rig.hasEmissive()) {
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

	/**
	 * Рисует мягкий радиальный ореол (fake bloom) строго лицом к камере чуть позади центра модели.
	 * В 26.3 {@link RenderTypes#eyes} использует {@code BlendFunction.TRANSLUCENT} без записи глубины,
	 * поэтому непрозрачная модель вырезает свой силуэт поверх ореола, а на светлом небе нет пересвета.
	 */
	private static void submitBillboardGlow(PoseStack poseStack, SubmitNodeCollector collector,
			int primaryArgb, boolean isUpsideDown) {
		Matrix4f cur = poseStack.last().pose();
		float worldScale = Mth.sqrt(
				cur.m00() * cur.m00() + cur.m01() * cur.m01() + cur.m02() * cur.m02());
		if (worldScale <= 1.0e-4f) return;

		PoseStack billboard = new PoseStack();
		billboard.translate(cur.m30(), cur.m31(), cur.m32());
		if (BadgeVfxMath.isWorldBillboard(cur.m11(), isUpsideDown)) {
			billboard.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
		}
		billboard.translate(0.0f, 0.0f, GLOW_DEPTH_OFFSET * worldScale);

		float half = GLOW_HALF_EXTENT * worldScale;
		int argb = BadgeVfxMath.glowTintArgb(primaryArgb, BadgeVfxMath.DEFAULT_GLOW_ALPHA);
		int a = (argb >>> 24) & 0xFF;
		int r = (argb >>> 16) & 0xFF;
		int g = (argb >>> 8) & 0xFF;
		int b = argb & 0xFF;

		collector.order(0).submitCustomGeometry(
				billboard,
				RenderTypes.eyes(Badge3DModels.GLOW_TEXTURE),
				(pose, consumer) -> {
					consumer.addVertex(pose, -half, -half, 0.0f)
							.setColor(r, g, b, a).setUv(0.0f, 1.0f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
							.setNormal(pose, 0.0f, 0.0f, 1.0f);
					consumer.addVertex(pose, half, -half, 0.0f)
							.setColor(r, g, b, a).setUv(1.0f, 1.0f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
							.setNormal(pose, 0.0f, 0.0f, 1.0f);
					consumer.addVertex(pose, half, half, 0.0f)
							.setColor(r, g, b, a).setUv(1.0f, 0.0f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
							.setNormal(pose, 0.0f, 0.0f, 1.0f);
					consumer.addVertex(pose, -half, half, 0.0f)
							.setColor(r, g, b, a).setUv(0.0f, 0.0f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
							.setNormal(pose, 0.0f, 0.0f, 1.0f);
				});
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
		// Непрозрачный entityCutout сохраняет чёткое 3D-освещение граней и не мутнеет на светлом небе (OIT),
		// а FULL_BRIGHT при glow == true даёт чистое ровное свечение в темноте.
		RenderType fxType = RenderTypes.entityCutout(Badge3DModels.TEXTURE);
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
			float life = BadgeVfxMath.sparklePhase(t, i, count, anim, rate);
			float envelope = BadgeVfxMath.sparkleScale(life);
			if (envelope < 0.02f) continue;

			float baseAngle = (float) (i * Math.PI * 2.0 / count);
			float angle = baseAngle + (spin ? t * (0.042f + (i % 2) * 0.012f) * rate : 0.4f);
			float radius = 0.43f + (i % 3) * 0.055f + 0.04f * envelope;
			float yOff = BadgeVfxMath.sparkleYOffset(life);
			float sparkleScale = 1.05f * envelope;
			int tint = (i % 2 == 0) ? palette.primaryArgb() : palette.secondaryArgb();

			poseStack.pushPose();
			poseStack.translate(Mth.cos(angle) * radius, yOff, Mth.sin(angle) * radius);
			poseStack.rotateDegrees(Axis.YP, spin ? (t * 4.5f * rate + i * 47f) : (i * 35f));
			poseStack.rotateDegrees(Axis.XP, 45.0f);
			poseStack.rotateDegrees(Axis.ZP, 45.0f);
			poseStack.scale(sparkleScale, sparkleScale, sparkleScale);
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
