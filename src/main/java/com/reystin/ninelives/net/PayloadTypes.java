package com.reystin.ninelives.net;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.core.BadgeStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Все payload-каналы мода. Каналы опциональны: сервер шлёт S2C-пакеты только
 * игрокам с модом (после handshake), поэтому ванильный клиент подключается
 * без ошибок и киков за отсутствие мода.
 */
public final class PayloadTypes {
	private PayloadTypes() {
	}

	// =====================================================================
	// C2S: клиент с модом -> сервер
	// =====================================================================

	/** Handshake: клиент сообщает серверу, что мод установлен. */
	public record HelloPayload() implements CustomPacketPayload {
		public static final HelloPayload INSTANCE = new HelloPayload();
		public static final CustomPacketPayload.Type<HelloPayload> TYPE =
				new CustomPacketPayload.Type<>(id("hello"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, HelloPayload> CODEC =
				StreamCodec.unit(INSTANCE);

		@Override
		public CustomPacketPayload.Type<HelloPayload> type() {
			return TYPE;
		}
	}

	/** Запрос данных для экрана жизней. */
	public record OpenScreenPayload() implements CustomPacketPayload {
		public static final OpenScreenPayload INSTANCE = new OpenScreenPayload();
		public static final CustomPacketPayload.Type<OpenScreenPayload> TYPE =
				new CustomPacketPayload.Type<>(id("open_screen"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, OpenScreenPayload> CODEC =
				StreamCodec.unit(INSTANCE);

		@Override
		public CustomPacketPayload.Type<OpenScreenPayload> type() {
			return TYPE;
		}
	}

	/** Передача жизней с экрана. */
	public record GivePayload(UUID target, int amount) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<GivePayload> TYPE =
				new CustomPacketPayload.Type<>(id("give"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, GivePayload> CODEC =
				StreamCodec.composite(
						net.minecraft.core.UUIDUtil.STREAM_CODEC, GivePayload::target,
						ByteBufCodecs.VAR_INT, GivePayload::amount,
						GivePayload::new);

		@Override
		public CustomPacketPayload.Type<GivePayload> type() {
			return TYPE;
		}
	}

	/** Выбор режима с экрана выбора (0 = vanilla, 1 = bc). */
	public record ModeSelectPayload(int mode) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ModeSelectPayload> TYPE =
				new CustomPacketPayload.Type<>(id("mode_select"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ModeSelectPayload> CODEC =
				StreamCodec.composite(ByteBufCodecs.VAR_INT, ModeSelectPayload::mode, ModeSelectPayload::new);

		@Override
		public CustomPacketPayload.Type<ModeSelectPayload> type() {
			return TYPE;
		}
	}

	/** Выбор активного анимированного бейджа для Tab ("" = снять бейдж). */
	public record SelectBadgePayload(String badgeId) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<SelectBadgePayload> TYPE =
				new CustomPacketPayload.Type<>(id("select_badge"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SelectBadgePayload> CODEC =
				StreamCodec.composite(ByteBufCodecs.stringUtf8(64), SelectBadgePayload::badgeId, SelectBadgePayload::new);

		@Override
		public CustomPacketPayload.Type<SelectBadgePayload> type() {
			return TYPE;
		}
	}

	/** Настройка персонального стиля 3D-бейджа игрока (синхронизируется всем клиентам). */
	public record SetBadgeStylePayload(BadgeStyle style) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<SetBadgeStylePayload> TYPE =
				new CustomPacketPayload.Type<>(id("set_badge_style"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SetBadgeStylePayload> CODEC =
				StreamCodec.composite(BadgeStyle.STREAM_CODEC, SetBadgeStylePayload::style, SetBadgeStylePayload::new);

		@Override
		public CustomPacketPayload.Type<SetBadgeStylePayload> type() {
			return TYPE;
		}
	}

	/** Выбор при 100% достижений: 0 = отключить мод (простой режим), 1 = Мастер пол-сердца. */
	public record CompletionChoicePayload(int choice) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<CompletionChoicePayload> TYPE =
				new CustomPacketPayload.Type<>(id("completion_choice"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, CompletionChoicePayload> CODEC =
				StreamCodec.composite(ByteBufCodecs.VAR_INT, CompletionChoicePayload::choice, CompletionChoicePayload::new);

		@Override
		public CustomPacketPayload.Type<CompletionChoicePayload> type() {
			return TYPE;
		}
	}

	/** Явное подтверждение пользователем загрузки датапака BACAP с Modrinth. */
	public record DatapackInstallPayload() implements CustomPacketPayload {
		public static final DatapackInstallPayload INSTANCE = new DatapackInstallPayload();
		public static final CustomPacketPayload.Type<DatapackInstallPayload> TYPE =
				new CustomPacketPayload.Type<>(id("datapack_install"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, DatapackInstallPayload> CODEC =
				StreamCodec.unit(INSTANCE);

		@Override
		public CustomPacketPayload.Type<DatapackInstallPayload> type() {
			return TYPE;
		}
	}

	// =====================================================================
	// S2C: сервер -> клиент с модом
	// =====================================================================

	/** Периодическая синхронизация данных игрока для HUD/индикаторов. */
	public record SyncPayload(
			int lives,
			int advCount,
			int progress,
			int perLife,
			int mode, // -1 не выбран, 0 vanilla, 1 bc
			int protectionSeconds,
			int protectionMaxSeconds,
			boolean eliminated,
			boolean newLifePulse,
			int modeDone,
			int modeTotal,
			int completionState, // 0 ACTIVE, 1 OPTED_OUT, 2 MASTER_HALF_HEART
			boolean fullHeartUnlocked,
			int aegisCooldownSeconds,
			String activeBadge,
			List<String> unlockedBadges,
			BadgeStyle badgeStyle
	) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<SyncPayload> TYPE =
				new CustomPacketPayload.Type<>(id("sync"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SyncPayload> CODEC =
				StreamCodec.of(SyncPayload::encode, SyncPayload::decode);

		public int modePercent() {
			return modeTotal <= 0 ? 0 : (modeDone * 100) / modeTotal;
		}

		private static void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, SyncPayload p) {
			ByteBufCodecs.VAR_INT.encode(buf, p.lives);
			ByteBufCodecs.VAR_INT.encode(buf, p.advCount);
			ByteBufCodecs.VAR_INT.encode(buf, p.progress);
			ByteBufCodecs.VAR_INT.encode(buf, p.perLife);
			ByteBufCodecs.VAR_INT.encode(buf, p.mode);
			ByteBufCodecs.VAR_INT.encode(buf, p.protectionSeconds);
			ByteBufCodecs.VAR_INT.encode(buf, p.protectionMaxSeconds);
			ByteBufCodecs.BOOL.encode(buf, p.eliminated);
			ByteBufCodecs.BOOL.encode(buf, p.newLifePulse);
			ByteBufCodecs.VAR_INT.encode(buf, p.modeDone);
			ByteBufCodecs.VAR_INT.encode(buf, p.modeTotal);
			ByteBufCodecs.VAR_INT.encode(buf, p.completionState);
			ByteBufCodecs.BOOL.encode(buf, p.fullHeartUnlocked);
			ByteBufCodecs.VAR_INT.encode(buf, p.aegisCooldownSeconds);
			ByteBufCodecs.STRING_UTF8.encode(buf, p.activeBadge == null ? "" : p.activeBadge);
			ByteBufCodecs.VAR_INT.encode(buf, p.unlockedBadges.size());
			for (String b : p.unlockedBadges) {
				ByteBufCodecs.STRING_UTF8.encode(buf, b);
			}
			BadgeStyle.STREAM_CODEC.encode(buf, p.badgeStyle == null ? BadgeStyle.DEFAULT : p.badgeStyle);
		}

		private static SyncPayload decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
			int lives = ByteBufCodecs.VAR_INT.decode(buf);
			int advCount = ByteBufCodecs.VAR_INT.decode(buf);
			int progress = ByteBufCodecs.VAR_INT.decode(buf);
			int perLife = ByteBufCodecs.VAR_INT.decode(buf);
			int mode = ByteBufCodecs.VAR_INT.decode(buf);
			int protectionSeconds = ByteBufCodecs.VAR_INT.decode(buf);
			int protectionMaxSeconds = ByteBufCodecs.VAR_INT.decode(buf);
			boolean eliminated = ByteBufCodecs.BOOL.decode(buf);
			boolean newLifePulse = ByteBufCodecs.BOOL.decode(buf);
			int modeDone = ByteBufCodecs.VAR_INT.decode(buf);
			int modeTotal = ByteBufCodecs.VAR_INT.decode(buf);
			int completionState = ByteBufCodecs.VAR_INT.decode(buf);
			boolean fullHeartUnlocked = ByteBufCodecs.BOOL.decode(buf);
			int aegisCooldownSeconds = ByteBufCodecs.VAR_INT.decode(buf);
			String activeBadge = ByteBufCodecs.STRING_UTF8.decode(buf);
			int badgeCount = ByteBufCodecs.VAR_INT.decode(buf);
			List<String> unlocked = new ArrayList<>(badgeCount);
			for (int i = 0; i < badgeCount; i++) {
				unlocked.add(ByteBufCodecs.STRING_UTF8.decode(buf));
			}
			BadgeStyle style = BadgeStyle.STREAM_CODEC.decode(buf);
			return new SyncPayload(lives, advCount, progress, perLife, mode, protectionSeconds,
					protectionMaxSeconds, eliminated, newLifePulse, modeDone, modeTotal,
					completionState, fullHeartUnlocked, aegisCooldownSeconds, activeBadge, unlocked, style);
		}

		@Override
		public CustomPacketPayload.Type<SyncPayload> type() {
			return TYPE;
		}
	}

	/** Данные для экрана жизней: свой статус + карточки игроков + ближайшие/хардовые достижения. */
	public record ScreenDataPayload(
			SyncPayload self,
			List<PlayerEntry> players,
			List<AdvEntry> nearest,
			List<AdvEntry> hard
	) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ScreenDataPayload> TYPE =
				new CustomPacketPayload.Type<>(id("screen_data"));

		public record PlayerEntry(UUID uuid, String name, int lives, int advCount,
				boolean spectator, String activeBadge, int completionState) {
			public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, PlayerEntry> CODEC =
					StreamCodec.of(PlayerEntry::encode, PlayerEntry::decode);

			private static void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, PlayerEntry e) {
				net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(buf, e.uuid);
				ByteBufCodecs.STRING_UTF8.encode(buf, e.name);
				ByteBufCodecs.VAR_INT.encode(buf, e.lives);
				ByteBufCodecs.VAR_INT.encode(buf, e.advCount);
				ByteBufCodecs.BOOL.encode(buf, e.spectator);
				ByteBufCodecs.STRING_UTF8.encode(buf, e.activeBadge == null ? "" : e.activeBadge);
				ByteBufCodecs.VAR_INT.encode(buf, e.completionState);
			}

			private static PlayerEntry decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
				return new PlayerEntry(
						net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(buf),
						ByteBufCodecs.STRING_UTF8.decode(buf),
						ByteBufCodecs.VAR_INT.decode(buf),
						ByteBufCodecs.VAR_INT.decode(buf),
						ByteBufCodecs.BOOL.decode(buf),
						ByteBufCodecs.STRING_UTF8.decode(buf),
						ByteBufCodecs.VAR_INT.decode(buf));
			}
		}

		/** Запись достижения с уже локализованными компонентами заголовка и описания. */
		public record AdvEntry(String id, Component title, Component description, boolean done, int percent) {
			public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, AdvEntry> CODEC =
					StreamCodec.composite(
							ByteBufCodecs.STRING_UTF8, AdvEntry::id,
							ComponentSerialization.STREAM_CODEC, AdvEntry::title,
							ComponentSerialization.STREAM_CODEC, AdvEntry::description,
							ByteBufCodecs.BOOL, AdvEntry::done,
							ByteBufCodecs.VAR_INT, AdvEntry::percent,
							AdvEntry::new);
		}

		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ScreenDataPayload> CODEC =
				StreamCodec.of(ScreenDataPayload::encode, ScreenDataPayload::decode);

		private static void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, ScreenDataPayload payload) {
			SyncPayload.CODEC.encode(buf, payload.self);
			ByteBufCodecs.VAR_INT.encode(buf, payload.players.size());
			for (PlayerEntry entry : payload.players) PlayerEntry.CODEC.encode(buf, entry);
			ByteBufCodecs.VAR_INT.encode(buf, payload.nearest.size());
			for (AdvEntry entry : payload.nearest) AdvEntry.CODEC.encode(buf, entry);
			ByteBufCodecs.VAR_INT.encode(buf, payload.hard.size());
			for (AdvEntry entry : payload.hard) AdvEntry.CODEC.encode(buf, entry);
		}

		private static ScreenDataPayload decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
			SyncPayload self = SyncPayload.CODEC.decode(buf);
			int playerCount = ByteBufCodecs.VAR_INT.decode(buf);
			var players = new ArrayList<PlayerEntry>(playerCount);
			for (int i = 0; i < playerCount; i++) players.add(PlayerEntry.CODEC.decode(buf));
			int nearestCount = ByteBufCodecs.VAR_INT.decode(buf);
			var nearest = new ArrayList<AdvEntry>(nearestCount);
			for (int i = 0; i < nearestCount; i++) nearest.add(AdvEntry.CODEC.decode(buf));
			int hardCount = ByteBufCodecs.VAR_INT.decode(buf);
			var hard = new ArrayList<AdvEntry>(hardCount);
			for (int i = 0; i < hardCount; i++) hard.add(AdvEntry.CODEC.decode(buf));
			return new ScreenDataPayload(self, players, nearest, hard);
		}

		@Override
		public CustomPacketPayload.Type<ScreenDataPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Событие HUD-анимации:
	 * 0 = жизнь получена, 1 = жизнь потеряна, 2 = выбывание, 3 = возврат в игру,
	 * 4 = 50% (1 целое сердце), 5 = Эгида Мастера поглотила удар, 6 = открыт бейдж.
	 */
	public record LifeEventPayload(
			int kind,
			java.util.Optional<String> advancement,
			Component label,
			int amount
	) implements CustomPacketPayload {
		public static final int KIND_GAINED = 0;
		public static final int KIND_LOST = 1;
		public static final int KIND_ELIMINATED = 2;
		public static final int KIND_REVIVED = 3;
		public static final int KIND_FULL_HEART = 4;
		public static final int KIND_AEGIS_BLOCK = 5;
		public static final int KIND_BADGE = 6;

		public static final CustomPacketPayload.Type<LifeEventPayload> TYPE =
				new CustomPacketPayload.Type<>(id("life_event"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, LifeEventPayload> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.VAR_INT, LifeEventPayload::kind,
						ByteBufCodecs.stringUtf8(512).map(
								s -> s.isEmpty() ? java.util.Optional.<String>empty() : java.util.Optional.of(s),
								o -> o.orElse("")), LifeEventPayload::advancement,
						ComponentSerialization.STREAM_CODEC, LifeEventPayload::label,
						ByteBufCodecs.VAR_INT, LifeEventPayload::amount,
						LifeEventPayload::new);

		@Override
		public CustomPacketPayload.Type<LifeEventPayload> type() {
			return TYPE;
		}
	}

	/** Анимация передачи жизни: летящее сердце + всплывающий чип у счётчика HUD. */
	public record TransferFxPayload(String from, String to, int amount) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<TransferFxPayload> TYPE =
				new CustomPacketPayload.Type<>(id("transfer_fx"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, TransferFxPayload> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.STRING_UTF8, TransferFxPayload::from,
						ByteBufCodecs.STRING_UTF8, TransferFxPayload::to,
						ByteBufCodecs.VAR_INT, TransferFxPayload::amount,
						TransferFxPayload::new);

		@Override
		public CustomPacketPayload.Type<TransferFxPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Прогресс установки BACAP: 6=запрос согласия, 5=подготовка, 0=скачивание, 1=проверка,
	 * 2=включение, 3=готово, 4=ошибка.
	 */
	public record DownloadProgressPayload(int stage, int percent, String errorKey, String errorDetail)
			implements CustomPacketPayload {
		public static final int STAGE_PROMPT = 6;
		public static final int STAGE_PREPARING = 5;
		public static final int STAGE_DOWNLOADING = 0;
		public static final int STAGE_VERIFYING = 1;
		public static final int STAGE_ENABLING = 2;
		public static final int STAGE_DONE = 3;
		public static final int STAGE_ERROR = 4;

		public static final CustomPacketPayload.Type<DownloadProgressPayload> TYPE =
				new CustomPacketPayload.Type<>(id("download_progress"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, DownloadProgressPayload> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.VAR_INT, DownloadProgressPayload::stage,
						ByteBufCodecs.VAR_INT, DownloadProgressPayload::percent,
						ByteBufCodecs.STRING_UTF8, DownloadProgressPayload::errorKey,
						ByteBufCodecs.STRING_UTF8, DownloadProgressPayload::errorDetail,
						DownloadProgressPayload::new);

		@Override
		public CustomPacketPayload.Type<DownloadProgressPayload> type() {
			return TYPE;
		}
	}

	/** Мир без выбранного режима: запрос выбора оператору/хосту. */
	public record ModePromptPayload(int vanillaPerLife, int bacapPerLife) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ModePromptPayload> TYPE =
				new CustomPacketPayload.Type<>(id("mode_prompt"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ModePromptPayload> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.VAR_INT, ModePromptPayload::vanillaPerLife,
						ByteBufCodecs.VAR_INT, ModePromptPayload::bacapPerLife,
						ModePromptPayload::new);

		@Override
		public CustomPacketPayload.Type<ModePromptPayload> type() {
			return TYPE;
		}
	}

	/** Синхронизация бейджей, стилей 3D-бейджей всех игроков и списка хард/супер-челленджей. */
	public record BadgesSyncPayload(
			Map<UUID, String> playerBadges,
			Map<UUID, Integer> playerStates,
			Set<String> hardAdvancementIds,
			Map<UUID, BadgeStyle> playerBadgeStyles
	) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<BadgesSyncPayload> TYPE =
				new CustomPacketPayload.Type<>(id("badges_sync"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, BadgesSyncPayload> CODEC =
				StreamCodec.of(BadgesSyncPayload::encode, BadgesSyncPayload::decode);

		private static void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, BadgesSyncPayload p) {
			ByteBufCodecs.VAR_INT.encode(buf, p.playerBadges.size());
			for (var e : p.playerBadges.entrySet()) {
				net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(buf, e.getKey());
				ByteBufCodecs.STRING_UTF8.encode(buf, e.getValue());
			}
			ByteBufCodecs.VAR_INT.encode(buf, p.playerStates.size());
			for (var e : p.playerStates.entrySet()) {
				net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(buf, e.getKey());
				ByteBufCodecs.VAR_INT.encode(buf, e.getValue());
			}
			ByteBufCodecs.VAR_INT.encode(buf, p.hardAdvancementIds.size());
			for (String id : p.hardAdvancementIds) {
				ByteBufCodecs.STRING_UTF8.encode(buf, id);
			}
			Map<UUID, BadgeStyle> styles = p.playerBadgeStyles == null ? Map.of() : p.playerBadgeStyles;
			ByteBufCodecs.VAR_INT.encode(buf, styles.size());
			for (var e : styles.entrySet()) {
				net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(buf, e.getKey());
				BadgeStyle.STREAM_CODEC.encode(buf, e.getValue());
			}
		}

		private static BadgesSyncPayload decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
			int bc = ByteBufCodecs.VAR_INT.decode(buf);
			Map<UUID, String> badges = new HashMap<>(bc);
			for (int i = 0; i < bc; i++) {
				badges.put(net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf));
			}
			int sc = ByteBufCodecs.VAR_INT.decode(buf);
			Map<UUID, Integer> states = new HashMap<>(sc);
			for (int i = 0; i < sc; i++) {
				states.put(net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
			}
			int hc = ByteBufCodecs.VAR_INT.decode(buf);
			Set<String> hard = new HashSet<>(hc);
			for (int i = 0; i < hc; i++) {
				hard.add(ByteBufCodecs.STRING_UTF8.decode(buf));
			}
			int stc = ByteBufCodecs.VAR_INT.decode(buf);
			Map<UUID, BadgeStyle> styles = new HashMap<>(stc);
			for (int i = 0; i < stc; i++) {
				styles.put(net.minecraft.core.UUIDUtil.STREAM_CODEC.decode(buf), BadgeStyle.STREAM_CODEC.decode(buf));
			}
			return new BadgesSyncPayload(badges, states, hard, styles);
		}

		@Override
		public CustomPacketPayload.Type<BadgesSyncPayload> type() {
			return TYPE;
		}
	}

	/** 100% достижений выполнено: открыть экран выбора (отключить мод vs Мастер пол-сердца). */
	public record CompletionPromptPayload(int modeDone, int modeTotal) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<CompletionPromptPayload> TYPE =
				new CustomPacketPayload.Type<>(id("completion_prompt"));
		public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, CompletionPromptPayload> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.VAR_INT, CompletionPromptPayload::modeDone,
						ByteBufCodecs.VAR_INT, CompletionPromptPayload::modeTotal,
						CompletionPromptPayload::new);

		@Override
		public CustomPacketPayload.Type<CompletionPromptPayload> type() {
			return TYPE;
		}
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(NineLives.MOD_ID, path);
	}
}
