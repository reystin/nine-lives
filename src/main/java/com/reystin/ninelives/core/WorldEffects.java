package com.reystin.ninelives.core;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Серверные 3D-эффекты частиц в мире.
 * Отправляются стандартным {@link ServerLevel#sendParticles}, поэтому видны
 * всем игрокам поблизости — включая ванильных клиентов на серверной сборке.
 */
public final class WorldEffects {
	private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(0xFFD980, 1.15f);
	private static final DustParticleOptions GOLD_SMALL = new DustParticleOptions(0xFFD980, 0.85f);
	private static final DustParticleOptions CRIMSON_DUST = new DustParticleOptions(0xCC2238, 1.3f);
	private static final DustParticleOptions DARK_CRIMSON = new DustParticleOptions(0x6E1020, 1.5f);
	private static final DustParticleOptions SHIELD_DUST = new DustParticleOptions(0x7FE8FF, 0.75f);

	private WorldEffects() {
	}

	/** Получение жизни (достижение / хард / супер-челлендж): золотое кольцо и искры вверх. */
	public static void onLifeGained(ServerPlayer player, boolean bonus) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX();
		double y = player.getY() + 1.0;
		double z = player.getZ();

		int ringPoints = bonus ? 18 : 12;
		double radius = bonus ? 1.15 : 0.9;
		for (int i = 0; i < ringPoints; i++) {
			double angle = (Math.PI * 2.0 * i) / ringPoints;
			level.sendParticles(GOLD_DUST,
					x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius,
					1, 0.04, 0.15, 0.04, 0.01);
		}
		level.sendParticles(ParticleTypes.END_ROD, x, y + 0.2, z, bonus ? 14 : 8, 0.45, 0.55, 0.45, 0.05);
		if (bonus) {
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 0.3, z, 22, 0.4, 0.6, 0.4, 0.18);
		}
	}

	/** Потеря жизни при смерти: багровый всплеск и души вверх; при выбытии — усиленный вихрь. */
	public static void onLifeLost(ServerPlayer player, boolean eliminated) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX();
		double y = player.getY() + 0.9;
		double z = player.getZ();

		level.sendParticles(CRIMSON_DUST, x, y, z, eliminated ? 32 : 20, 0.55, 0.55, 0.55, 0.04);
		level.sendParticles(ParticleTypes.SOUL, x, y + 0.2, z, eliminated ? 14 : 6, 0.35, 0.4, 0.35, 0.04);
		if (eliminated) {
			level.sendParticles(DARK_CRIMSON, x, y, z, 24, 0.7, 0.7, 0.7, 0.03);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.3, z, 16, 0.5, 0.5, 0.5, 0.06);
		}
	}

	/** Возврат из наблюдателя в игру: золотая спираль и вспышка возрождения. */
	public static void onRevived(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX();
		double baseY = player.getY();
		double z = player.getZ();

		for (int i = 0; i < 20; i++) {
			double t = i / 20.0;
			double angle = t * Math.PI * 4.0;
			double r = 0.85 * (1.0 - t * 0.35);
			level.sendParticles(GOLD_DUST,
					x + Math.cos(angle) * r, baseY + t * 2.1, z + Math.sin(angle) * r,
					1, 0.02, 0.02, 0.02, 0.0);
		}
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, baseY + 1.0, z, 28, 0.4, 0.7, 0.4, 0.22);
		level.sendParticles(ParticleTypes.HEART, x, baseY + 1.6, z, 6, 0.4, 0.3, 0.4, 0.02);
	}

	/** Передача жизни: золотые сердца у обоих игроков и 3D-дуга частиц, если игроки рядом. */
	public static void onTransfer(ServerPlayer from, ServerPlayer to, int amount) {
		if (from.level() instanceof ServerLevel fromLevel) {
			fromLevel.sendParticles(GOLD_SMALL, from.getX(), from.getY() + 1.2, from.getZ(),
					10, 0.35, 0.4, 0.35, 0.02);
		}
		if (to.level() instanceof ServerLevel toLevel) {
			toLevel.sendParticles(ParticleTypes.HEART, to.getX(), to.getY() + 1.4, to.getZ(),
					Math.min(8, 3 + amount), 0.35, 0.3, 0.35, 0.02);
			toLevel.sendParticles(GOLD_DUST, to.getX(), to.getY() + 1.1, to.getZ(),
					14, 0.4, 0.45, 0.4, 0.03);
		}
		// Если игроки в одном измерении и на расстоянии <= 48 блоков — рисуем золотую параболическую дугу.
		if (from.level() == to.level() && from.level() instanceof ServerLevel level) {
			Vec3 a = from.position().add(0.0, 1.25, 0.0);
			Vec3 b = to.position().add(0.0, 1.25, 0.0);
			double dist = a.distanceTo(b);
			if (dist >= 1.0 && dist <= 48.0) {
				int steps = Math.max(10, Math.min(32, (int) (dist * 1.5)));
				double arcHeight = Math.min(4.5, 0.8 + dist * 0.14);
				for (int i = 1; i < steps; i++) {
					double t = i / (double) steps;
					double px = a.x + (b.x - a.x) * t;
					double pz = a.z + (b.z - a.z) * t;
					double py = a.y + (b.y - a.y) * t + Math.sin(t * Math.PI) * arcHeight;
					level.sendParticles(GOLD_SMALL, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
					if (i % 4 == 0) {
						level.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
		}
	}

	/** Лёгкая орбитальная аура защиты после возрождения (читаема для всех игроков вокруг). */
	public static void tickProtectionAura(ServerPlayer player, int serverTick) {
		if (serverTick % 6 != 0) return;
		if (player.isSpectator() || player.isInvisible()) return;
		if (!(player.level() instanceof ServerLevel level)) return;

		double angle = (serverTick * 0.22) % (Math.PI * 2.0);
		double r = 0.72;
		double x = player.getX();
		double y = player.getY() + 0.95;
		double z = player.getZ();

		level.sendParticles(SHIELD_DUST, x + Math.cos(angle) * r, y, z + Math.sin(angle) * r,
				1, 0.0, 0.02, 0.0, 0.0);
		level.sendParticles(SHIELD_DUST, x - Math.cos(angle) * r, y, z - Math.sin(angle) * r,
				1, 0.0, 0.02, 0.0, 0.0);
		if (serverTick % 18 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, x, y + 0.4, z, 1, 0.35, 0.2, 0.35, 0.01);
		}
	}

	/** Торжественный золотой салют при вехе 50% (1❤) или переходе в Мастер пол-сердца. */
	public static void onMilestone(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX();
		double y = player.getY() + 1.0;
		double z = player.getZ();
		for (int i = 0; i < 24; i++) {
			double angle = (Math.PI * 2.0 * i) / 24.0;
			level.sendParticles(GOLD_DUST, x + Math.cos(angle) * 1.25, y, z + Math.sin(angle) * 1.25,
					1, 0.05, 0.2, 0.05, 0.02);
		}
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 0.3, z, 32, 0.5, 0.7, 0.5, 0.25);
		level.sendParticles(ParticleTypes.HEART, x, y + 0.9, z, 6, 0.4, 0.3, 0.4, 0.02);
	}

	/** Вспышка «Эгиды Мастера» при поглощении удара. */
	public static void onAegisAbsorb(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX();
		double y = player.getY() + 1.0;
		double z = player.getZ();
		for (int i = 0; i < 16; i++) {
			double angle = (Math.PI * 2.0 * i) / 16.0;
			level.sendParticles(GOLD_DUST, x + Math.cos(angle) * 0.95, y, z + Math.sin(angle) * 0.95,
					1, 0.04, 0.1, 0.04, 0.03);
		}
		level.sendParticles(ParticleTypes.END_ROD, x, y + 0.2, z, 14, 0.45, 0.45, 0.45, 0.08);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 0.2, z, 12, 0.35, 0.4, 0.35, 0.15);
	}
}
