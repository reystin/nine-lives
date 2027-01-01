package com.reystin.ninelives.core;

import com.reystin.ninelives.NineLives;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Контроль максимума здоровья и пассивных атрибутов Мастера:
 * - {@link CompletionState#ACTIVE}: 1.0 HP (пол-сердца) до 50% достижений, 2.0 HP (1 целое сердце) с 50%;
 *   все модификаторы MAX_HEALTH (в т.ч. HEALTH_BOOST) снимаются; поглощение и тотемы работают как в ванили.
 * - {@link CompletionState#MASTER_HALF_HEART}: чистые 1.0 HP (пол-сердца) + +12% скорости бега и копания.
 * - {@link CompletionState#OPTED_OUT}: мод отключён — восстанавливаются ванильные 20.0 HP и снимаются бонусы Мастера.
 */
public final class HealthEnforcer {
	public static final Identifier MASTER_SPEED_ID =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "master_speed");
	public static final Identifier MASTER_MINING_ID =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "master_mining");
	private static final double MASTER_BONUS = 0.12;

	private HealthEnforcer() {
	}

	/** Целевой максимум здоровья игрока по его состоянию (20.0 при OPTED_OUT). */
	public static double targetMaxHealth(PlayerData data) {
		if (data == null) return 1.0;
		return switch (data.completion()) {
			case OPTED_OUT -> 20.0;
			case MASTER_HALF_HEART -> 1.0;
			case ACTIVE -> data.fullHeartUnlocked() ? 2.0 : 1.0;
		};
	}

	public static void enforce(ServerPlayer player) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		CompletionState state = data != null ? data.completion() : CompletionState.ACTIVE;

		if (state == CompletionState.OPTED_OUT) {
			removeMasterModifiers(player);
			AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
			if (maxHealth != null && (maxHealth.getBaseValue() == 1.0 || maxHealth.getBaseValue() == 2.0)) {
				maxHealth.setBaseValue(20.0);
			}
			return;
		}

		double cap = targetMaxHealth(data);
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			if (maxHealth.getBaseValue() != cap) {
				maxHealth.setBaseValue(cap);
			}
			for (AttributeModifier modifier : java.util.List.copyOf(maxHealth.getModifiers())) {
				maxHealth.removeModifier(modifier);
			}
		}
		if (player.getHealth() > (float) cap) {
			player.setHealth((float) cap);
		}

		if (state == CompletionState.MASTER_HALF_HEART) {
			applyMasterModifiers(player);
		} else {
			removeMasterModifiers(player);
		}
	}

	/** Восстановить полные 20 HP при переходе игрока в простой режим (OPTED_OUT). */
	public static void restoreVanillaHealth(ServerPlayer player) {
		removeMasterModifiers(player);
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null && maxHealth.getBaseValue() < 20.0) {
			maxHealth.setBaseValue(20.0);
		}
		if (player.isAlive() && player.getHealth() < 20.0F) {
			player.setHealth(20.0F);
		}
	}

	private static void applyMasterModifiers(ServerPlayer player) {
		ensureModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MASTER_SPEED_ID, MASTER_BONUS);
		ensureModifier(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), MASTER_MINING_ID, MASTER_BONUS);
	}

	private static void removeMasterModifiers(ServerPlayer player) {
		removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MASTER_SPEED_ID);
		removeModifier(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), MASTER_MINING_ID);
	}

	private static void ensureModifier(AttributeInstance inst, Identifier id, double amount) {
		if (inst == null) return;
		if (!inst.hasModifier(id)) {
			inst.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	private static void removeModifier(AttributeInstance inst, Identifier id) {
		if (inst != null && inst.hasModifier(id)) {
			inst.removeModifier(id);
		}
	}
}
