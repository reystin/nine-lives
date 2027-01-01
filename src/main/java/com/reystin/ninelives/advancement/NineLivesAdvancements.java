package com.reystin.ninelives.advancement;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.command.Clickables;
import com.reystin.ninelives.core.Attachments;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.core.HealthEnforcer;
import com.reystin.ninelives.core.LivesManager;
import com.reystin.ninelives.core.Mode;
import com.reystin.ninelives.core.ModeManager;
import com.reystin.ninelives.core.Net;
import com.reystin.ninelives.core.PlayerData;
import com.reystin.ninelives.core.ServerMessages;
import com.reystin.ninelives.core.WorldEffects;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.HashSet;
import java.util.Set;

/**
 * Прогресс по достижениям активного режима (20/40/60/80/100%), разблокировка
 * полного сердца (2.0 HP) на 50%, выдача собственных достижений {@code ninelives:*},
 * выдача анимированных бейджей и запуск экрана выбора на 100%.
 *
 * Достижения {@code ninelives:*} засчитываются в общий счётчик жизней, но НЕ входят
 * в знаменатель процентов активного режима (исключает цикличность 100%).
 */
public final class NineLivesAdvancements {
	private static final Identifier DRAGON_ID = Identifier.withDefaultNamespace("end/kill_dragon");

	private NineLivesAdvancements() {
	}

	public record ModeProgress(int done, int total) {
		public int percent() {
			return total <= 0 ? 0 : (done * 100) / total;
		}
	}

	/** Считает (выполнено / всего) строго по достижениям активного режима (без ninelives:*). */
	public static ModeProgress modeProgress(ServerPlayer player) {
		MinecraftServer server = NineLives.serverOf(player);
		Mode mode = ModeManager.effectiveMode(server);
		int total = 0;
		int done = 0;
		for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
			if (!AdvancementCounter.isCountable(holder.value())) continue;
			if (!AdvancementCounter.isModeNamespace(mode, holder.id())) continue;
			total++;
			if (player.getAdvancements().getOrStartProgress(holder).isDone()) {
				done++;
			}
		}
		return new ModeProgress(done, total);
	}

	/** Открыть корневую вкладку Nine Lives для активного игрока. */
	public static void grantRoot(ServerPlayer player) {
		if (LivesManager.data(player).completion() == CompletionState.OPTED_OUT) return;
		grantCriterion(player, "root", "joined");
	}

	/** Выдать пользовательское достижение Nine Lives (с критерием "done"). */
	public static void grantCustom(ServerPlayer player, String path) {
		if (LivesManager.data(player).completion() == CompletionState.OPTED_OUT) return;
		grantRoot(player);
		grantCriterion(player, path, "done");
	}

	private static void grantCriterion(ServerPlayer player, String path, String criterion) {
		MinecraftServer server = NineLives.serverOf(player);
		AdvancementHolder holder = server.getAdvancements()
				.get(Identifier.fromNamespaceAndPath(NineLives.MOD_ID, path));
		if (holder == null) return;
		if (!player.getAdvancements().getOrStartProgress(holder).isDone()) {
			player.getAdvancements().award(holder, criterion);
		}
	}

	/** Разблокировать бейдж; если у игрока ещё нет активного бейджа — сразу надеть. */
	public static boolean unlockBadge(ServerPlayer player, Badge badge) {
		PlayerData data = LivesManager.data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return false;
		if (data.unlockedBadges().contains(badge.id)) return false;

		Set<String> updated = new HashSet<>(data.unlockedBadges());
		updated.add(badge.id);
		// Автоматически надеваем бейдж, если ещё ничего не надето или открылся более высокий тир.
		String newActive = data.activeBadge();
		if (newActive == null || newActive.isEmpty()) {
			newActive = badge.id;
		} else {
			Badge current = Badge.byId(newActive);
			if (current != null && isTier(current) && isTier(badge) && badge.priority > current.priority) {
				newActive = badge.id;
			}
		}
		final String finalActive = newActive;
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withBadges(updated, finalActive));

		ServerMessages.chat(player, "ninelives.msg.badge_unlocked", ServerMessages.tr(badge.titleKey()));
		Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
				PayloadTypes.LifeEventPayload.KIND_BADGE,
				java.util.Optional.of(badge.id),
				ServerMessages.tr(badge.titleKey()),
				1));
		Net.syncTo(player);
		Net.broadcastBadges(NineLives.serverOf(player));
		ServerMessages.updateTabName(player);
		return true;
	}

	private static boolean isTier(Badge b) {
		return b == Badge.TIER_20 || b == Badge.TIER_40 || b == Badge.TIER_60
				|| b == Badge.TIER_80 || b == Badge.TIER_100;
	}

	/** Вызывается при спасении тотемом или заработке жизни при 1 жизни. */
	public static void onTotemSave(ServerPlayer player) {
		if (LivesManager.data(player).completion() == CompletionState.OPTED_OUT) return;
		grantCustom(player, "cheated_death");
		unlockBadge(player, Badge.CHEATED_DEATH);
	}

	/** Вызывается при передаче жизней другому игроку. */
	public static void onTransferGiven(ServerPlayer giver, int amount, boolean revivedSpectator) {
		if (LivesManager.data(giver).completion() == CompletionState.OPTED_OUT) return;
		PlayerData data = LivesManager.data(giver);
		int total = data.livesGivenTotal() + Math.max(0, amount);
		giver.modifyAttached(Attachments.PLAYER_DATA, d -> d.withLivesGivenTotal(total));
		grantCustom(giver, "share_heart");
		if (revivedSpectator) {
			grantCustom(giver, "second_wind");
		}
		if (revivedSpectator || total >= 5) {
			unlockBadge(giver, Badge.HEARTKEEPER);
		}
	}

	/**
	 * Переоценить прогресс игрока: вехи 20/40/60/80/100%, бонус 1❤ на 50%,
	 * бейдж дракона и выбор при достижении 100%.
	 */
	public static void evaluateMilestones(ServerPlayer player) {
		PlayerData data = LivesManager.data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return;

		grantRoot(player);
		MinecraftServer server = NineLives.serverOf(player);

		// Бейдж «Победитель Энда».
		AdvancementHolder dragon = server.getAdvancements().get(DRAGON_ID);
		if (dragon != null && player.getAdvancements().getOrStartProgress(dragon).isDone()) {
			unlockBadge(player, Badge.DRAGON_SLAYER);
		}

		ModeProgress mp = modeProgress(player);
		if (mp.total() <= 0) return;
		int pct = mp.percent();

		if (pct >= 20) {
			grantCustom(player, "progress_20");
			unlockBadge(player, Badge.TIER_20);
		}
		if (pct >= 40) {
			grantCustom(player, "progress_40");
			unlockBadge(player, Badge.TIER_40);
		}
		if (pct >= 50 && !LivesManager.data(player).fullHeartUnlocked()
				&& LivesManager.data(player).completion() == CompletionState.ACTIVE) {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withFullHeartUnlocked(true));
			HealthEnforcer.enforce(player);
			if (player.isAlive()) {
				player.setHealth(2.0F);
			}
			ServerMessages.chat(player, "ninelives.msg.full_heart_unlocked");
			WorldEffects.onMilestone(player);
			ServerMessages.notifySound(player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
			Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
					PayloadTypes.LifeEventPayload.KIND_FULL_HEART,
					java.util.Optional.empty(),
					Component.empty(),
					1));
			Net.syncTo(player);
		}
		if (pct >= 60) {
			grantCustom(player, "progress_60");
			unlockBadge(player, Badge.TIER_60);
		}
		if (pct >= 80) {
			grantCustom(player, "progress_80");
			unlockBadge(player, Badge.TIER_80);
		}
		if (mp.done() >= mp.total()) {
			grantCustom(player, "progress_100");
			unlockBadge(player, Badge.TIER_100);
			PlayerData fresh = LivesManager.data(player);
			if (!fresh.completionPrompted() && fresh.completion() == CompletionState.ACTIVE) {
				player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withCompletionPrompted(true));
				promptCompletionChoice(player, mp.done(), mp.total());
			}
		}
	}

	/** Показать игроку выбор режима после 100% достижений. */
	public static void promptCompletionChoice(ServerPlayer player, int done, int total) {
		if (Net.isModded(player)) {
			Net.sendIfModded(player, new PayloadTypes.CompletionPromptPayload(done, total));
		} else {
			ServerMessages.chat(player, "ninelives.msg.completion_prompt");
			player.sendSystemMessage(Clickables.completionButtons());
		}
	}
}
