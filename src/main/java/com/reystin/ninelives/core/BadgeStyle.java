package com.reystin.ninelives.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Персональный стиль 3D-бейджа игрока: положение вокруг/над скином, эффект
 * окружения, высота, масштаб, скорость вращения и свечение в темноте.
 * Сохраняется в {@link PlayerData} и синхронизируется всем клиентам с модом.
 */
public record BadgeStyle(
		Position position,
		Effect effect,
		float heightOffset,
		float scale,
		float spinSpeed,
		boolean glow
) {
	public static final float MIN_HEIGHT = -0.30f;
	public static final float MAX_HEIGHT = 0.60f;
	public static final float MIN_SCALE = 0.60f;
	public static final float MAX_SCALE = 1.50f;
	public static final float MIN_SPIN = 0.0f;
	public static final float MAX_SPIN = 2.50f;

	public static final BadgeStyle DEFAULT = new BadgeStyle(
			Position.ABOVE_HEAD, Effect.SPARKLES, 0.0f, 1.0f, 1.0f, true);

	public BadgeStyle sanitized() {
		Position pos = position != null ? position : Position.ABOVE_HEAD;
		Effect fx = effect != null ? effect : Effect.SPARKLES;
		float h = clampFinite(heightOffset, 0.0f, MIN_HEIGHT, MAX_HEIGHT);
		float s = clampFinite(scale, 1.0f, MIN_SCALE, MAX_SCALE);
		float sp = clampFinite(spinSpeed, 1.0f, MIN_SPIN, MAX_SPIN);
		return new BadgeStyle(pos, fx, h, s, sp, glow);
	}

	/**
	 * На сколько блоков поднять ник игрока, чтобы он не перекрывался с 3D-бейджем.
	 */
	public double nametagLift() {
		BadgeStyle s = sanitized();
		return switch (s.position) {
			case ABOVE_HEAD -> Math.max(0.28, 0.52 * s.scale + Math.max(0.0, s.heightOffset));
			case ORBIT_HEAD -> s.heightOffset > 0.15f ? (s.heightOffset - 0.15) : 0.0;
			case SHOULDER_RIGHT, BACK_HALO -> 0.0;
		};
	}

	private static float clampFinite(float value, float fallback, float min, float max) {
		if (!Float.isFinite(value)) return fallback;
		return Math.max(min, Math.min(max, value));
	}

	public static final Codec<BadgeStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.optionalFieldOf("position", Position.ABOVE_HEAD.id)
					.forGetter(s -> s.position().id),
			Codec.STRING.optionalFieldOf("effect", Effect.SPARKLES.id)
					.forGetter(s -> s.effect().id),
			Codec.FLOAT.optionalFieldOf("height_offset", 0.0f)
					.forGetter(BadgeStyle::heightOffset),
			Codec.FLOAT.optionalFieldOf("scale", 1.0f)
					.forGetter(BadgeStyle::scale),
			Codec.FLOAT.optionalFieldOf("spin_speed", 1.0f)
					.forGetter(BadgeStyle::spinSpeed),
			Codec.BOOL.optionalFieldOf("glow", true)
					.forGetter(BadgeStyle::glow)
	).apply(instance, (posId, fxId, h, s, sp, g) ->
			new BadgeStyle(Position.byId(posId), Effect.byId(fxId), h, s, sp, g).sanitized()));

	public static final StreamCodec<RegistryFriendlyByteBuf, BadgeStyle> STREAM_CODEC =
			StreamCodec.of(BadgeStyle::encode, BadgeStyle::decode);

	private static void encode(RegistryFriendlyByteBuf buf, BadgeStyle raw) {
		BadgeStyle s = raw == null ? DEFAULT : raw.sanitized();
		ByteBufCodecs.VAR_INT.encode(buf, s.position().wireId);
		ByteBufCodecs.VAR_INT.encode(buf, s.effect().wireId);
		ByteBufCodecs.FLOAT.encode(buf, s.heightOffset());
		ByteBufCodecs.FLOAT.encode(buf, s.scale());
		ByteBufCodecs.FLOAT.encode(buf, s.spinSpeed());
		ByteBufCodecs.BOOL.encode(buf, s.glow());
	}

	private static BadgeStyle decode(RegistryFriendlyByteBuf buf) {
		Position pos = Position.byWireId(ByteBufCodecs.VAR_INT.decode(buf));
		Effect fx = Effect.byWireId(ByteBufCodecs.VAR_INT.decode(buf));
		float h = ByteBufCodecs.FLOAT.decode(buf);
		float s = ByteBufCodecs.FLOAT.decode(buf);
		float sp = ByteBufCodecs.FLOAT.decode(buf);
		boolean g = ByteBufCodecs.BOOL.decode(buf);
		return new BadgeStyle(pos, fx, h, s, sp, g).sanitized();
	}

	public enum Position {
		ABOVE_HEAD("above_head", 0),
		ORBIT_HEAD("orbit_head", 1),
		SHOULDER_RIGHT("shoulder_right", 2),
		BACK_HALO("back_halo", 3);

		public final String id;
		public final int wireId;

		Position(String id, int wireId) {
			this.id = id;
			this.wireId = wireId;
		}

		public String translationKey() {
			return "ninelives.badge_pos." + id;
		}

		public Position next() {
			Position[] vals = values();
			return vals[(ordinal() + 1) % vals.length];
		}

		public static Position byId(String id) {
			if (id == null || id.isEmpty()) return ABOVE_HEAD;
			for (Position p : values()) {
				if (p.id.equalsIgnoreCase(id)) return p;
			}
			return ABOVE_HEAD;
		}

		public static Position byWireId(int wireId) {
			for (Position p : values()) {
				if (p.wireId == wireId) return p;
			}
			return ABOVE_HEAD;
		}
	}

	public enum Effect {
		SPARKLES("sparkles", 0),
		HALO_RING("halo_ring", 1),
		ORBIT_RUNES("orbit_runes", 2),
		NONE("none", 3);

		public final String id;
		public final int wireId;

		Effect(String id, int wireId) {
			this.id = id;
			this.wireId = wireId;
		}

		public String translationKey() {
			return "ninelives.badge_fx." + id;
		}

		public Effect next() {
			Effect[] vals = values();
			return vals[(ordinal() + 1) % vals.length];
		}

		public static Effect byId(String id) {
			if (id == null || id.isEmpty()) return SPARKLES;
			for (Effect e : values()) {
				if (e.id.equalsIgnoreCase(id)) return e;
			}
			return SPARKLES;
		}

		public static Effect byWireId(int wireId) {
			for (Effect e : values()) {
				if (e.wireId == wireId) return e;
			}
			return SPARKLES;
		}
	}
}
