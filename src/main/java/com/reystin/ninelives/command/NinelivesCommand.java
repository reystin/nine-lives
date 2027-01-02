package com.reystin.ninelives.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.advancement.NineLivesAdvancements;
import com.reystin.ninelives.bacap.BacapInstaller;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.core.LivesManager;
import com.reystin.ninelives.core.Mode;
import com.reystin.ninelives.core.ModeManager;
import com.reystin.ninelives.core.PlayerData;
import com.reystin.ninelives.core.ServerMessages;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Команды /ninelives:
 * - get|info [игрок]                — статус (чужой — только оператор);
 * - give <игрок> [кол-во]           — передача своих жизней (доступно любому игроку);
 * - badge <id|none>                 — выбор активного анимированного бейджа для Tab и 3D;
 * - badge give [игрок] <id|all>     — выдать один или все бейджи (оператор);
 * - mastery <master|off|active>     — переключение режима после 100% (или [игрок] для OP);
 * - set|add|reset <игрок> [n]       — управление (оператор);
 * - mode <vanilla|bc|clear>         — режим достижений (оператор);
 * - datapack status|install         — BACAP (оператор);
 * - config reload                   — перечитать конфиг (оператор).
 */
public final class NinelivesCommand {
	private NinelivesCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("ninelives");

			root.then(Commands.literal("get")
					.executes(ctx -> showInfo(ctx.getSource(), ctx.getSource().getPlayerOrException()))
					.then(Commands.argument("player", EntityArgument.player())
							.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
							.executes(ctx -> showInfo(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))));

			root.then(Commands.literal("info")
					.executes(ctx -> showInfo(ctx.getSource(), ctx.getSource().getPlayerOrException()))
					.then(Commands.argument("player", EntityArgument.player())
							.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
							.executes(ctx -> showInfo(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))));

			root.then(Commands.literal("give")
					.then(Commands.argument("player", EntityArgument.player())
							.executes(ctx -> give(ctx, 1))
							.then(Commands.argument("amount", IntegerArgumentType.integer(1))
									.executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "amount"))))));

			LiteralArgumentBuilder<CommandSourceStack> badgeGive = Commands.literal("give")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					// 1-аргументная форма (выдать себе): литералы не конфликтуют с EntityArgument.player().
					.then(Commands.literal("all")
							.executes(ctx -> giveBadge(ctx.getSource(), ctx.getSource().getPlayerOrException(), "all")))
					// 2-аргументная форма (выдать выбранному игроку): /ninelives badge give <игрок> <id|all>
					.then(Commands.argument("player", EntityArgument.player())
							.then(Commands.argument("id", StringArgumentType.word())
									.suggests(NinelivesCommand::suggestAllBadges)
									.executes(ctx -> giveBadge(ctx.getSource(),
											EntityArgument.getPlayer(ctx, "player"),
											StringArgumentType.getString(ctx, "id")))));
			for (Badge badge : Badge.ALL) {
				final String badgeId = badge.id;
				badgeGive.then(Commands.literal(badgeId)
						.executes(ctx -> giveBadge(ctx.getSource(), ctx.getSource().getPlayerOrException(), badgeId)));
			}

			root.then(Commands.literal("badge")
					.then(badgeGive)
					.then(Commands.argument("id", StringArgumentType.word())
							.suggests(NinelivesCommand::suggestBadges)
							.executes(ctx -> setBadge(ctx, StringArgumentType.getString(ctx, "id")))));

			root.then(Commands.literal("mastery")
					.executes(ctx -> openMasteryMenu(ctx.getSource(), ctx.getSource().getPlayerOrException()))
					.then(Commands.literal("menu").executes(ctx -> openMasteryMenu(ctx.getSource(), ctx.getSource().getPlayerOrException())))
					.then(Commands.literal("master").executes(ctx -> setOwnMastery(ctx, CompletionState.MASTER_HALF_HEART)))
					.then(Commands.literal("off").executes(ctx -> setOwnMastery(ctx, CompletionState.OPTED_OUT)))
					.then(Commands.literal("active").executes(ctx -> setOwnMastery(ctx, CompletionState.ACTIVE)))
					.then(Commands.argument("player", EntityArgument.player())
							.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
							.then(Commands.literal("menu").executes(ctx -> openMasteryMenu(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
							.then(Commands.literal("master").executes(ctx -> setTargetMastery(ctx, CompletionState.MASTER_HALF_HEART)))
							.then(Commands.literal("off").executes(ctx -> setTargetMastery(ctx, CompletionState.OPTED_OUT)))
							.then(Commands.literal("active").executes(ctx -> setTargetMastery(ctx, CompletionState.ACTIVE)))));

			root.then(Commands.literal("progress")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
							.executes(ctx -> setProgressPercent(ctx.getSource(),
									ctx.getSource().getPlayerOrException(),
									IntegerArgumentType.getInteger(ctx, "percent"))))
					.then(Commands.argument("player", EntityArgument.player())
							.then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
									.executes(ctx -> setProgressPercent(ctx.getSource(),
											EntityArgument.getPlayer(ctx, "player"),
											IntegerArgumentType.getInteger(ctx, "percent"))))));

			root.then(Commands.literal("set")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.argument("player", EntityArgument.player())
							.then(Commands.argument("lives", IntegerArgumentType.integer(0))
									.executes(ctx -> setLives(ctx, IntegerArgumentType.getInteger(ctx, "lives"))))));

			root.then(Commands.literal("add")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.argument("player", EntityArgument.player())
							.then(Commands.argument("lives", IntegerArgumentType.integer(-1000, 1000))
									.executes(ctx -> addLives(ctx, IntegerArgumentType.getInteger(ctx, "lives"))))));

			root.then(Commands.literal("reset")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.argument("player", EntityArgument.player())
							.executes(ctx -> reset(ctx))));

			root.then(Commands.literal("mode")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.literal("vanilla").executes(ctx -> setMode(ctx, Mode.VANILLA)))
					.then(Commands.literal("bc").executes(ctx -> setMode(ctx, Mode.BACAP)))
					.then(Commands.literal("clear").executes(NinelivesCommand::clearMode)));

			root.then(Commands.literal("datapack")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.literal("status").executes(NinelivesCommand::datapackStatus))
					.then(Commands.literal("install").executes(NinelivesCommand::datapackInstall)));

			root.then(Commands.literal("config")
					.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
					.then(Commands.literal("reload").executes(NinelivesCommand::configReload)));

			dispatcher.register(root);
		});
	}

	// =====================================================================

	private static CompletableFuture<Suggestions> suggestBadges(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
		List<String> options = new ArrayList<>();
		options.add("none");
		ServerPlayer player = ctx.getSource().getPlayer();
		if (player != null) {
			PlayerData data = LivesManager.data(player);
			for (Badge badge : Badge.values()) {
				if (data.unlockedBadges().contains(badge.id)) {
					options.add(badge.id);
				}
			}
		}
		return SharedSuggestionProvider.suggest(options, builder);
	}

	private static CompletableFuture<Suggestions> suggestAllBadges(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
		List<String> options = new ArrayList<>();
		options.add("all");
		for (Badge badge : Badge.values()) {
			options.add(badge.id);
		}
		return SharedSuggestionProvider.suggest(options, builder);
	}

	private static int giveBadge(CommandSourceStack source, ServerPlayer target, String rawId) {
		if (LivesManager.data(target).completion() == CompletionState.OPTED_OUT) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.badge_give_opted_out", target.nameAndId().name()));
			return 0;
		}
		String id = rawId.trim().toLowerCase(java.util.Locale.ROOT);
		if (id.equals("all")) {
			int newlyUnlocked = 0;
			for (Badge badge : Badge.ALL) {
				if (NineLivesAdvancements.unlockBadge(target, badge)) {
					newlyUnlocked++;
				}
			}
			com.reystin.ninelives.core.Net.sendIfModded(target, com.reystin.ninelives.core.ScreenData.build(target));
			int granted = newlyUnlocked;
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.badge_give_all",
					target.nameAndId().name(), granted, Badge.ALL.size()), true);
			return 1;
		}
		Badge badge = Badge.byId(id);
		if (badge == null) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.badge_unknown", rawId));
			return 0;
		}
		NineLivesAdvancements.unlockBadge(target, badge);
		LivesManager.setActiveBadge(target, badge.id);
		com.reystin.ninelives.core.Net.sendIfModded(target, com.reystin.ninelives.core.ScreenData.build(target));
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.badge_give",
				target.nameAndId().name(), ServerMessages.tr(badge.titleKey())), true);
		return 1;
	}

	private static int setBadge(CommandContext<CommandSourceStack> ctx, String rawId) {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.players_only"));
			return 0;
		}
		String id = rawId.trim().toLowerCase(java.util.Locale.ROOT);
		if (id.equals("none") || id.isEmpty()) {
			LivesManager.setActiveBadge(player, "");
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.badge_cleared"), false);
			return 1;
		}
		Badge badge = Badge.byId(id);
		if (badge == null) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.badge_unknown", rawId));
			return 0;
		}
		if (!LivesManager.setActiveBadge(player, badge.id)) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.badge_locked", ServerMessages.tr(badge.titleKey())));
			return 0;
		}
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.badge_set", ServerMessages.tr(badge.titleKey())), false);
		return 1;
	}

	private static int openMasteryMenu(CommandSourceStack source, ServerPlayer target) {
		ServerPlayer caller = source.getPlayer();
		boolean isSelf = caller != null && caller.getUUID().equals(target.getUUID());
		if (isSelf && !LivesManager.canSwitchMastery(target) && !ServerMessages.isPrompter(target)) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.mastery_locked"));
			return 0;
		}
		var mp = NineLivesAdvancements.modeProgress(target);
		NineLivesAdvancements.promptCompletionChoice(target, mp.done(), mp.total());
		return 1;
	}

	/** Выдать или отозвать достижения активного режима до указанного процента (0..100%). */
	public static int setProgressPercent(CommandSourceStack source, ServerPlayer target, int percent) {
		var server = source.getServer();
		Mode mode = ModeManager.effectiveMode(server);
		List<net.minecraft.advancements.AdvancementHolder> all = new ArrayList<>();
		for (var holder : server.getAdvancements().getAllAdvancements()) {
			if (com.reystin.ninelives.advancement.AdvancementCounter.isCountable(holder.value())
					&& com.reystin.ninelives.advancement.AdvancementCounter.isModeNamespace(mode, holder.id())) {
				all.add(holder);
			}
		}
		if (all.isEmpty()) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.progress_empty"));
			return 0;
		}
		all.sort(java.util.Comparator.comparing(h -> h.id().toString()));
		int total = all.size();
		int desiredDone = percent >= 100 ? total
				: percent <= 0 ? 0
				: Math.min(total, (int) Math.ceil(total * (percent / 100.0)));

		List<net.minecraft.advancements.AdvancementHolder> doneList = new ArrayList<>();
		List<net.minecraft.advancements.AdvancementHolder> undoneList = new ArrayList<>();
		for (var holder : all) {
			if (target.getAdvancements().getOrStartProgress(holder).isDone()) {
				doneList.add(holder);
			} else {
				undoneList.add(holder);
			}
		}

		// При откате ниже порогов сбрасываем флаги вех и прогрессные достижения Nine Lives,
		// а при установке ровно 100% — позволяем экрану финального выбора открыться снова.
		if (percent < 100) {
			target.modifyAttached(com.reystin.ninelives.core.Attachments.PLAYER_DATA,
					d -> d.withCompletionPrompted(false));
			revokeCustomAbove(server, target, percent);
		} else if (LivesManager.data(target).completion() == CompletionState.ACTIVE) {
			target.modifyAttached(com.reystin.ninelives.core.Attachments.PLAYER_DATA,
					d -> d.withCompletionPrompted(false));
		}
		if (percent < 50 && LivesManager.data(target).completion() == CompletionState.ACTIVE) {
			target.modifyAttached(com.reystin.ninelives.core.Attachments.PLAYER_DATA,
					d -> d.withFullHeartUnlocked(false));
			com.reystin.ninelives.core.HealthEnforcer.enforce(target);
		}

		if (doneList.size() < desiredDone) {
			int need = desiredDone - doneList.size();
			for (int i = 0; i < need && i < undoneList.size(); i++) {
				var holder = undoneList.get(i);
				for (String crit : holder.value().criteria().keySet()) {
					target.getAdvancements().award(holder, crit);
				}
			}
		} else if (doneList.size() > desiredDone) {
			int drop = doneList.size() - desiredDone;
			for (int i = doneList.size() - 1; i >= 0 && drop > 0; i--, drop--) {
				var holder = doneList.get(i);
				for (String crit : holder.value().criteria().keySet()) {
					target.getAdvancements().revoke(holder, crit);
				}
			}
		}

		NineLivesAdvancements.evaluateMilestones(target);
		com.reystin.ninelives.core.Net.syncTo(target);
		com.reystin.ninelives.core.Net.sendIfModded(target, com.reystin.ninelives.core.ScreenData.build(target));

		var mp = NineLivesAdvancements.modeProgress(target);
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.progress_set",
				target.nameAndId().name(), mp.percent(), mp.done(), mp.total()), true);
		return 1;
	}

	private static void revokeCustomAbove(net.minecraft.server.MinecraftServer server, ServerPlayer target, int percent) {
		int[] tiers = {20, 40, 60, 80, 100};
		for (int t : tiers) {
			if (percent < t) {
				var h = server.getAdvancements().get(
						net.minecraft.resources.Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "progress_" + t));
				if (h != null) {
					for (String crit : h.value().criteria().keySet()) {
						target.getAdvancements().revoke(h, crit);
					}
				}
			}
		}
	}

	private static int setOwnMastery(CommandContext<CommandSourceStack> ctx, CompletionState target) {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.players_only"));
			return 0;
		}
		if (!LivesManager.canSwitchMastery(player) && !ServerMessages.isPrompter(player)) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.mastery_locked"));
			return 0;
		}
		LivesManager.setCompletionState(player, target);
		return 1;
	}

	private static int setTargetMastery(CommandContext<CommandSourceStack> ctx, CompletionState target) throws CommandSyntaxException {
		ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
		LivesManager.setCompletionState(player, target);
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.mastery_set",
				player.nameAndId().name(), target.id), true);
		return 1;
	}

	private static int showInfo(CommandSourceStack source, ServerPlayer target) {
		PlayerData data = LivesManager.data(target);
		int perLife = Math.max(1, ModeManager.effectiveMode(source.getServer()).advancementsPerLife(NineLives.config()));
		int periodic = ModeManager.currentPeriodic(target);
		var mp = NineLivesAdvancements.modeProgress(target);
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.header"), false);
		if (data.completion() == CompletionState.OPTED_OUT) {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.mastery_off"), false);
		} else if (data.completion() == CompletionState.MASTER_HALF_HEART) {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.mastery_master"), false);
		} else {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.lives", data.lives()), false);
		}
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.advancements", data.counted().size()), false);
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.mode_progress", mp.percent(), mp.done(), mp.total()), false);
		if (data.completion() == CompletionState.ACTIVE) {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.progress", periodic % perLife, perLife), false);
		}
		String modeKey = ModeManager.isModeChosen(source.getServer())
				? ModeManager.effectiveMode(source.getServer()).translationKey()
				: "ninelives.screen.mode_unset";
		source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.mode",
				Component.translatableWithFallback(modeKey, com.reystin.ninelives.config.L10n.fallback(modeKey))), false);
		int prot = ServerMessages.buildSync(target).protectionSeconds();
		if (prot > 0) {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.protection", prot), false);
		}
		if (data.eliminated() && data.completion() == CompletionState.ACTIVE) {
			source.sendSuccess(() -> ServerMessages.tr("ninelives.cmd.info.eliminated"), false);
		}
		ServerPlayer viewer = source.getPlayer();
		if (viewer != null && !viewer.getUUID().equals(target.getUUID())
				&& data.completion() == CompletionState.ACTIVE
				&& ServerMessages.isPrompter(viewer)) {
			source.sendSuccess(() -> Component.translatableWithFallback(
					"ninelives.cmd.info.give_hint", com.reystin.ninelives.config.L10n.fallback("ninelives.cmd.info.give_hint"),
					Clickables.giveButton(target.nameAndId().name())), false);
		}
		return 1;
	}

	private static int give(CommandContext<CommandSourceStack> ctx, int amount) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer from = source.getPlayer();
		if (from == null) {
			source.sendFailure(ServerMessages.tr("ninelives.cmd.players_only"));
			return 0;
		}
		ServerPlayer to = EntityArgument.getPlayer(ctx, "player");
		int transferred = LivesManager.transfer(from, to, amount);
		return transferred > 0 ? 1 : 0;
	}

	private static int setLives(CommandContext<CommandSourceStack> ctx, int value) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		LivesManager.setLives(target, value, false);
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.set",
				target.nameAndId().name(), value), true);
		return 1;
	}

	private static int addLives(CommandContext<CommandSourceStack> ctx, int delta) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		int before = LivesManager.lives(target);
		LivesManager.setLives(target, before + delta, false);
		int after = LivesManager.lives(target);
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.add",
				delta, target.nameAndId().name(), after), true);
		return 1;
	}

	private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		if (LivesManager.data(target).completion() != CompletionState.ACTIVE) {
			LivesManager.setCompletionState(target, CompletionState.ACTIVE);
		}
		target.modifyAttached(com.reystin.ninelives.core.Attachments.PLAYER_DATA,
				d -> d.withCompletionPrompted(false));
		LivesManager.setLives(target, NineLives.config().startingLives, true);
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.reset",
				target.nameAndId().name(), NineLives.config().startingLives), true);
		return 1;
	}

	private static int setMode(CommandContext<CommandSourceStack> ctx, Mode mode) {
		ModeManager.setMode(ctx.getSource().getServer(), mode);
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.mode_set",
				Component.translatableWithFallback(mode.translationKey(),
						com.reystin.ninelives.config.L10n.fallback(mode.translationKey()))), true);
		return 1;
	}

	private static int clearMode(CommandContext<CommandSourceStack> ctx) {
		ModeManager.clearMode(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.msg.mode_reset"), true);
		return 1;
	}

	private static int datapackStatus(CommandContext<CommandSourceStack> ctx) {
		boolean present = BacapInstaller.isPackPresent(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> ServerMessages.tr(
				present ? "ninelives.cmd.datapack_present" : "ninelives.cmd.datapack_missing"), false);
		return 1;
	}

	private static int datapackInstall(CommandContext<CommandSourceStack> ctx) {
		BacapInstaller.startInstall(ctx.getSource().getServer(), ctx.getSource().getPlayer());
		return 1;
	}

	private static int configReload(CommandContext<CommandSourceStack> ctx) {
		NineLives.reloadConfig();
		ctx.getSource().sendSuccess(() -> ServerMessages.tr("ninelives.cmd.config_reload"), true);
		return 1;
	}
}
