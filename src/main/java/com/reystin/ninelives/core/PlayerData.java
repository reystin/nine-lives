package com.reystin.ninelives.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Данные игрока Nine Lives, живущие в Fabric Data Attachment:
 * - {@code copyOnDeath()} — данные переживают смерть и возрождение;
 * - {@code persistent(...)} — сохраняются в playerdata; все поля 1.2.0
 *   опциональны в кодеке для бесшовной миграции миров 1.0.0 / 1.1.0.
 */
public record PlayerData(
		int lives,
		Set<String> counted,
		int periodicVanilla,
		int periodicBacap,
		boolean eliminated,
		long protectionUntil,
		boolean newLifePulse,
		String completionState,
		boolean fullHeartUnlocked,
		boolean completionPrompted,
		Set<String> unlockedBadges,
		String activeBadge,
		int livesGivenTotal,
		long aegisReadyAt,
		BadgeStyle badgeStyle
) {
	public static final PlayerData DEFAULT = new PlayerData(
			0, Set.of(), 0, 0, false, 0L, false,
			CompletionState.ACTIVE.id, false, false, Set.of(), "", 0, 0L, BadgeStyle.DEFAULT);

	/** Совместимый 7-аргументный конструктор (для тестов и дефолтной инициализации). */
	public PlayerData(int lives, Set<String> counted, int periodicVanilla, int periodicBacap,
			boolean eliminated, long protectionUntil, boolean newLifePulse) {
		this(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil, newLifePulse,
				CompletionState.ACTIVE.id, false, false, new HashSet<>(), "", 0, 0L, BadgeStyle.DEFAULT);
	}

	public CompletionState completion() {
		return CompletionState.fromId(completionState);
	}

	public PlayerData withLives(int newLives) {
		return new PlayerData(newLives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withLivesAndPulse(int newLives, boolean pulse) {
		return new PlayerData(newLives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				pulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withEliminatedAndProtection(boolean newEliminated, long newProtectionUntil) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, newEliminated, newProtectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withProtectionUntil(long newProtectionUntil) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, newProtectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withNewLifePulse(boolean pulse) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				pulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withAdvancementProgress(Set<String> newCounted, int newPv, int newPb, boolean pulse) {
		return new PlayerData(lives, newCounted, newPv, newPb, eliminated, protectionUntil,
				pulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withCompletionState(CompletionState state) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, state.id, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withFullHeartUnlocked(boolean unlocked) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, unlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withCompletionPrompted(boolean prompted) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, prompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withBadges(Set<String> newUnlocked, String newActive) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, newUnlocked,
				newActive == null ? "" : newActive, livesGivenTotal, aegisReadyAt, badgeStyle);
	}

	public PlayerData withLivesGivenTotal(int total) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, total, aegisReadyAt, badgeStyle);
	}

	public PlayerData withAegisReadyAt(long readyAt) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, readyAt, badgeStyle);
	}

	public PlayerData withBadgeStyle(BadgeStyle newStyle) {
		return new PlayerData(lives, counted, periodicVanilla, periodicBacap, eliminated, protectionUntil,
				newLifePulse, completionState, fullHeartUnlocked, completionPrompted, unlockedBadges,
				activeBadge, livesGivenTotal, aegisReadyAt,
				newStyle == null ? BadgeStyle.DEFAULT : newStyle.sanitized());
	}

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("lives").forGetter(PlayerData::lives),
			Codec.STRING.listOf().fieldOf("counted").forGetter(d -> List.copyOf(d.counted)),
			Codec.INT.optionalFieldOf("periodic_vanilla", 0).forGetter(PlayerData::periodicVanilla),
			Codec.INT.optionalFieldOf("periodic_bacap", 0).forGetter(PlayerData::periodicBacap),
			Codec.BOOL.optionalFieldOf("eliminated", false).forGetter(PlayerData::eliminated),
			Codec.LONG.optionalFieldOf("protection_until", 0L).forGetter(PlayerData::protectionUntil),
			Codec.BOOL.optionalFieldOf("new_life_pulse", false).forGetter(PlayerData::newLifePulse),
			Codec.STRING.optionalFieldOf("completion_state", CompletionState.ACTIVE.id).forGetter(PlayerData::completionState),
			Codec.BOOL.optionalFieldOf("full_heart_unlocked", false).forGetter(PlayerData::fullHeartUnlocked),
			Codec.BOOL.optionalFieldOf("completion_prompted", false).forGetter(PlayerData::completionPrompted),
			Codec.STRING.listOf().optionalFieldOf("unlocked_badges", List.of()).forGetter(d -> List.copyOf(d.unlockedBadges)),
			Codec.STRING.optionalFieldOf("active_badge", "").forGetter(PlayerData::activeBadge),
			Codec.INT.optionalFieldOf("lives_given_total", 0).forGetter(PlayerData::livesGivenTotal),
			Codec.LONG.optionalFieldOf("aegis_ready_at", 0L).forGetter(PlayerData::aegisReadyAt),
			BadgeStyle.CODEC.optionalFieldOf("badge_style", BadgeStyle.DEFAULT).forGetter(PlayerData::badgeStyle)
	).apply(instance, (lives, countedList, pv, pb, eliminated, protection, pulse,
			completionState, fullHeart, prompted, badgesList, activeBadge, givenTotal, aegisReadyAt, badgeStyle) ->
			new PlayerData(lives, new HashSet<>(countedList), pv, pb, eliminated, protection, pulse,
					completionState, fullHeart, prompted, new HashSet<>(badgesList), activeBadge,
					givenTotal, aegisReadyAt, badgeStyle == null ? BadgeStyle.DEFAULT : badgeStyle.sanitized())));
}
