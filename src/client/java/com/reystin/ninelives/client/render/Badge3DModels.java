package com.reystin.ninelives.client.render;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.BadgeVfxMath;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/**
 * 8 уникальных объёмных воксельных 3D-моделей бейджей Nine Lives + общие
 * примитивы эффектов (искры, сегментированный нимб, орбитальные кристаллы).
 * Все модели используют 128×128 атлас {@link #TEXTURE} (4×4 тайла по 32×32)
 * и парный emissive-атлас {@link #EMISSIVE_TEXTURE}.
 *
 * Система координат ModelPart: -Y вверх, +Y вниз, -Z вперёд, +Z назад.
 */
public final class Badge3DModels {
	public static final Identifier TEXTURE =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "textures/entity/badges_3d.png");
	public static final Identifier EMISSIVE_TEXTURE =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "textures/entity/badges_3d_emissive.png");
	public static final Identifier GLOW_TEXTURE =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "textures/entity/badge_glow.png");

	private static final int TEX_SIZE = 128;

	// UV-координаты 16 тайлов 32×32 (col * 32, row * 32) в badges_3d.png.
	private static final int U_BRONZE = 0, V_BRONZE = 0;
	private static final int U_STAR_CORE = 32, V_STAR_CORE = 0;
	private static final int U_EMERALD = 64, V_EMERALD = 0;
	private static final int U_EMERALD_GLEAM = 96, V_EMERALD_GLEAM = 0;

	private static final int U_AMETHYST = 0, V_AMETHYST = 32;
	private static final int U_AMETHYST_TIP = 32, V_AMETHYST_TIP = 32;
	private static final int U_BLAZE_FIRE = 64, V_BLAZE_FIRE = 32;
	private static final int U_BLAZE_CORE = 96, V_BLAZE_CORE = 32;

	private static final int U_GOLD = 0, V_GOLD = 64;
	private static final int U_GOLD_BRIGHT = 32, V_GOLD_BRIGHT = 64;
	private static final int U_RUBY = 64, V_RUBY = 64;
	private static final int U_HEART = 96, V_HEART = 64;

	private static final int U_DRAGON_DARK = 0, V_DRAGON_DARK = 96;
	private static final int U_DRAGON_SLATE = 32, V_DRAGON_SLATE = 96;
	private static final int U_DRAGON_EYE = 64, V_DRAGON_EYE = 96;
	private static final int U_WHITE = 96, V_WHITE = 96;

	private static final CubeDeformation GLOW_PUSH = new CubeDeformation(0.03f);

	private static final Map<Badge, BadgeRig> RIGS = new EnumMap<>(Badge.class);
	private static ModelPart sparkleCube;
	private static ModelPart haloRing;
	private static ModelPart orbitRune;
	private static boolean initialized;

	private Badge3DModels() {
	}

	public record Palette(int primaryArgb, int secondaryArgb) {
	}

	@FunctionalInterface
	public interface RigAnimator {
		void apply(ModelPart root, ModelPart emissiveRoot, float timeTicks, boolean animate);
	}

	public record BadgeRig(
			ModelPart root,
			ModelPart emissiveRoot,
			boolean hasEmissive,
			boolean selfLit,
			Palette palette,
			RigAnimator animator
	) {
		public void applyAnimation(float timeTicks, boolean animate) {
			if (animator != null) {
				animator.apply(root, emissiveRoot, timeTicks, animate);
			}
		}
	}

	private static BadgeRig buildRig(MeshDefinition solid, MeshDefinition em, Palette palette, RigAnimator animator) {
		return buildRig(solid, em, palette, animator, false);
	}

	private static BadgeRig buildRig(MeshDefinition solid, MeshDefinition em, Palette palette,
			RigAnimator animator, boolean selfLit) {
		ModelPart solidRoot = bake(solid);
		ModelPart emRoot = bake(em);
		// ModelPart.isEmpty() проверяет только кубы корневого узла и игнорирует дочерние части!
		// Проверяем всю иерархию через getAllParts(), чтобы emissive-детали реально рендерились.
		boolean hasEmissive = emRoot.getAllParts().stream().anyMatch(part -> !part.isEmpty());
		return new BadgeRig(solidRoot, emRoot, hasEmissive, selfLit, palette, animator);
	}

	private static void ensureInit() {
		if (initialized) return;
		initialized = true;
		RIGS.put(Badge.TIER_20, buildTier20());
		RIGS.put(Badge.TIER_40, buildTier40());
		RIGS.put(Badge.TIER_60, buildTier60());
		RIGS.put(Badge.TIER_80, buildTier80());
		RIGS.put(Badge.TIER_100, buildTier100());
		RIGS.put(Badge.HEARTKEEPER, buildHeartkeeper());
		RIGS.put(Badge.DRAGON_SLAYER, buildDragonSlayer());
		RIGS.put(Badge.CHEATED_DEATH, buildCheatedDeath());
		sparkleCube = buildSparkleCube();
		haloRing = buildHaloRing();
		orbitRune = buildOrbitRune();
	}

	public static BadgeRig rig(Badge badge) {
		ensureInit();
		return RIGS.get(badge);
	}

	public static ModelPart sparkleCube() {
		ensureInit();
		return sparkleCube;
	}

	public static ModelPart haloRing() {
		ensureInit();
		return haloRing;
	}

	public static ModelPart orbitRune() {
		ensureInit();
		return orbitRune;
	}

	private static ModelPart bake(MeshDefinition mesh) {
		return LayerDefinition.create(mesh, TEX_SIZE, TEX_SIZE).bakeRoot();
	}

	// =====================================================================
	// 1. TIER_20 — Бронзовая искра (4-лучевая объёмная звезда-компас)
	// =====================================================================

	private static BadgeRig buildTier20() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		sr.addOrReplaceChild("arms", CubeListBuilder.create()
				// Вертикальный луч (сужается к остриям)
				.texOffs(U_BRONZE, V_BRONZE).addBox(-0.6f, -5.6f, -0.6f, 1.2f, 11.2f, 1.2f)
				.texOffs(U_BRONZE, V_BRONZE).addBox(-1.2f, -3.6f, -1.0f, 2.4f, 7.2f, 2.0f)
				// Горизонтальный луч
				.texOffs(U_BRONZE, V_BRONZE).addBox(-5.2f, -0.6f, -0.6f, 10.4f, 1.2f, 1.2f)
				.texOffs(U_BRONZE, V_BRONZE).addBox(-3.4f, -1.2f, -1.0f, 6.8f, 2.4f, 2.0f)
				// Центральный гранёный ромб с глубиной по Z
				.texOffs(U_BRONZE, V_BRONZE).addBox(-2.0f, -2.0f, -1.4f, 4.0f, 4.0f, 2.8f)
				.texOffs(U_STAR_CORE, V_STAR_CORE).addBox(-1.2f, -1.2f, -1.7f, 2.4f, 2.4f, 3.4f),
				PartPose.ZERO);

		MeshDefinition em = new MeshDefinition();
		em.getRoot().addOrReplaceChild("core", CubeListBuilder.create()
				.texOffs(U_STAR_CORE, V_STAR_CORE).addBox(-1.2f, -1.2f, -1.7f, 2.4f, 2.4f, 3.4f, GLOW_PUSH)
				.texOffs(U_STAR_CORE, V_STAR_CORE).addBox(-0.7f, -2.6f, -1.1f, 1.4f, 5.2f, 2.2f, GLOW_PUSH)
				.texOffs(U_STAR_CORE, V_STAR_CORE).addBox(-2.6f, -0.7f, -1.1f, 5.2f, 1.4f, 2.2f, GLOW_PUSH),
				PartPose.ZERO);

		return buildRig(solid, em, new Palette(0xFFFFE6A3, 0xFFE89B4C), null);
	}

	// =====================================================================
	// 2. TIER_40 — Изумрудный камень (гранёный 3D-кристалл изумруда)
	// =====================================================================

	private static BadgeRig buildTier40() {
		PartPose tilt = PartPose.rotation(0f, 0f, 0.14f);
		MeshDefinition solid = new MeshDefinition();
		solid.getRoot().addOrReplaceChild("gem", CubeListBuilder.create()
				.texOffs(U_EMERALD, V_EMERALD).addBox(-2.4f, -1.8f, -1.8f, 4.8f, 3.6f, 3.6f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(-1.9f, -3.1f, -1.4f, 3.8f, 6.2f, 2.8f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(-1.2f, -4.1f, -1.0f, 2.4f, 8.2f, 2.0f)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-0.7f, -4.8f, -0.6f, 1.4f, 9.6f, 1.2f)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-1.1f, -2.5f, -2.0f, 2.2f, 5.0f, 4.0f),
				tilt);

		MeshDefinition em = new MeshDefinition();
		em.getRoot().addOrReplaceChild("gleam", CubeListBuilder.create()
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-1.1f, -2.5f, -2.0f, 2.2f, 5.0f, 4.0f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-0.7f, -4.8f, -0.6f, 1.4f, 9.6f, 1.2f, GLOW_PUSH),
				tilt);

		return buildRig(solid, em, new Palette(0xFF50F290, 0xFFB8FFD0), null);
	}

	// =====================================================================
	// 3. TIER_60 — Аметистовый кристалл (друза из 4 гранёных кристаллов)
	// =====================================================================

	private static BadgeRig buildTier60() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		// Основание друзы
		sr.addOrReplaceChild("base", CubeListBuilder.create()
				.texOffs(U_AMETHYST, V_AMETHYST).addBox(-2.6f, 2.2f, -2.2f, 5.2f, 2.0f, 4.4f),
				PartPose.ZERO);

		// Центральный высокий кристалл
		addAmethystShard(sr, er, "center", 0f, 3.2f, 0f, 0f, 0f, 0f, 2.5f, 7.6f);
		// Левый наклонный кристалл
		addAmethystShard(sr, er, "left", -1.4f, 3.2f, 0.2f, 0.08f, 0.2f, -0.58f, 2.0f, 5.8f);
		// Правый наклонный кристалл
		addAmethystShard(sr, er, "right", 1.5f, 3.2f, -0.2f, -0.08f, -0.25f, 0.54f, 2.0f, 5.6f);
		// Передний/задний малые кристаллы для настоящего 3D-объёма со всех сторон
		addAmethystShard(sr, er, "front", 0.3f, 3.3f, -1.0f, -0.52f, 0.15f, 0.18f, 1.6f, 4.2f);
		addAmethystShard(sr, er, "back", -0.4f, 3.3f, 1.1f, 0.50f, -0.15f, -0.18f, 1.6f, 4.2f);

		return buildRig(solid, em, new Palette(0xFFC98BFF, 0xFFF0D4FF), null);
	}

	private static void addAmethystShard(PartDefinition solidRoot, PartDefinition emRoot,
			String name, float ox, float oy, float oz, float rx, float ry, float rz, float w, float h) {
		PartPose pose = PartPose.offsetAndRotation(ox, oy, oz, rx, ry, rz);
		float hw = w * 0.5f;
		float tipH = Math.min(2.0f, h * 0.32f);
		float bodyH = h - tipH;
		float tipW = w * 0.68f;
		float htw = tipW * 0.5f;

		solidRoot.addOrReplaceChild(name, CubeListBuilder.create()
				.texOffs(U_AMETHYST, V_AMETHYST).addBox(-hw, -bodyH, -hw, w, bodyH, w)
				.texOffs(U_AMETHYST_TIP, V_AMETHYST_TIP).addBox(-htw, -h, -htw, tipW, tipH, tipW),
				pose);
		emRoot.addOrReplaceChild(name + "_tip", CubeListBuilder.create()
				.texOffs(U_AMETHYST_TIP, V_AMETHYST_TIP).addBox(-htw, -h, -htw, tipW, tipH, tipW, GLOW_PUSH),
				pose);
	}

	// =====================================================================
	// 4. TIER_80 — Живой анимированный огонёк (каплевидное пламя + танцующие языки + угольки)
	// =====================================================================

	private static BadgeRig buildTier80() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		// Стройная каплевидная основа огня (плавное узкое донышко, гранёный корпус, сужение кверху)
		CubeListBuilder baseFlame = CubeListBuilder.create()
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.85f, 2.05f, -0.85f, 1.70f, 0.70f, 1.70f)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.50f, 0.45f, -1.05f, 3.00f, 1.65f, 2.10f)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.05f, 0.45f, -1.50f, 2.10f, 1.65f, 3.00f)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.12f, -1.25f, -1.12f, 2.24f, 1.75f, 2.24f);
		sr.addOrReplaceChild("base_flame", baseFlame, PartPose.ZERO);

		CubeListBuilder baseFlameGlow = CubeListBuilder.create()
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.85f, 2.05f, -0.85f, 1.70f, 0.70f, 1.70f, GLOW_PUSH)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.50f, 0.45f, -1.05f, 3.00f, 1.65f, 2.10f, GLOW_PUSH)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.05f, 0.45f, -1.50f, 2.10f, 1.65f, 3.00f, GLOW_PUSH)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-1.12f, -1.25f, -1.12f, 2.24f, 1.75f, 2.24f, GLOW_PUSH);
		er.addOrReplaceChild("base_flame", baseFlameGlow, PartPose.ZERO);

		// Раскалённое вертикальное бело-жёлтое сердце огня (каплевидное, без «бочкового» пояса)
		PartPose heartPose = PartPose.offset(0.0f, 0.75f, 0.0f);
		sr.addOrReplaceChild("flame_heart", CubeListBuilder.create()
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.88f, -1.15f, -1.26f, 1.76f, 2.00f, 2.52f)
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-1.26f, -1.15f, -0.88f, 2.52f, 2.00f, 1.76f)
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.76f, -2.65f, -0.76f, 1.52f, 1.60f, 1.52f),
				heartPose);
		er.addOrReplaceChild("flame_heart", CubeListBuilder.create()
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.88f, -1.15f, -1.26f, 1.76f, 2.00f, 2.52f, GLOW_PUSH)
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-1.26f, -1.15f, -0.88f, 2.52f, 2.00f, 1.76f, GLOW_PUSH)
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.76f, -2.65f, -0.76f, 1.52f, 1.60f, 1.52f, GLOW_PUSH),
				heartPose);

		// Высокий острый 3-ступенчатый язык пламени (тянется вверх и изящно колышется)
		PartPose spirePose = PartPose.offset(0.0f, -1.15f, 0.0f);
		sr.addOrReplaceChild("spire_tip", CubeListBuilder.create()
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.82f, -1.50f, -0.82f, 1.64f, 1.60f, 1.64f)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.56f, -3.05f, -0.56f, 1.12f, 1.65f, 1.12f)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.32f, -4.45f, -0.32f, 0.64f, 1.50f, 0.64f),
				spirePose);
		er.addOrReplaceChild("spire_tip", CubeListBuilder.create()
				.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.82f, -1.50f, -0.82f, 1.64f, 1.60f, 1.64f, GLOW_PUSH)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.56f, -3.05f, -0.56f, 1.12f, 1.65f, 1.12f, GLOW_PUSH)
				.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.32f, -4.45f, -0.32f, 0.64f, 1.50f, 0.64f, GLOW_PUSH),
				spirePose);

		// 4 внешних языка пламени: плотно сливаются с каплей у основания и остро сходятся кверху
		float[] tongueAngles = {(float) (Math.PI * 0.25), (float) (Math.PI * 0.75),
				(float) (Math.PI * 1.25), (float) (Math.PI * 1.75)};
		float[] tongueRadii = {1.26f, 1.18f, 1.26f, 1.18f};
		for (int i = 0; i < 4; i++) {
			float ang = tongueAngles[i];
			float tx = Mth.cos(ang) * tongueRadii[i];
			float tz = Mth.sin(ang) * tongueRadii[i];
			PartPose tPose = PartPose.offsetAndRotation(tx, 1.05f, tz, 0.0f, -ang, 0.0f);
			sr.addOrReplaceChild("tongue_" + i, CubeListBuilder.create()
					.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.52f, -1.55f, -0.52f, 1.04f, 1.65f, 1.04f)
					.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.40f, -3.15f, -0.40f, 0.80f, 1.70f, 0.80f)
					.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.24f, -4.25f, -0.24f, 0.48f, 1.20f, 0.48f),
					tPose);
			er.addOrReplaceChild("tongue_" + i, CubeListBuilder.create()
					.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.52f, -1.55f, -0.52f, 1.04f, 1.65f, 1.04f, GLOW_PUSH)
					.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.40f, -3.15f, -0.40f, 0.80f, 1.70f, 0.80f, GLOW_PUSH)
					.texOffs(U_BLAZE_FIRE, V_BLAZE_FIRE).addBox(-0.24f, -4.25f, -0.24f, 0.48f, 1.20f, 0.48f, GLOW_PUSH),
					tPose);
		}

		// 3 раскалённых уголька, спирально взлетающих вверх из пламени
		for (int i = 0; i < 3; i++) {
			sr.addOrReplaceChild("ember_" + i, CubeListBuilder.create()
					.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.34f, -0.34f, -0.34f, 0.68f, 0.68f, 0.68f),
					PartPose.ZERO);
			er.addOrReplaceChild("ember_" + i, CubeListBuilder.create()
					.texOffs(U_BLAZE_CORE, V_BLAZE_CORE).addBox(-0.34f, -0.34f, -0.34f, 0.68f, 0.68f, 0.68f, GLOW_PUSH),
					PartPose.ZERO);
		}

		RigAnimator animator = (root, emRoot, timeTicks, animate) -> {
			// 1. Живое дыхание всей капли и раскалённого сердца
			float pulse = BadgeVfxMath.flamePulseScale(timeTicks, animate);
			float baseBreathXZ = animate ? (0.95f + 0.06f * Mth.sin(timeTicks * 0.24f)) : 1.0f;
			float baseBreathY = animate ? (1.0f + 0.07f * Mth.cos(timeTicks * 0.31f)) : 1.0f;
			for (ModelPart p : new ModelPart[]{root.getChild("base_flame"), emRoot.getChild("base_flame")}) {
				p.xScale = baseBreathXZ;
				p.yScale = baseBreathY;
				p.zScale = baseBreathXZ;
			}
			float heartY = 0.75f + (animate ? Mth.sin(timeTicks * 0.27f) * 0.18f : 0.0f);
			for (ModelPart p : new ModelPart[]{root.getChild("flame_heart"), emRoot.getChild("flame_heart")}) {
				p.xScale = pulse;
				p.yScale = pulse * (animate ? (1.0f + 0.10f * Mth.cos(timeTicks * 0.39f)) : 1.0f);
				p.zScale = pulse;
				p.y = heartY;
			}

			// 2. Живой колышущийся острый пик огня
			float spireScaleY = BadgeVfxMath.flameTongueScaleY(timeTicks, 0, animate);
			float spirePitch = BadgeVfxMath.flameTongueSwayRad(timeTicks, 0, animate);
			float spireRoll = BadgeVfxMath.flameTongueSwayRad(timeTicks, 2, animate);
			for (ModelPart p : new ModelPart[]{root.getChild("spire_tip"), emRoot.getChild("spire_tip")}) {
				p.yScale = spireScaleY;
				p.xRot = spirePitch;
				p.zRot = spireRoll;
			}

			// 3. 4 внешних языка пламени — загибаются ВНУТРЬ (-zRot), формируя острую живую каплю огня
			for (int i = 0; i < 4; i++) {
				float sy = BadgeVfxMath.flameTongueScaleY(timeTicks, i, animate);
				float sway = BadgeVfxMath.flameTongueSwayRad(timeTicks, i, animate);
				float yJitter = animate ? -0.35f * (sy - 1.0f) : 0.0f;
				String name = "tongue_" + i;
				for (ModelPart p : new ModelPart[]{root.getChild(name), emRoot.getChild(name)}) {
					p.yScale = sy;
					p.xScale = 0.90f + 0.12f * (1.25f - sy);
					p.zScale = p.xScale;
					p.y = 1.05f + yJitter;
					p.zRot = -0.25f + sway * 0.90f;
					p.xRot = sway * 0.45f;
				}
			}

			// 4. 3 взлетающих по спирали уголька (плавно появляются и тают сверху)
			for (int i = 0; i < 3; i++) {
				float life = BadgeVfxMath.flameEmberPhase(timeTicks, i, 3, animate);
				float sc = BadgeVfxMath.sparkleScale(life);
				float spiral = (float) (i * Math.PI * 2.0 / 3.0) + (animate ? timeTicks * 0.09f : 0.4f) + life * 2.1f;
				float rad = 1.65f + 0.95f * life;
				float ex = Mth.cos(spiral) * rad;
				float ez = Mth.sin(spiral) * rad;
				float ey = 1.0f + (-6.6f - 1.0f) * life;
				String name = "ember_" + i;
				for (ModelPart p : new ModelPart[]{root.getChild(name), emRoot.getChild(name)}) {
					p.visible = sc > 0.04f;
					p.x = ex;
					p.y = ey;
					p.z = ez;
					p.xScale = sc;
					p.yScale = sc;
					p.zScale = sc;
					p.xRot = 0.785f + life * 2.4f;
					p.yRot = spiral;
				}
			}
		};
		return buildRig(solid, em, new Palette(0xFFFF8C2A, 0xFFFFE46B), animator, true);
	}

	// =====================================================================
	// 5. TIER_100 — Корона Мастера (золотая корона + оправы + самоцветы + нимб)
	// =====================================================================

	private static BadgeRig buildTier100() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		CubeListBuilder crown = CubeListBuilder.create()
				// Чуть утопленный двухступенчатый бордовый бархатный купол внутри (без свечения)
				.texOffs(U_RUBY, V_RUBY).addBox(-2.85f, 0.25f, -2.85f, 5.7f, 2.15f, 5.7f)
				.texOffs(U_RUBY, V_RUBY).addBox(-2.20f, -0.25f, -2.20f, 4.4f, 0.55f, 4.4f)
				// Выступающий нижний золотой кант (4 стенки)
				.texOffs(U_GOLD, V_GOLD).addBox(-4.05f, 2.45f, -4.05f, 8.1f, 0.75f, 1.35f)
				.texOffs(U_GOLD, V_GOLD).addBox(-4.05f, 2.45f, 2.70f, 8.1f, 0.75f, 1.35f)
				.texOffs(U_GOLD, V_GOLD).addBox(-4.05f, 2.45f, -2.70f, 1.35f, 0.75f, 5.4f)
				.texOffs(U_GOLD, V_GOLD).addBox(2.70f, 2.45f, -2.70f, 1.35f, 0.75f, 5.4f)
				// Основной нижний обод (4 стенки)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, 1.25f, -3.8f, 7.6f, 1.20f, 1.1f)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, 1.25f, 2.7f, 7.6f, 1.20f, 1.1f)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, 1.25f, -2.7f, 1.1f, 1.20f, 5.4f)
				.texOffs(U_GOLD, V_GOLD).addBox(2.7f, 1.25f, -2.7f, 1.1f, 1.20f, 5.4f)
				// Средний зубчатый пояс (4 стенки)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, -0.45f, -3.8f, 7.6f, 1.70f, 1.0f)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, -0.45f, 2.8f, 7.6f, 1.70f, 1.0f)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.8f, -0.45f, -2.8f, 1.0f, 1.70f, 5.6f)
				.texOffs(U_GOLD, V_GOLD).addBox(2.8f, -0.45f, -2.8f, 1.0f, 1.70f, 5.6f)
				// 4 выразительных ступенчатых угловых зубца + золотые навершия
				.texOffs(U_GOLD, V_GOLD).addBox(-3.85f, -2.35f, -3.85f, 1.45f, 1.90f, 1.45f)
				.texOffs(U_GOLD, V_GOLD).addBox(2.40f, -2.35f, -3.85f, 1.45f, 1.90f, 1.45f)
				.texOffs(U_GOLD, V_GOLD).addBox(-3.85f, -2.35f, 2.40f, 1.45f, 1.90f, 1.45f)
				.texOffs(U_GOLD, V_GOLD).addBox(2.40f, -2.35f, 2.40f, 1.45f, 1.90f, 1.45f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.55f, -2.95f, -3.55f, 0.90f, 0.60f, 0.90f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(2.65f, -2.95f, -3.55f, 0.90f, 0.60f, 0.90f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.55f, -2.95f, 2.65f, 0.90f, 0.60f, 0.90f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(2.65f, -2.95f, 2.65f, 0.90f, 0.60f, 0.90f)
				// 4 высоких ступенчатых центральных шпиля (спереди, сзади, слева, справа)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.90f, -2.60f, -3.85f, 1.80f, 2.15f, 1.05f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.90f, -2.60f, 2.80f, 1.80f, 2.15f, 1.05f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.85f, -2.60f, -0.90f, 1.05f, 2.15f, 1.80f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(2.80f, -2.60f, -0.90f, 1.05f, 2.15f, 1.80f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.50f, -3.45f, -3.82f, 1.00f, 0.85f, 1.00f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.50f, -3.45f, 2.82f, 1.00f, 0.85f, 1.00f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.82f, -3.45f, -0.50f, 1.00f, 0.85f, 1.00f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(2.82f, -3.45f, -0.50f, 1.00f, 0.85f, 1.00f)
				// Выступающие золотые оправы (extrude +0.38px от стенки) под главные самоцветы
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-1.25f, -0.15f, -4.18f, 2.50f, 2.30f, 0.48f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-1.25f, -0.15f, 3.70f, 2.50f, 2.30f, 0.48f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-4.18f, -0.05f, -1.15f, 0.48f, 2.10f, 2.30f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(3.70f, -0.05f, -1.15f, 0.48f, 2.10f, 2.30f)
				// Выдвинутые наружу рубины (перед/зад, +0.75px от стенки) и насыщенные изумруды (бока + боковые вставки)
				.texOffs(U_RUBY, V_RUBY).addBox(-0.85f, 0.25f, -4.55f, 1.70f, 1.50f, 0.50f)
				.texOffs(U_RUBY, V_RUBY).addBox(-0.85f, 0.25f, 4.05f, 1.70f, 1.50f, 0.50f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(-4.52f, 0.35f, -0.75f, 0.48f, 1.30f, 1.50f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(4.04f, 0.35f, -0.75f, 0.48f, 1.30f, 1.50f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(-2.90f, 0.50f, -4.28f, 0.85f, 0.95f, 0.52f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(2.05f, 0.50f, -4.28f, 0.85f, 0.95f, 0.52f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(-2.90f, 0.50f, 3.76f, 0.85f, 0.95f, 0.52f)
				.texOffs(U_EMERALD, V_EMERALD).addBox(2.05f, 0.50f, 3.76f, 0.85f, 0.95f, 0.52f);
		sr.addOrReplaceChild("crown", crown, PartPose.ZERO);

		// Светящиеся самоцветы на короне (ровно поверх выдвинутой геометрии через GLOW_PUSH)
		er.addOrReplaceChild("gems", CubeListBuilder.create()
				.texOffs(U_RUBY, V_RUBY).addBox(-0.85f, 0.25f, -4.55f, 1.70f, 1.50f, 0.50f, GLOW_PUSH)
				.texOffs(U_RUBY, V_RUBY).addBox(-0.85f, 0.25f, 4.05f, 1.70f, 1.50f, 0.50f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-4.52f, 0.35f, -0.75f, 0.48f, 1.30f, 1.50f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(4.04f, 0.35f, -0.75f, 0.48f, 1.30f, 1.50f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-2.90f, 0.50f, -4.28f, 0.85f, 0.95f, 0.52f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(2.05f, 0.50f, -4.28f, 0.85f, 0.95f, 0.52f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-2.90f, 0.50f, 3.76f, 0.85f, 0.95f, 0.52f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(2.05f, 0.50f, 3.76f, 0.85f, 0.95f, 0.52f, GLOW_PUSH),
				PartPose.ZERO);

		// Парящий золотой нимб прямо над шпилями короны
		PartDefinition solidHalo = sr.addOrReplaceChild("crown_halo", CubeListBuilder.create(), PartPose.offset(0f, -5.05f, 0f));
		PartDefinition emHalo = er.addOrReplaceChild("crown_halo", CubeListBuilder.create(), PartPose.offset(0f, -5.05f, 0f));
		for (int i = 0; i < 8; i++) {
			float a = (float) (i * Math.PI / 4.0);
			float dy = BadgeVfxMath.haloSegmentHalfHeightStagger(i);
			PartPose segPose = PartPose.offsetAndRotation(Mth.cos(a) * 2.85f, 0f, Mth.sin(a) * 2.85f, 0f, -a, 0f);
			solidHalo.addOrReplaceChild("h_" + i, CubeListBuilder.create()
					.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.45f, -0.4f - dy, -1.15f, 0.9f, 0.8f + dy * 2.0f, 2.3f),
					segPose);
			emHalo.addOrReplaceChild("h_" + i, CubeListBuilder.create()
					.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.45f, -0.4f - dy, -1.15f, 0.9f, 0.8f + dy * 2.0f, 2.3f, GLOW_PUSH),
					segPose);
		}

		RigAnimator animator = (root, emRoot, timeTicks, animate) -> {
			float bob = animate ? Mth.sin(timeTicks * 0.14f) * 0.35f : 0f;
			float yaw = animate ? -timeTicks * 0.05f : 0f;
			ModelPart sh = root.getChild("crown_halo");
			ModelPart eh = emRoot.getChild("crown_halo");
			sh.y = -5.05f + bob;
			sh.yRot = yaw;
			eh.y = -5.05f + bob;
			eh.yRot = yaw;
		};
		return buildRig(solid, em, new Palette(0xFFFFCE4A, 0xFFFFF2B8), animator);
	}

	// =====================================================================
	// 6. HEARTKEEPER — Хранитель сердец (многослойное сердце + объёмные крылья)
	// =====================================================================

	private static BadgeRig buildHeartkeeper() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		// Многослойный ступенчатый 3D-силуэт сердца с выраженной глубиной по Z (компактный в ±5.8px с крыльями)
		sr.addOrReplaceChild("heart", CubeListBuilder.create()
				// Внешний контур сердца (базовый слой)
				.texOffs(U_HEART, V_HEART).addBox(-2.85f, -3.25f, -1.25f, 2.35f, 1.65f, 2.50f)
				.texOffs(U_HEART, V_HEART).addBox(0.50f, -3.25f, -1.25f, 2.35f, 1.65f, 2.50f)
				.texOffs(U_HEART, V_HEART).addBox(-3.20f, -1.85f, -1.35f, 6.40f, 2.35f, 2.70f)
				.texOffs(U_HEART, V_HEART).addBox(-2.40f, 0.50f, -1.20f, 4.80f, 1.35f, 2.40f)
				.texOffs(U_HEART, V_HEART).addBox(-1.55f, 1.85f, -0.95f, 3.10f, 1.15f, 1.90f)
				.texOffs(U_HEART, V_HEART).addBox(-0.75f, 3.00f, -0.70f, 1.50f, 0.95f, 1.40f)
				// Средний гранёный рельеф (+0.50px спереди и сзади)
				.texOffs(U_HEART, V_HEART).addBox(-2.25f, -2.65f, -1.75f, 1.70f, 1.20f, 3.50f)
				.texOffs(U_HEART, V_HEART).addBox(0.55f, -2.65f, -1.75f, 1.70f, 1.20f, 3.50f)
				.texOffs(U_HEART, V_HEART).addBox(-2.25f, -1.45f, -1.85f, 4.50f, 2.30f, 3.70f)
				.texOffs(U_HEART, V_HEART).addBox(-1.35f, 0.85f, -1.55f, 2.70f, 1.10f, 3.10f)
				// Выпуклая центральная грань и верхне-левый кристальный блик (+0.80px от базового слоя)
				.texOffs(U_HEART, V_HEART).addBox(-1.30f, -1.00f, -2.15f, 2.60f, 1.65f, 4.30f)
				.texOffs(U_HEART, V_HEART).addBox(-1.95f, -2.20f, -2.05f, 1.30f, 1.20f, 4.10f),
				PartPose.ZERO);

		// Симметричное тёплое свечение центральной грани и обеих верхних долей сердца ночью
		er.addOrReplaceChild("heart_glow", CubeListBuilder.create()
				.texOffs(U_HEART, V_HEART).addBox(-2.25f, -2.65f, -1.75f, 1.70f, 1.20f, 3.50f, GLOW_PUSH)
				.texOffs(U_HEART, V_HEART).addBox(0.55f, -2.65f, -1.75f, 1.70f, 1.20f, 3.50f, GLOW_PUSH)
				.texOffs(U_HEART, V_HEART).addBox(-1.30f, -1.00f, -2.15f, 2.60f, 1.65f, 4.30f, GLOW_PUSH),
				PartPose.ZERO);

		// Многослойные Z-ступенчатые золотые крылья (шарнир ±2.75px, кончики ровно ±5.80px — без клиппинга)
		CubeListBuilder leftFeather = CubeListBuilder.create()
				// Плечевая накладка (передний объёмный слой)
				.texOffs(U_GOLD, V_GOLD).addBox(-1.60f, -0.75f, -0.60f, 1.75f, 1.20f, 1.10f)
				// Верхние маховые перья (светлое золото, средний слой Z)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-2.55f, -1.65f, -0.42f, 2.05f, 1.05f, 0.82f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.05f, -2.45f, -0.32f, 1.65f, 0.95f, 0.64f)
				// Вторичные и нижние перья (уведены чуть назад по +Z для слоистого силуэта)
				.texOffs(U_GOLD, V_GOLD).addBox(-2.50f, -0.40f, -0.18f, 1.95f, 0.95f, 0.72f)
				.texOffs(U_GOLD, V_GOLD).addBox(-2.05f, 0.50f, -0.05f, 1.65f, 0.85f, 0.68f);
		CubeListBuilder rightFeather = CubeListBuilder.create()
				.texOffs(U_GOLD, V_GOLD).addBox(-0.15f, -0.75f, -0.60f, 1.75f, 1.20f, 1.10f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(0.50f, -1.65f, -0.42f, 2.05f, 1.05f, 0.82f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(1.40f, -2.45f, -0.32f, 1.65f, 0.95f, 0.64f)
				.texOffs(U_GOLD, V_GOLD).addBox(0.55f, -0.40f, -0.18f, 1.95f, 0.95f, 0.72f)
				.texOffs(U_GOLD, V_GOLD).addBox(0.40f, 0.50f, -0.05f, 1.65f, 0.85f, 0.68f);

		sr.addOrReplaceChild("left_wing", leftFeather, PartPose.offset(-2.75f, -0.70f, 0.15f));
		sr.addOrReplaceChild("right_wing", rightFeather, PartPose.offset(2.75f, -0.70f, 0.15f));

		er.addOrReplaceChild("left_wing_tip", CubeListBuilder.create()
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-3.05f, -2.45f, -0.32f, 1.65f, 0.95f, 0.64f, GLOW_PUSH),
				PartPose.offset(-2.75f, -0.70f, 0.15f));
		er.addOrReplaceChild("right_wing_tip", CubeListBuilder.create()
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(1.40f, -2.45f, -0.32f, 1.65f, 0.95f, 0.64f, GLOW_PUSH),
				PartPose.offset(2.75f, -0.70f, 0.15f));

		RigAnimator animator = (root, emRoot, timeTicks, animate) -> {
			float flap = animate ? Mth.sin(timeTicks * 0.22f) * 0.30f : 0.14f;
			ModelPart lw = root.getChild("left_wing");
			ModelPart rw = root.getChild("right_wing");
			ModelPart elw = emRoot.getChild("left_wing_tip");
			ModelPart erw = emRoot.getChild("right_wing_tip");
			lw.yRot = flap;
			rw.yRot = -flap;
			elw.yRot = flap;
			erw.yRot = -flap;
		};
		return buildRig(solid, em, new Palette(0xFFFF7CA8, 0xFFFFE09A), animator);
	}

	// =====================================================================
	// 7. DRAGON_SLAYER — Победитель Энда (миниатюрная 3D-голова Дракона Края)
	// =====================================================================

	private static BadgeRig buildDragonSlayer() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		sr.addOrReplaceChild("head", CubeListBuilder.create()
				// Череп
				.texOffs(U_DRAGON_DARK, V_DRAGON_DARK).addBox(-2.8f, -2.4f, -1.6f, 5.6f, 5.0f, 5.2f)
				// Верхняя часть морды (выступает вперёд по -Z)
				.texOffs(U_DRAGON_DARK, V_DRAGON_DARK).addBox(-1.9f, -0.9f, -5.0f, 3.8f, 2.1f, 3.6f)
				// Ноздри на кончике морды
				.texOffs(U_DRAGON_SLATE, V_DRAGON_SLATE).addBox(-1.5f, -1.45f, -4.5f, 0.9f, 0.7f, 1.1f)
				.texOffs(U_DRAGON_SLATE, V_DRAGON_SLATE).addBox(0.6f, -1.45f, -4.5f, 0.9f, 0.7f, 1.1f)
				// Рога / уши дракона сверху
				.texOffs(U_DRAGON_SLATE, V_DRAGON_SLATE).addBox(-2.2f, -4.0f, 0.6f, 1.1f, 1.8f, 2.0f)
				.texOffs(U_DRAGON_SLATE, V_DRAGON_SLATE).addBox(1.1f, -4.0f, 0.6f, 1.1f, 1.8f, 2.0f)
				// Неоновые глаза дракона
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(-2.45f, -0.8f, -1.85f, 1.5f, 0.9f, 0.5f)
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(0.95f, -0.8f, -1.85f, 1.5f, 0.9f, 0.5f),
				PartPose.ZERO);

		// Шарнирная нижняя челюсть (слегка дышит)
		sr.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(U_DRAGON_DARK, V_DRAGON_DARK).addBox(-1.8f, 0f, -3.4f, 3.6f, 1.1f, 3.6f)
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(-1.0f, -0.15f, -2.5f, 2.0f, 0.35f, 1.8f),
				PartPose.offset(0f, 1.4f, -1.4f));

		er.addOrReplaceChild("eyes", CubeListBuilder.create()
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(-2.45f, -0.8f, -1.85f, 1.5f, 0.9f, 0.5f, GLOW_PUSH)
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(0.95f, -0.8f, -1.85f, 1.5f, 0.9f, 0.5f, GLOW_PUSH),
				PartPose.ZERO);
		er.addOrReplaceChild("jaw_glow", CubeListBuilder.create()
				.texOffs(U_DRAGON_EYE, V_DRAGON_EYE).addBox(-1.0f, -0.15f, -2.5f, 2.0f, 0.35f, 1.8f, GLOW_PUSH),
				PartPose.offset(0f, 1.4f, -1.4f));

		RigAnimator animator = (root, emRoot, timeTicks, animate) -> {
			float jawPitch = animate ? (0.14f + 0.08f * Mth.sin(timeTicks * 0.13f)) : 0.16f;
			root.getChild("jaw").xRot = jawPitch;
			emRoot.getChild("jaw_glow").xRot = jawPitch;
		};
		return buildRig(solid, em, new Palette(0xFFE864FF, 0xFF9B3CE8), animator);
	}

	// =====================================================================
	// 8. CHEATED_DEATH — Обманувший смерть (многослойный 3D-тотем бессмертия)
	// =====================================================================

	private static BadgeRig buildCheatedDeath() {
		MeshDefinition solid = new MeshDefinition();
		PartDefinition sr = solid.getRoot();
		MeshDefinition em = new MeshDefinition();
		PartDefinition er = em.getRoot();

		sr.addOrReplaceChild("totem", CubeListBuilder.create()
				// Голова тотема + выступающий золотой обод лба и скулы
				.texOffs(U_GOLD, V_GOLD).addBox(-2.0f, -4.2f, -1.5f, 4.0f, 3.6f, 3.0f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-2.35f, -4.55f, -2.00f, 4.70f, 0.95f, 4.00f)
				.texOffs(U_GOLD, V_GOLD).addBox(-2.25f, -3.50f, -1.25f, 4.50f, 2.30f, 2.50f)
				// Выдвинутый объёмный нос и золотые оправы глаз
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-0.60f, -2.15f, -2.25f, 1.20f, 1.70f, 0.95f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-1.80f, -2.95f, -1.78f, 1.45f, 1.40f, 0.40f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(0.35f, -2.95f, -1.78f, 1.45f, 1.40f, 0.40f)
				// Торс, рельефная грудная пластина и ступенчатое основание
				.texOffs(U_GOLD, V_GOLD).addBox(-1.75f, -0.60f, -1.35f, 3.50f, 3.15f, 2.70f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-1.15f, 1.35f, -1.70f, 2.30f, 1.05f, 3.40f)
				.texOffs(U_GOLD, V_GOLD).addBox(-1.30f, 2.55f, -1.15f, 2.60f, 1.30f, 2.30f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-1.50f, 3.85f, -1.30f, 3.00f, 0.65f, 2.60f)
				// Рельефные скрещённые руки на груди (extrude +0.75px вперёд)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-2.25f, 0.05f, -2.10f, 4.50f, 1.25f, 1.15f)
				.texOffs(U_GOLD, V_GOLD).addBox(-1.60f, -0.15f, -2.28f, 3.20f, 0.70f, 0.50f)
				// Многослойные Z-ступенчатые крылья по бокам (внутри ±5.45px) + изумрудные прожилки
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-4.25f, -1.15f, -0.65f, 2.55f, 1.35f, 1.30f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(-5.40f, -2.10f, -0.45f, 1.95f, 1.10f, 0.90f)
				.texOffs(U_GOLD, V_GOLD).addBox(-4.45f, 0.05f, -0.20f, 2.70f, 0.95f, 1.05f)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-4.05f, -0.75f, -0.82f, 1.55f, 0.55f, 1.64f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(1.70f, -1.15f, -0.65f, 2.55f, 1.35f, 1.30f)
				.texOffs(U_GOLD_BRIGHT, V_GOLD_BRIGHT).addBox(3.45f, -2.10f, -0.45f, 1.95f, 1.10f, 0.90f)
				.texOffs(U_GOLD, V_GOLD).addBox(1.75f, 0.05f, -0.20f, 2.70f, 0.95f, 1.05f)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(2.50f, -0.75f, -0.82f, 1.55f, 0.55f, 1.64f)
				// Выдвинутые изумрудные глаза тотема (extrude +0.60px от лица)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-1.55f, -2.75f, -2.10f, 0.95f, 1.00f, 0.45f)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(0.60f, -2.75f, -2.10f, 0.95f, 1.00f, 0.45f),
				PartPose.ZERO);

		er.addOrReplaceChild("eyes", CubeListBuilder.create()
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-1.55f, -2.75f, -2.10f, 0.95f, 1.00f, 0.45f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(0.60f, -2.75f, -2.10f, 0.95f, 1.00f, 0.45f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(-4.05f, -0.75f, -0.82f, 1.55f, 0.55f, 1.64f, GLOW_PUSH)
				.texOffs(U_EMERALD_GLEAM, V_EMERALD_GLEAM).addBox(2.50f, -0.75f, -0.82f, 1.55f, 0.55f, 1.64f, GLOW_PUSH),
				PartPose.ZERO);

		return buildRig(solid, em, new Palette(0xFFFFE27A, 0xFF4DF08C), null);
	}

	// =====================================================================
	// Общие белые примитивы эффектов (тонируются палитрой каждого бейджа)
	// =====================================================================

	private static ModelPart buildSparkleCube() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("cube", CubeListBuilder.create()
				.texOffs(U_WHITE, V_WHITE).addBox(-0.55f, -0.55f, -0.55f, 1.1f, 1.1f, 1.1f),
				PartPose.ZERO);
		return bake(mesh);
	}

	private static ModelPart buildHaloRing() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// 8 утолщённых воксельных сегментов по окружности радиуса 7.6px (плотно стыкуются и читаются на облаках,
		// микро-разнос по Y на чётных/нечётных сегментах исключает компланарный z-fighting на стыках).
		for (int i = 0; i < 8; i++) {
			float angle = (float) (i * Math.PI / 4.0);
			float r = 7.6f;
			float dy = BadgeVfxMath.haloSegmentHalfHeightStagger(i);
			PartPose seg = PartPose.offsetAndRotation(Mth.cos(angle) * r, 0f, Mth.sin(angle) * r, 0f, -angle, 0f);
			root.addOrReplaceChild("seg_" + i, CubeListBuilder.create()
					.texOffs(U_WHITE, V_WHITE).addBox(-0.725f, -0.675f - dy, -3.05f, 1.45f, 1.35f + dy * 2.0f, 6.1f),
					seg);
		}
		return bake(mesh);
	}

	private static ModelPart buildOrbitRune() {
		MeshDefinition mesh = new MeshDefinition();
		// Миниатюрный 3D-ромб/кристалл для эффекта ORBIT_RUNES
		mesh.getRoot().addOrReplaceChild("rune", CubeListBuilder.create()
				.texOffs(U_WHITE, V_WHITE).addBox(-0.9f, -0.9f, -0.9f, 1.8f, 1.8f, 1.8f)
				.texOffs(U_WHITE, V_WHITE).addBox(-0.5f, -1.6f, -0.5f, 1.0f, 3.2f, 1.0f),
				PartPose.ZERO);
		return bake(mesh);
	}
}
