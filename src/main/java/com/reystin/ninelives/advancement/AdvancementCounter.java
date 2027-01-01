package com.reystin.ninelives.advancement;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.core.Attachments;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.core.LivesManager;
import com.reystin.ninelives.core.Mode;
import com.reystin.ninelives.core.ModeManager;
import com.reystin.ninelives.core.Net;
import com.reystin.ninelives.core.PlayerData;
import com.reystin.ninelives.core.ServerMessages;
import com.reystin.ninelives.core.WorldEffects;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Подсчёт достижений и выдача жизней.
 *
 * Анти-накрутка: каждое достижение учитывается ровно один раз за всё время
 * (набор counted хранится на игроке и переживает revoke/перезаход).
 * Считаются только достижения с display и не-корневые (рецепты и вкладки
 * отсекаются). Скрытые считаются после получения — они и так завершаются
 * стандартным путём.
 *
 * Хард-достижение (или супер-челлендж) даёт +1 жизнь и при этом продолжает
 * считаться обычным достижением: если оно закрывает очередные N достижений,
 * игрок получает сразу обе жизни.
 */
public final class AdvancementCounter {
	private AdvancementCounter() {
	}

	/** Достижение засчитывается? (display есть, корень — нет). */
	public static boolean isCountable(Advancement advancement) {
		return advancement.display().isPresent() && !advancement.isRoot();
	}

	/** Вызывается из миксина, когда достижение только что завершено. */
	public static void onAward(ServerPlayer player, AdvancementHolder holder) {
		Advancement advancement = holder.value();
		if (!isCountable(advancement)) return;
		PlayerData data = LivesManager.data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return;

		MinecraftServer server = NineLives.serverOf(player);
		Mode mode = ModeManager.effectiveMode(server);
		Identifier id = holder.id();

		String idStr = id.toString();
		if (data.counted().contains(idStr)) {
			// Уже засчитано ранее (жизнь не удваивается), но вехи/100% всё равно переоцениваем
			// (например, после revoke + повторного получения достижений).
			if (!NineLives.MOD_ID.equals(id.getNamespace())) {
				NineLivesAdvancements.evaluateMilestones(player);
			}
			return;
		}
		if (!namespaceMatches(mode, id)) {
			// Учитываются достижения активного режима и собственные достижения ninelives:*.
			return;
		}

		Set<String> counted = new HashSet<>(data.counted());
		counted.add(idStr);
		boolean master = data.completion() == CompletionState.MASTER_HALF_HEART;
		boolean superChallenge = mode == Mode.BACAP && isSuperChallenge(server, holder);
		boolean hard = mode == Mode.VANILLA && NineLives.config().hardAdvancements.contains(idStr);
		boolean bonusLife = !master && (superChallenge || hard);

		int perLife = Math.max(1, mode.advancementsPerLife(NineLives.config()));
		int periodic = (mode == Mode.BACAP ? data.periodicBacap() : data.periodicVanilla()) + 1;
		boolean periodicLife = !master && (periodic % perLife == 0);
		int gained = (bonusLife ? 1 : 0) + (periodicLife ? 1 : 0);
		int livesBefore = data.lives();

		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withAdvancementProgress(
				counted,
				mode == Mode.BACAP ? d.periodicVanilla() : periodic,
				mode == Mode.BACAP ? periodic : d.periodicBacap(),
				d.newLifePulse() || gained > 0));

		if (gained > 0) {
			int lives = LivesManager.lives(player) + gained;
			LivesManager.setLives(player, lives, false);
			if (bonusLife) {
				ServerMessages.chat(player, "ninelives.msg.life_gained", entryTitle(holder), lives);
			}
			if (periodicLife) {
				ServerMessages.chat(player, "ninelives.msg.life_gained_progress", perLife, lives);
			}
			WorldEffects.onLifeGained(player, bonusLife);
			Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
					PayloadTypes.LifeEventPayload.KIND_GAINED,
					java.util.Optional.of(idStr),
					entryTitle(holder),
					gained));
			ServerMessages.notifySound(player, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
			NineLives.LOGGER.info("[Nine Lives] {} earned {} life(s) from {} ({}; periodic={})",
					player.nameAndId().name(), gained, idStr,
					superChallenge ? "super challenge" : hard ? "hard advancement" : "advancement",
					periodicLife);
			// Заработал жизнь, оставаясь на последней (1) жизни → «На волоске».
			if (livesBefore == 1) {
				NineLivesAdvancements.onTotemSave(player);
			}
		} else {
			ServerMessages.updateTabName(player);
			Net.syncTo(player);
		}
		// Проверяем вехи 20/40/60/80/100%, бонус 50% (1❤) и бейджи (только для достижений режима).
		if (!NineLives.MOD_ID.equals(id.getNamespace())) {
			NineLivesAdvancements.evaluateMilestones(player);
		}
	}

	/** Строго namespace активного режима (без ninelives:* — используется для знаменателя %). */
	public static boolean isModeNamespace(Mode mode, Identifier id) {
		if (mode == Mode.BACAP) {
			return NineLives.config().bacapNamespaces.contains(id.getNamespace());
		}
		return "minecraft".equals(id.getNamespace());
	}

	/** Namespace достижений, который засчитывается в счётчик (активный режим + ninelives:*). */
	public static boolean namespaceMatches(Mode mode, Identifier id) {
		return isModeNamespace(mode, id) || NineLives.MOD_ID.equals(id.getNamespace());
	}

	/** Все ID хард-достижений / супер-челленджей текущего режима (для значков ♥ в дереве). */
	public static Set<String> collectHardIds(MinecraftServer server) {
		Mode mode = ModeManager.effectiveMode(server);
		Set<String> ids = new HashSet<>();
		if (mode == Mode.BACAP) {
			for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
				if (isCountable(holder.value()) && isSuperChallenge(server, holder)) {
					ids.add(holder.id().toString());
				}
			}
		} else {
			ids.addAll(NineLives.config().hardAdvancements);
		}
		return ids;
	}

	// =====================================================================
	// Импорт достижений, полученных до установки мода
	// =====================================================================

	/**
	 * Импортирует уже полученные достижения игрока (при первом входе после
	 * установки мода или после включения BACAP). Возвращает число новых
	 * засчитанных достижений.
	 */
	public static int importExisting(ServerPlayer player) {
		PlayerData data = LivesManager.data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return 0;
		MinecraftServer server = NineLives.serverOf(player);
		Mode mode = ModeManager.effectiveMode(server);
		boolean master = data.completion() == CompletionState.MASTER_HALF_HEART;
		Set<String> counted = new HashSet<>(data.counted());
		int periodicVanilla = data.periodicVanilla();
		int periodicBacap = data.periodicBacap();
		int imported = 0;
		int bonusLives = 0;

		for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
			Identifier id = holder.id();
			if (counted.contains(id.toString())) continue;
			if (!isCountable(holder.value())) continue;
			if (!namespaceMatches(mode, id)) continue;
			AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
			if (!progress.isDone()) continue;

			counted.add(id.toString());
			if (mode == Mode.BACAP) {
				periodicBacap++;
				if (!master && isSuperChallenge(server, holder)) {
					bonusLives++;
				}
			} else {
				periodicVanilla++;
				if (!master && NineLives.config().hardAdvancements.contains(id.toString())) {
					bonusLives++;
				}
			}
			imported++;
		}

		if (imported > 0) {
			int perLife = Math.max(1, mode.advancementsPerLife(NineLives.config()));
			int periodic = mode == Mode.BACAP ? periodicBacap : periodicVanilla;
			int livesFromPeriodic = periodic / perLife;
			int oldPeriodic = mode == Mode.BACAP ? data.periodicBacap() : data.periodicVanilla();
			int oldLives = oldPeriodic / perLife;
			int totalGained = master ? 0 : (bonusLives + Math.max(0, livesFromPeriodic - oldLives));
			final int fPv = periodicVanilla;
			final int fPb = periodicBacap;
			final boolean pulse = totalGained > 0;
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withAdvancementProgress(
					counted, fPv, fPb, d.newLifePulse() || pulse));
			if (totalGained > 0) {
				LivesManager.setLives(player, LivesManager.lives(player) + totalGained, false);
			} else {
				Net.syncTo(player);
				ServerMessages.updateTabName(player);
			}
			ServerMessages.chat(player, "ninelives.msg.imported", imported);
		}
		NineLivesAdvancements.evaluateMilestones(player);
		return imported;
	}

	/** Пересчитать прогресс всех онлайн-игроков (после установки BACAP / смены режима). */
	public static void recalculateAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			importExisting(player);
		}
	}

	// =====================================================================
	// BACAP: супер-челленджи
	// =====================================================================

	/**
	 * Супер-челлендж BACAP? Детект по дереву: корень вкладки, к которой ведёт
	 * цепочка родителей, должен лежать во вкладке супер-челленджей; плюс
	 * запасной список точных id из конфига.
	 */
	public static boolean isSuperChallenge(MinecraftServer server, AdvancementHolder holder) {
		if (NineLives.config().superChallenges.contains(holder.id().toString())) {
			return true;
		}
		// Идём по цепочке родителей до корня вкладки.
		AdvancementHolder current = holder;
		int depth = 0;
		while (current != null && depth++ < 16) {
			var parent = current.value().parent();
			if (parent.isEmpty()) break;
			current = server.getAdvancements().get(parent.get());
		}
		if (current == null) return false;
		// Корень вкладки супер-челленджей (подтверждено по реальному паку BACAP:
		// вкладка challenges/root называется "Super Challenges").
		return NineLives.config().bacapSuperRoots.contains(current.id().toString());
	}

	/** Список id ближайших к завершению достижений и хард-списка — для экрана. */
	public static List<PayloadTypes.ScreenDataPayload.AdvEntry> nearestAdvancements(ServerPlayer player, int limit) {
		record Candidate(AdvancementHolder holder, boolean done, double percent, boolean hard) {
		}
		MinecraftServer server = NineLives.serverOf(player);
		Mode mode = ModeManager.effectiveMode(server);
		List<Candidate> candidates = new ArrayList<>();
		for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
			if (!isCountable(holder.value())) continue;
			if (!isModeNamespace(mode, holder.id())) continue;
			AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
			boolean done = progress.isDone();
			if (done) continue; // ближайшие — только незавершённые
			int completed = countOf(progress.getCompletedCriteria());
			int remaining = countOf(progress.getRemainingCriteria());
			int total = completed + remaining;
			double percent = total == 0 ? 0 : 100.0 * completed / total;
			boolean hard = mode == Mode.VANILLA
					? NineLives.config().hardAdvancements.contains(holder.id().toString())
					: isSuperChallenge(server, holder);
			candidates.add(new Candidate(holder, false, percent, hard));
		}
		// Сначала хард-список, потом по убыванию прогресса.
		candidates.sort((a, b) -> {
			if (a.hard() != b.hard()) return a.hard() ? -1 : 1;
			return Double.compare(b.percent(), a.percent());
		});
		List<PayloadTypes.ScreenDataPayload.AdvEntry> result = new ArrayList<>();
		for (Candidate c : candidates.subList(0, Math.min(limit, candidates.size()))) {
			result.add(entry(c.holder(), c.done(), (int) c.percent()));
		}
		return result;
	}

	/** Хард-список (или супер-челленджи) с отметками выполнено/нет — для экрана. */
	public static List<PayloadTypes.ScreenDataPayload.AdvEntry> hardListFor(ServerPlayer player) {
		MinecraftServer server = NineLives.serverOf(player);
		Mode mode = ModeManager.effectiveMode(server);
		List<PayloadTypes.ScreenDataPayload.AdvEntry> result = new ArrayList<>();
		if (mode == Mode.BACAP) {
			for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
				if (isSuperChallenge(server, holder) && isCountable(holder.value())) {
					AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
					boolean done = progress.isDone();
					int percent = done ? 100 : progressPercent(progress);
					result.add(entry(holder, done, percent));
				}
			}
			// Сначала незавершённые с прогрессом по убыванию %, затем остальные незавершённые по алфавиту, затем выполненные.
			result.sort((a, b) -> {
				if (a.done() != b.done()) return a.done() ? 1 : -1;
				if (!a.done() && a.percent() != b.percent()) return Integer.compare(b.percent(), a.percent());
				return a.title().getString().compareToIgnoreCase(b.title().getString());
			});
		} else {
			for (String idStr : NineLives.config().hardAdvancements) {
				Identifier parsed = idStr != null ? Identifier.tryParse(idStr) : null;
				AdvancementHolder holder = parsed != null ? server.getAdvancements().get(parsed) : null;
				AdvancementProgress progress = holder != null
						? player.getAdvancements().getOrStartProgress(holder) : null;
				boolean done = progress != null && progress.isDone();
				int percent = done ? 100 : progress == null ? 0 : progressPercent(progress);
				result.add(holder != null
						? entry(holder, done, percent)
						: new PayloadTypes.ScreenDataPayload.AdvEntry(
								idStr != null ? idStr : "",
								Component.literal(idStr != null ? idStr : "?"),
								Component.empty(), false, 0));
			}
		}
		return result;
	}

	private static PayloadTypes.ScreenDataPayload.AdvEntry entry(AdvancementHolder holder, boolean done, int percent) {
		Component title = entryTitle(holder);
		Component description = holder.value().display()
				.map(DisplayInfo::description)
				.orElse(Component.empty());
		return new PayloadTypes.ScreenDataPayload.AdvEntry(
				holder.id().toString(), title, description, done, percent);
	}

	/** Чистое имя достижения без скобок и стилей Advancement.name(). */
	private static Component entryTitle(AdvancementHolder holder) {
		return holder.value().display()
				.map(DisplayInfo::title)
				.orElseGet(() -> Advancement.name(holder));
	}

	private static int progressPercent(AdvancementProgress progress) {
		int completed = countOf(progress.getCompletedCriteria());
		int remaining = countOf(progress.getRemainingCriteria());
		int total = completed + remaining;
		return total == 0 ? 0 : (int) (100.0 * completed / total);
	}

	/** Размер Iterable<String> (критерии прогресса возвращаются как Iterable). */
	private static int countOf(Iterable<String> criteria) {
		int count = 0;
		for (String ignored : criteria) count++;
		return count;
	}
}
