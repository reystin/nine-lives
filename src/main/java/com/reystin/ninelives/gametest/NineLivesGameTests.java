package com.reystin.ninelives.gametest;

import com.reystin.ninelives.NineLives;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import com.reystin.ninelives.advancement.AdvancementCounter;
import com.reystin.ninelives.core.Attachments;
import com.reystin.ninelives.core.CommonEvents;
import com.reystin.ninelives.core.LivesManager;
import com.reystin.ninelives.core.ModeManager;
import com.reystin.ninelives.core.PlayerData;
import com.reystin.ninelives.core.ServerMessages;
import com.reystin.ninelives.core.WorldState;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.Objects;
import java.util.Set;

/**
 * Gametest-набор Nine Lives. Запуск: ./gradlew runGametestServer
 *
 * Покрывает: кламп здоровья (в т.ч. Прилив здоровья), жизнь за хард-достижение,
 * анти-двойной-подсчёт, периодические жизни, импорт старого прогресса,
 * смерть + copyOnDeath, тотем, жизни > 9, защиту после респавна,
 * снятие защиты атакой, выбытие в спектатор, передачу и её клампы.
 */
public class NineLivesGameTests {

	// ===== Хелперы =====

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		// Mock-игрок создаётся в CREATIVE и неуязвим — снимаем неуязвимость,
		// чтобы урон и смерть работали как у обычного игрока.
		player.getAbilities().invulnerable = false;
		return player;
	}

	private static void eq(GameTestHelper helper, Object expected, Object actual, String msg) {
		if (!Objects.equals(expected, actual)) {
			helper.fail(msg + ": expected " + expected + ", got " + actual);
		}
	}

	private static void isTrue(GameTestHelper helper, boolean value, String msg) {
		if (!value) helper.fail(msg);
	}

	private static void isFalse(GameTestHelper helper, boolean value, String msg) {
		if (value) helper.fail(msg);
	}

	private static AdvancementHolder holder(GameTestHelper helper, String id) {
		AdvancementHolder h = helper.getLevel().getServer().getAdvancements().get(Identifier.parse(id));
		if (h == null) helper.fail("advancement not found: " + id);
		return h;
	}

	private static void award(ServerPlayer player, AdvancementHolder holder) {
		String criterion = holder.value().criteria().keySet().iterator().next();
		player.getAdvancements().award(holder, criterion);
	}

	/**
	 * Mock-игрок неуязвим, пока соединение «не загрузилось»
	 * (clientLoadedTimeoutTimer = 60 тиков). Ждём и затем выполняем действие.
	 */
	private static net.minecraft.gametest.framework.GameTestSequence whenLoaded(GameTestHelper helper, ServerPlayer player) {
		return helper.startSequence().thenIdle(65);
	}

	private static net.minecraft.world.damagesource.DamageSource fatal(ServerPlayer player) {
		return player.level().damageSources().wither();
	}

	private static ServerPlayer respawn(ServerPlayer player) {
		return NineLives.serverOf(player).getPlayerList()
				.respawn(player, false, Entity.RemovalReason.KILLED);
	}

	// ===== 1. Максимум здоровья всегда 1.0 =====

	@GameTest
	public void healthIsAlwaysOneHeart(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.startSequence()
				.thenIdle(3)
				.thenExecute(() -> eq(helper, 1.0, p.getAttribute(Attributes.MAX_HEALTH).getBaseValue(),
						"base max health"))
				.thenSucceed();
	}

	/** Эффект «Прилив здоровья» (HEALTH_BOOST) и его модификатор снимаются клампом. */
	@GameTest
	public void healthBoostEffectIsClamped(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 400, 1));
		helper.startSequence()
				.thenIdle(3)
				.thenExecute(() -> p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 400, 1)))
				.thenIdle(3)
				.thenExecute(() -> {
					isTrue(helper, p.getAttribute(Attributes.MAX_HEALTH).getModifiers().isEmpty(),
							"MAX_HEALTH modifiers must be removed");
					eq(helper, 1.0, p.getAttributeValue(Attributes.MAX_HEALTH), "effective max health");
					isTrue(helper, p.getHealth() <= 1.0F, "health must be <= 1.0");
				})
				.thenSucceed();
	}

	// ===== 2. Жизни за достижения =====

	@GameTest
	public void hardAdvancementGrantsLife(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		int before = LivesManager.lives(p);
		award(p, holder(helper, "minecraft:end/kill_dragon"));
		eq(helper, before + 1, LivesManager.lives(p), "hard advancement must grant a life");
		helper.succeed();
	}

	/** Повторная выдача того же достижения (revoke + award) не даёт вторую жизнь. */
	@GameTest
	public void sameAdvancementNeverCountsTwice(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		AdvancementHolder h = holder(helper, "minecraft:end/kill_dragon");
		award(p, h);
		int afterFirst = LivesManager.lives(p);

		for (String criterion : h.value().criteria().keySet()) {
			p.getAdvancements().revoke(h, criterion);
		}
		award(p, h);
		eq(helper, afterFirst, LivesManager.lives(p), "counted advancement must not grant twice");
		helper.succeed();
	}

	/** Периодическая жизнь: каждые N достижений (в тесте N=2). */
	@GameTest
	public void periodicLifeFromAdvancements(GameTestHelper helper) {
		int saved = NineLives.config().advancementsPerLifeVanilla;
		NineLives.config().advancementsPerLifeVanilla = 2;
		try {
			ServerPlayer p = player(helper);
			int before = LivesManager.lives(p);
			award(p, holder(helper, "minecraft:husbandry/tame_an_animal"));
			eq(helper, before, LivesManager.lives(p), "no life before threshold");
			award(p, holder(helper, "minecraft:adventure/sleep_in_bed"));
			eq(helper, before + 1, LivesManager.lives(p), "life granted at threshold");
		} finally {
			NineLives.config().advancementsPerLifeVanilla = saved;
		}
		helper.succeed();
	}

	/** Импорт достижений, полученных до установки мода. */
	@GameTest
	public void preExistingAdvancementsImported(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		AdvancementHolder h = holder(helper, "minecraft:end/kill_dragon");
		award(p, h);
		// Стираем counted — имитируем «достижение получено до установки мода».
		p.setAttached(Attachments.PLAYER_DATA, new PlayerData(9, Set.of(), 0, 0, false, 0L, false));
		int imported = AdvancementCounter.importExisting(p);
		eq(helper, 1, imported, "one advancement imported");
		eq(helper, 10, LivesManager.lives(p), "imported hard advancement grants a life");
		helper.succeed();
	}

	// ===== 3. Смерть и данные =====

	/** Смерть тратит жизнь; жизни и counted переживают возрождение (copyOnDeath). */
	@GameTest(maxTicks = 400)
	public void deathSpendsLifeAndDataSurvivesRespawn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 5, false);
		award(p, holder(helper, "minecraft:end/kill_dragon"));
		int livesAfterAward = LivesManager.lives(p);

		whenLoaded(helper, p)
				.thenExecute(() -> {
					// Позитивный контроль: урон по mock-игроку вообще работает.
					isTrue(helper, p.hurtServer(p.level(), p.level().damageSources().wither(), 0.5F),
							"baseline damage must apply");
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isTrue(helper, p.isDeadOrDying(), "player must die");
					eq(helper, livesAfterAward - 1, LivesManager.lives(p), "life spent on death");
				})
				.thenExecute(() -> {
					ServerPlayer r = respawn(p);
					eq(helper, livesAfterAward - 1, LivesManager.lives(r), "lives survive respawn (copyOnDeath)");
					isTrue(helper, LivesManager.data(r).counted().contains("minecraft:end/kill_dragon"),
							"counted set survives respawn");
				})
				.thenSucceed();
	}

	/** Тотем спасает: смерти нет, жизнь не тратится, тотем израсходован. */
	@GameTest(maxTicks = 400)
	public void totemPreventsLifeLoss(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 3, false);
		p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		whenLoaded(helper, p)
				.thenExecute(() -> {
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isFalse(helper, p.isDeadOrDying(), "totem must save the player");
					eq(helper, 3, LivesManager.lives(p), "no life spent when totem saves");
					isTrue(helper, p.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND).isEmpty(),
							"totem consumed");
				})
				.thenSucceed();
	}

	/** Жизней может быть больше 9. */
	@GameTest
	public void livesAboveNine(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 25, false);
		eq(helper, 25, LivesManager.lives(p), "25 lives");
		helper.succeed();
	}

	// ===== 4. Защита после возрождения =====

	@GameTest(maxTicks = 400)
	public void respawnProtectionBlocksDamage(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 4, false);
		whenLoaded(helper, p)
				.thenExecute(() -> {
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isTrue(helper, p.isDeadOrDying(), "player must die");
				})
				.thenExecute(() -> {
					ServerPlayer r = respawn(p);
					isTrue(helper, LivesManager.isProtected(r), "protection after respawn");
					float before = r.getHealth();
					isFalse(helper, r.hurtServer(r.level(), r.level().damageSources().wither(), 1.0F),
							"damage must be blocked during protection");
					eq(helper, (double) before, (double) r.getHealth(), "no damage while protected");
				})
				.thenSucceed();
	}

	/** Своя атака снимает защиту (через AFTER_DAMAGE). */
	@GameTest
	public void attackingEndsProtection(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.onRespawn(p);
		isTrue(helper, LivesManager.isProtected(p), "protection granted");

		EntityType<? extends net.minecraft.world.entity.Mob> zombieType =
				(EntityType<? extends net.minecraft.world.entity.Mob>)
						net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
								.getValue(Identifier.withDefaultNamespace("zombie"));
		var zombie = helper.spawnWithNoFreeWill(zombieType, helper.absolutePos(new BlockPos(1, 1, 1)));
		zombie.hurtServer(helper.getLevel(), p.level().damageSources().playerAttack(p), 2.0F);
		isFalse(helper, LivesManager.isProtected(p), "attacking must end protection");
		helper.killAllEntities();
		helper.succeed();
	}

	// ===== 5. Выбытие и передача =====

	/** 0 жизней -> спектатор; передача жизни -> возврат в выживание. */
	@GameTest(maxTicks = 400)
	public void eliminationAndRevival(GameTestHelper helper) {
		ServerPlayer eliminated = player(helper);
		ServerPlayer giver = player(helper);
		LivesManager.setLives(eliminated, 1, false);
		LivesManager.setLives(giver, 5, false);

		whenLoaded(helper, eliminated)
				.thenExecute(() -> {
					eliminated.hurtServer(eliminated.level(), fatal(eliminated), 1000.0F);
					isTrue(helper, eliminated.isDeadOrDying(), "player must die");
				})
				.thenExecute(() -> {
					ServerPlayer r = respawn(eliminated);
					eq(helper, 0, LivesManager.lives(r), "zero lives");
					isTrue(helper, r.isSpectator(), "eliminated player must be spectator");

					int transferred = LivesManager.transfer(giver, r, 1);
					eq(helper, 1, transferred, "one life transferred");
					eq(helper, 1, LivesManager.lives(r), "receiver has a life");
					isFalse(helper, r.isSpectator(), "revived player must be in survival");
					isFalse(helper, LivesManager.data(r).eliminated(), "eliminated flag cleared");
				})
				.thenSucceed();
	}

	/** У отдающего остаётся минимум 1 жизнь; избыток клампится. */
	@GameTest
	public void transferKeepsOneLife(GameTestHelper helper) {
		ServerPlayer giver = player(helper);
		ServerPlayer receiver = player(helper);
		LivesManager.setLives(giver, 3, false);
		LivesManager.setLives(receiver, 0, false);

		int transferred = LivesManager.transfer(giver, receiver, 10);
		eq(helper, 2, transferred, "clamped to lives-1");
		eq(helper, 1, LivesManager.lives(giver), "giver keeps 1");
		eq(helper, 2, LivesManager.lives(receiver), "receiver got 2");
		helper.succeed();
	}

	/** При 1 жизни передать нельзя. */
	@GameTest
	public void transferWithSingleLifeFails(GameTestHelper helper) {
		ServerPlayer giver = player(helper);
		ServerPlayer receiver = player(helper);
		LivesManager.setLives(giver, 1, false);
		LivesManager.setLives(receiver, 0, false);
		int transferred = LivesManager.transfer(giver, receiver, 1);
		eq(helper, -1, transferred, "transfer rejected");
		eq(helper, 1, LivesManager.lives(giver), "giver keeps life");
		eq(helper, 0, LivesManager.lives(receiver), "receiver unchanged");
		helper.succeed();
	}

	/** Передача самому себе запрещена и не меняет число жизней. */
	@GameTest
	public void transferToSelfRejected(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 5, false);
		int transferred = LivesManager.transfer(p, p, 1);
		eq(helper, -1, transferred, "self transfer rejected");
		eq(helper, 5, LivesManager.lives(p), "lives unchanged after self transfer");
		helper.succeed();
	}

	/** Sync отдаёт прогресс текущего цикла, а не суммарный счётчик за всё время. */
	@GameTest
	public void syncProgressIsCycleRelative(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.setAttached(Attachments.PLAYER_DATA,
				new PlayerData(5, Set.of(), 1122, 1122, false, 0L, false));
		int perLife = Math.max(1, ModeManager.effectiveMode(helper.getLevel().getServer())
				.advancementsPerLife(NineLives.config()));
		var sync = ServerMessages.buildSync(p);
		eq(helper, perLife, sync.perLife(), "per-life threshold sent to client");
		eq(helper, ModeManager.currentPeriodic(p) % perLife, sync.progress(),
				"progress is relative to the current cycle");
		isTrue(helper, sync.progress() >= 0 && sync.progress() < perLife,
				"progress must stay below the threshold");
		helper.succeed();
	}

	/** Выбывший при перезаходе снова принудительно в спектаторе. */
	@GameTest
	public void eliminatedStaysSpectatorAfterRejoin(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 0, false);
		LivesManager.onJoin(p);
		isTrue(helper, p.isSpectator() || LivesManager.data(p).eliminated(), "eliminated enforced on join");
		helper.succeed();
	}

	// ===== 6. BACAP =====

	/** Дерево ванили не считается супер-челленджем; ветвление детекта работает. */
	@GameTest
	public void superChallengeDetectionBranching(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		AdvancementHolder vanillaRoot = holder(helper, "minecraft:end/root");
		isFalse(helper, AdvancementCounter.isSuperChallenge(server, vanillaRoot),
				"vanilla root is not a super challenge");
		AdvancementHolder vanillaLeaf = holder(helper, "minecraft:end/kill_dragon");
		isFalse(helper, AdvancementCounter.isSuperChallenge(server, vanillaLeaf),
				"vanilla advancement is not a super challenge");
		helper.succeed();
	}

	// ===== 7. Исправления из аудита =====

	/** MODDED_CLIENT не сохраняется на диск, но обязан пережить респавн. */
	@GameTest(maxTicks = 400)
	public void moddedClientFlagSurvivesRespawn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 3, false);
		p.setAttached(Attachments.MODDED_CLIENT, Boolean.TRUE);
		whenLoaded(helper, p)
				.thenExecute(() -> {
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isTrue(helper, p.isDeadOrDying(), "player must die");
				})
				.thenExecute(() -> {
					ServerPlayer r = respawn(p);
					eq(helper, Boolean.TRUE, r.getAttached(Attachments.MODDED_CLIENT),
							"MODDED_CLIENT must survive respawn");
				})
				.thenSucceed();
	}

	/** Поглощение (золотое яблоко) не снимается клампом, в отличие от Прилива здоровья. */
	@GameTest
	public void absorptionSurvivesHealthEnforcer(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 3));
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(() -> {
					isTrue(helper, p.hasEffect(MobEffects.ABSORPTION), "absorption effect must stay");
					isTrue(helper, p.getAbsorptionAmount() > 0.0F, "absorption hearts must stay");
					isTrue(helper, p.getAttribute(Attributes.MAX_HEALTH).getModifiers().isEmpty(),
							"no MAX_HEALTH modifiers");
					eq(helper, 1.0, p.getAttributeValue(Attributes.MAX_HEALTH), "effective max health");
					isTrue(helper, p.getHealth() <= 1.0F, "health must be <= 1.0");
				})
				.thenSucceed();
	}

	/** Хард-достижение, закрывающее порог, даёт сразу две жизни. */
	@GameTest
	public void hardAdvancementAtThresholdGrantsBothLives(GameTestHelper helper) {
		int saved = NineLives.config().advancementsPerLifeVanilla;
		NineLives.config().advancementsPerLifeVanilla = 1;
		try {
			ServerPlayer p = player(helper);
			int before = LivesManager.lives(p);
			award(p, holder(helper, "minecraft:end/kill_dragon"));
			eq(helper, before + 2, LivesManager.lives(p), "hard + periodic life at threshold");
		} finally {
			NineLives.config().advancementsPerLifeVanilla = saved;
		}
		helper.succeed();
	}

	/** Все 13 курируемых хард-ID существуют в дереве достижений 26.3. */
	@GameTest
	public void allHardAdvancementIdsExist(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		eq(helper, 13, NineLives.config().hardAdvancements.size(), "curated hard list size");
		for (String id : NineLives.config().hardAdvancements) {
			isTrue(helper, server.getAdvancements().get(Identifier.parse(id)) != null,
					"hard advancement missing in 26.3: " + id);
		}
		helper.succeed();
	}

	/** Хост без OP вправе выбирать режим и подтверждать установку. */
	@GameTest
	public void hostWithoutOpIsPrompter(GameTestHelper helper) {
		isTrue(helper, ServerMessages.isPrompter(true, false), "host without OP");
		isTrue(helper, ServerMessages.isPrompter(false, true), "operator");
		isTrue(helper, ServerMessages.isPrompter(true, true), "host and operator");
		isFalse(helper, ServerMessages.isPrompter(false, false), "regular player");
		helper.succeed();
	}

	/** Открытие экрана жизней снимает пульс новой жизни. */
	@GameTest
	public void openScreenClearsNewLifePulse(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.setAttached(Attachments.PLAYER_DATA, new PlayerData(3, Set.of(), 0, 0, false, 0L, true));
		isTrue(helper, LivesManager.data(p).newLifePulse(), "pulse is set");
		CommonEvents.handleOpenScreen(p);
		isFalse(helper, LivesManager.data(p).newLifePulse(), "pulse cleared by open screen");
		helper.succeed();
	}

	/** Режим переживает codec round-trip SavedData. */
	@GameTest
	public void worldStatePersistsMode(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		WorldState live = ModeManager.WorldStateHolder.get(server);
		String oldMode = live.mode;
		try {
			live.setMode("bc");
			isTrue(helper, live.isDirty(), "setter must mark state dirty");
			var encoded = WorldState.TYPE.codec().encodeStart(JsonOps.INSTANCE, live).getOrThrow();
			WorldState decoded = WorldState.TYPE.codec().parse(JsonOps.INSTANCE, encoded).getOrThrow();
			eq(helper, "bc", decoded.mode, "mode survives codec round-trip");
		} finally {
			live.setMode(oldMode);
		}
		helper.succeed();
	}

	// ===== 8. Исправления 1.1.0 =====

	/** Завышенный protectionUntil (например, после рестарта мира или старого сейва) клампится при входе. */
	@GameTest
	public void protectionClampsOverflowOnJoin(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		long overflow = helper.getLevel().getServer().overworld().getLevelData().getGameTime() + 100_000L;
		p.setAttached(Attachments.PLAYER_DATA, new PlayerData(5, Set.of(), 0, 0, false, overflow, false));
		LivesManager.onJoin(p);
		int maxSeconds = NineLives.config().protectionSeconds;
		int shown = ServerMessages.buildSync(p).protectionSeconds();
		isTrue(helper, shown <= maxSeconds,
				"protection seconds must be clamped to <= " + maxSeconds + ", got " + shown);
		helper.succeed();
	}

	/** Самоповреждение защищённого игрока не снимает защиту после возрождения. */
	@GameTest
	public void selfDamageDoesNotEndProtection(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.onRespawn(p);
		isTrue(helper, LivesManager.isProtected(p), "protection granted");
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.invoker()
				.afterDamage(p, p.level().damageSources().playerAttack(p), 1.0F, 0.0F, false);
		isTrue(helper, LivesManager.isProtected(p), "self-damage must not end protection");
		helper.succeed();
	}

	/** Респавн при 0 жизнях переводит в спектатор без 15-секундной защиты. */
	@GameTest(maxTicks = 400)
	public void eliminatedRespawnHasNoProtection(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 1, false);
		whenLoaded(helper, p)
				.thenExecute(() -> {
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isTrue(helper, p.isDeadOrDying(), "player must die");
				})
				.thenExecute(() -> {
					ServerPlayer r = respawn(p);
					eq(helper, 0, LivesManager.lives(r), "zero lives");
					isTrue(helper, r.isSpectator(), "eliminated player is spectator");
					isFalse(helper, LivesManager.isProtected(r), "eliminated spectator must not have protection");
					eq(helper, 0L, LivesManager.data(r).protectionUntil(), "protectionUntil must be 0");
				})
				.thenSucceed();
	}

	/** Битый ID в hardAdvancements конфига не крашит сборку списка достижений. */
	@GameTest
	public void invalidHardAdvancementIdDoesNotCrash(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		var hard = NineLives.config().hardAdvancements;
		hard.add("not a valid:::id!!!");
		try {
			var entries = AdvancementCounter.hardListFor(p);
			isTrue(helper, !entries.isEmpty(), "hard list built safely");
		} finally {
			hard.remove("not a valid:::id!!!");
		}
		helper.succeed();
	}

	/** В режиме BACAP супер-челленджи отдают реальный % прогресса (не 0% до полного выполнения). */
	@GameTest
	public void bacapSuperChallengeReportsPartialProgress(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		WorldState state = ModeManager.WorldStateHolder.get(server);
		String oldMode = state.mode;
		var superList = NineLives.config().superChallenges;
		String multiId = "minecraft:nether/explore_nether";
		AdvancementHolder h = holder(helper, multiId);
		superList.add(multiId);
		state.setMode("bc");
		try {
			// Выдаём 2 из 5 биомов Незера — прогресс 40%.
			var it = h.value().criteria().keySet().iterator();
			p.getAdvancements().award(h, it.next());
			p.getAdvancements().award(h, it.next());
			var list = AdvancementCounter.hardListFor(p);
			var found = list.stream().filter(e -> multiId.equals(e.id())).findFirst().orElse(null);
			isTrue(helper, found != null, "super challenge present in hardListFor");
			isTrue(helper, found.percent() > 0 && found.percent() < 100,
					"expected partial percent > 0, got " + found.percent());
		} finally {
			state.setMode(oldMode);
			superList.remove(multiId);
		}
		helper.succeed();
	}

	/** /ninelives info не падает делением на ноль, если в конфиге advancementsPerLifeVanilla == 0. */
	@GameTest
	public void infoCommandSurvivesZeroAdvancementsPerLife(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		int saved = NineLives.config().advancementsPerLifeVanilla;
		NineLives.config().advancementsPerLifeVanilla = 0;
		try {
			int res = helper.getLevel().getServer().getCommands().getDispatcher()
					.execute("ninelives info", p.createCommandSourceStack());
			eq(helper, 1, res, "ninelives info must succeed even with 0 in config");
		} catch (Exception e) {
			helper.fail("ninelives info threw exception: " + e);
		} finally {
			NineLives.config().advancementsPerLifeVanilla = saved;
		}
		helper.succeed();
	}

	/** NLConfig.sanitize() исправляет нули/отрицательные числа и null-списки. */
	@GameTest
	public void configSanitizeRestoresValidDefaults(GameTestHelper helper) {
		com.reystin.ninelives.config.NLConfig cfg = new com.reystin.ninelives.config.NLConfig();
		cfg.startingLives = 0;
		cfg.advancementsPerLifeVanilla = -5;
		cfg.advancementsPerLifeBacap = 0;
		cfg.protectionSeconds = -10;
		cfg.hardAdvancements = null;
		cfg.allowedDomains = null;
		cfg.defaultMode = "";
		cfg.sanitize();
		isTrue(helper, cfg.startingLives >= 1, "startingLives sanitized");
		isTrue(helper, cfg.advancementsPerLifeVanilla >= 1, "advancementsPerLifeVanilla sanitized");
		isTrue(helper, cfg.advancementsPerLifeBacap >= 1, "advancementsPerLifeBacap sanitized");
		isTrue(helper, cfg.protectionSeconds >= 0, "protectionSeconds sanitized");
		isTrue(helper, cfg.hardAdvancements != null && !cfg.hardAdvancements.isEmpty(), "hardAdvancements sanitized");
		isTrue(helper, cfg.allowedDomains != null && !cfg.allowedDomains.isEmpty(), "allowedDomains sanitized");
		isTrue(helper, cfg.defaultMode != null && !cfg.defaultMode.isBlank(), "defaultMode sanitized");
		helper.succeed();
	}

	/** Передача жизни выбывшему ставит newLifePulse, снимает eliminated и возвращает в SURVIVAL. */
	@GameTest
	public void reviveTransferSetsPulseAndSurvival(GameTestHelper helper) {
		ServerPlayer giver = player(helper);
		ServerPlayer target = player(helper);
		LivesManager.setLives(giver, 5, false);
		LivesManager.setLives(target, 0, false);
		LivesManager.eliminate(target);
		eq(helper, GameType.SPECTATOR, target.gameMode.getGameModeForPlayer(), "target starts eliminated in spectator");
		isTrue(helper, LivesManager.data(target).eliminated(), "eliminated flag set");
		int sent = LivesManager.transfer(giver, target, 2);
		eq(helper, 2, sent, "two lives transferred");
		eq(helper, 2, LivesManager.lives(target), "target received 2 lives");
		eq(helper, GameType.SURVIVAL, target.gameMode.getGameModeForPlayer(), "target returned to survival");
		isFalse(helper, LivesManager.data(target).eliminated(), "eliminated flag cleared");
		isTrue(helper, LivesManager.data(target).newLifePulse(), "newLifePulse set on receiver");
		helper.succeed();
	}

	/** Возврат из портала Энда (alive=true) не должен выдавать защиту после смерти. */
	@GameTest
	public void endPortalRespawnDoesNotGrantProtection(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 5, false);
		ServerPlayer r = NineLives.serverOf(p).getPlayerList()
				.respawn(p, true, Entity.RemovalReason.CHANGED_DIMENSION);
		isFalse(helper, LivesManager.isProtected(r), "End portal return must not grant death protection");
		eq(helper, 0L, LivesManager.data(r).protectionUntil(), "protectionUntil must stay 0");
		helper.succeed();
	}

	/** Выбывший игрок при входе с положительным protectionUntil получает protectionUntil == 0. */
	@GameTest
	public void eliminatedJoinClearsProtection(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		long future = LivesManager.worldTick(helper.getLevel().getServer()) + 200L;
		p.setAttached(Attachments.PLAYER_DATA, new PlayerData(0, Set.of(), 0, 0, true, future, false));
		LivesManager.onJoin(p);
		eq(helper, 0L, LivesManager.data(p).protectionUntil(), "eliminated join must zero protectionUntil");
		isFalse(helper, LivesManager.isProtected(p), "eliminated player must not be protected");
		helper.succeed();
	}

	/** Локализованный компонент режима не отдаёт сырой ключ ninelives.mode.*. */
	@GameTest
	public void modeSelectComponentIsLocalized(GameTestHelper helper) {
		var vanilla = ServerMessages.tr(com.reystin.ninelives.core.Mode.VANILLA.translationKey());
		var bc = ServerMessages.tr(com.reystin.ninelives.core.Mode.BACAP.translationKey());
		isFalse(helper, com.reystin.ninelives.core.Mode.VANILLA.translationKey().equals(vanilla.getString()),
				"vanilla mode component must not be raw key");
		isFalse(helper, com.reystin.ninelives.core.Mode.BACAP.translationKey().equals(bc.getString()),
				"bc mode component must not be raw key");
		helper.succeed();
	}

	/** В Tab имя живого игрока должно быть белым, а не наследовать красный цвет от глифа ♥. */
	@GameTest
	public void tabNamePlayerUsernameIsWhiteNotRed(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 9, false);
		var tab = ServerMessages.tabName(p);
		var siblings = tab.getSiblings();
		isTrue(helper, !siblings.isEmpty(), "tab name has siblings");
		var last = siblings.get(siblings.size() - 1);
		var color = last.getStyle().getColor();
		isTrue(helper, color != null && color.getValue() == 0xFFFFFF,
				"player name in tab must be explicitly WHITE, got " + color);
		helper.succeed();
	}

	/** BacapInstaller.enablePack честно возвращает false для отсутствующего пака (не рапортует ложный успех). */
	@GameTest
	public void bacapEnablePackRejectsMissingPack(GameTestHelper helper) {
		boolean enabled = com.reystin.ninelives.bacap.BacapInstaller
				.enablePack(helper.getLevel().getServer(), "nonexistent-bacap-pack.zip")
				.join();
		isFalse(helper, enabled, "enablePack must return false for a pack not in PackRepository");
		helper.succeed();
	}

	/** Выбор режима BACAP и вход хоста НЕ должны запускать скачивание без явного согласия пользователя (требование Modrinth). */
	@GameTest
	public void bacapModeActivationDoesNotAutoDownloadWithoutConsent(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer host = player(helper);
		server.getPlayerList().op(host.nameAndId());
		com.reystin.ninelives.bacap.BacapInstaller.resetSession();
		try {
			ModeManager.setMode(server, com.reystin.ninelives.core.Mode.BACAP);
			isFalse(helper, com.reystin.ninelives.bacap.BacapInstaller.isInstalling(),
					"ModeManager.setMode(BACAP) must NOT start downloading without explicit user consent");
			com.reystin.ninelives.bacap.BacapInstaller.ensureInstalled(server, host, new java.util.HashSet<>());
			isFalse(helper, com.reystin.ninelives.bacap.BacapInstaller.isInstalling(),
					"BacapInstaller.ensureInstalled on join must NOT start downloading without explicit user consent");
		} finally {
			ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		}
		helper.succeed();
	}

	// ===== 1.2.0: кастомные достижения, веха 50% (1❤), бейджи, выбор 100%, Эгида Мастера =====

	private static void awardAllCriteria(ServerPlayer p, AdvancementHolder h) {
		for (String criterion : h.value().criteria().keySet()) {
			p.getAdvancements().award(h, criterion);
		}
	}

	/** Собственные достижения ninelives:* загружаются, считаются в жизни, но не раздувают знаменатель режима. */
	@GameTest
	public void customAdvancementsCountedButExcludedFromModeDenominator(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 9, false);

		AdvancementHolder custom = holder(helper, "ninelives:share_heart");
		var before = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(p);
		int countedBefore = LivesManager.data(p).counted().size();

		awardAllCriteria(p, custom);

		var after = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(p);
		eq(helper, before.total(), after.total(), "custom advancement must not inflate mode total");
		eq(helper, before.done(), after.done(), "custom advancement must not count toward mode done");
		isTrue(helper, LivesManager.data(p).counted().contains("ninelives:share_heart"),
				"custom advancement must be counted toward periodic life counter");
		isTrue(helper, LivesManager.data(p).counted().size() > countedBefore, "counted size increased");
		helper.succeed();
	}

	/** На 50% достижений активного режима максимум здоровья однократно растёт до 2.0 HP (1 целое сердце). */
	@GameTest
	public void fiftyPercentUnlocksFullHeartOnce(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 9, false);
		com.reystin.ninelives.core.HealthEnforcer.enforce(p);
		eq(helper, 1.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "starts at 0.5 heart (1.0 HP)");

		var allVanilla = new java.util.ArrayList<AdvancementHolder>();
		for (AdvancementHolder h : server.getAdvancements().getAllAdvancements()) {
			if (AdvancementCounter.isCountable(h.value())
					&& AdvancementCounter.isModeNamespace(com.reystin.ninelives.core.Mode.VANILLA, h.id())) {
				allVanilla.add(h);
			}
		}
		int half = (allVanilla.size() + 1) / 2;
		for (int i = 0; i < half; i++) {
			awardAllCriteria(p, allVanilla.get(i));
		}
		com.reystin.ninelives.advancement.NineLivesAdvancements.evaluateMilestones(p);

		PlayerData data = LivesManager.data(p);
		isTrue(helper, data.fullHeartUnlocked(), "50% must unlock full heart");
		eq(helper, 2.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "50% max health must be 2.0 HP");
		isTrue(helper, data.unlockedBadges().contains(com.reystin.ninelives.core.Badge.TIER_20.id), "tier_20 unlocked");
		isTrue(helper, data.unlockedBadges().contains(com.reystin.ninelives.core.Badge.TIER_40.id), "tier_40 unlocked");
		isTrue(helper, p.getAdvancements().getOrStartProgress(holder(helper, "ninelives:progress_20")).isDone(), "progress_20 done");
		isTrue(helper, p.getAdvancements().getOrStartProgress(holder(helper, "ninelives:progress_40")).isDone(), "progress_40 done");
		helper.succeed();
	}

	/** Спасение тотемом бессмертия открывает достижение ninelives:cheated_death и бейдж cheated_death. */
	@GameTest(maxTicks = 400)
	public void totemSaveGrantsCheatedDeathAndBadge(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 5, false);
		p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		whenLoaded(helper, p)
				.thenExecute(() -> {
					p.hurtServer(p.level(), fatal(p), 1000.0F);
					isFalse(helper, p.isDeadOrDying(), "totem must save player");
					isTrue(helper, p.getAdvancements().getOrStartProgress(holder(helper, "ninelives:cheated_death")).isDone(),
							"totem save must grant ninelives:cheated_death");
					isTrue(helper, LivesManager.data(p).unlockedBadges().contains(com.reystin.ninelives.core.Badge.CHEATED_DEATH.id),
							"totem save must unlock cheated_death badge");
				})
				.thenSucceed();
	}

	/** Простой режим (OPTED_OUT): 20 HP, нет потери жизней, ванильное имя в Tab, передача запрещена. */
	@GameTest
	public void optedOutCompletelyDisablesMod(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ServerPlayer other = player(helper);
		LivesManager.setLives(p, 5, false);
		LivesManager.setLives(other, 5, false);

		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.OPTED_OUT);
		com.reystin.ninelives.core.HealthEnforcer.enforce(p);

		eq(helper, com.reystin.ninelives.core.CompletionState.OPTED_OUT, LivesManager.data(p).completion(), "state is OPTED_OUT");
		eq(helper, 20.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "opted-out health restored to 20.0");
		eq(helper, p.getName().getString(), ServerMessages.tabName(p).getString(), "opted-out tabName is pure vanilla name");

		LivesManager.onDeath(p);
		eq(helper, 5, LivesManager.lives(p), "opted-out death must not spend lives");
		isFalse(helper, LivesManager.data(p).eliminated(), "opted-out death must not eliminate");
		eq(helper, -1, LivesManager.transfer(p, other, 1), "opted-out player cannot transfer lives");
		eq(helper, -1, LivesManager.transfer(other, p, 1), "cannot transfer lives to opted-out player");
		helper.succeed();
	}

	/** Мастер пол-сердца: 1.0 HP, +12% скорость и копание, ∞ жизни, Корона Мастера и Эгида Мастера. */
	@GameTest
	public void masterHalfHeartInfiniteLivesAegisAndBonuses(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 1, false);
		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.MASTER_HALF_HEART);
		com.reystin.ninelives.core.HealthEnforcer.enforce(p);

		eq(helper, 1.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "master returns to pure 1.0 HP");
		isTrue(helper, p.getAttribute(Attributes.MOVEMENT_SPEED)
				.hasModifier(com.reystin.ninelives.core.HealthEnforcer.MASTER_SPEED_ID), "master +12% movement speed");
		isTrue(helper, p.getAttribute(Attributes.BLOCK_BREAK_SPEED)
				.hasModifier(com.reystin.ninelives.core.HealthEnforcer.MASTER_MINING_ID), "master +12% mining speed");
		eq(helper, com.reystin.ninelives.core.Badge.TIER_100.id, LivesManager.data(p).activeBadge(), "master equips crown badge");
		isTrue(helper, ServerMessages.tabName(p).getString().contains("♥∞"), "master tab shows ♥∞");

		// Эгида Мастера поглощает первый обычный удар и ставит кулдаун 60с.
		var hitSource = helper.getLevel().damageSources().wither();
		isTrue(helper, LivesManager.tryAbsorbWithAegis(p, hitSource, 1.0F), "aegis absorbs first hit");
		isTrue(helper, LivesManager.data(p).aegisReadyAt() > LivesManager.worldTick(helper.getLevel().getServer()),
				"aegis enters 60s cooldown");
		isFalse(helper, LivesManager.tryAbsorbWithAegis(p, hitSource, 1.0F), "aegis does not absorb while on cooldown");

		// Смерть в Мастере не тратит жизни и не переводит в спектатор.
		LivesManager.onDeath(p);
		eq(helper, 1, LivesManager.lives(p), "master death does not decrement lives");
		isFalse(helper, LivesManager.data(p).eliminated(), "master is never eliminated");
		helper.succeed();
	}

	/** Передача жизни оживляемому наблюдателю открывает share_heart, second_wind и бейдж heartkeeper. */
	@GameTest
	public void transferReviveGrantsCustomAdvancementsAndHeartkeeper(GameTestHelper helper) {
		ServerPlayer giver = player(helper);
		ServerPlayer target = player(helper);
		LivesManager.setLives(giver, 5, false);
		LivesManager.setLives(target, 0, false);
		LivesManager.eliminate(target);

		int sent = LivesManager.transfer(giver, target, 1);
		eq(helper, 1, sent, "transferred 1 life");
		isTrue(helper, giver.getAdvancements().getOrStartProgress(holder(helper, "ninelives:share_heart")).isDone(),
				"giver gets ninelives:share_heart");
		isTrue(helper, giver.getAdvancements().getOrStartProgress(holder(helper, "ninelives:second_wind")).isDone(),
				"giver gets ninelives:second_wind");
		isTrue(helper, LivesManager.data(giver).unlockedBadges().contains(com.reystin.ninelives.core.Badge.HEARTKEEPER.id),
				"giver unlocks heartkeeper badge");
		helper.succeed();
	}

	/** Выбор бейджа проверяет разблокировку, обновляет Tab и корректно снимается через none/"". */
	@GameTest
	public void badgeSelectionValidatesUnlockStateAndUpdatesTab(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 9, false);

		isFalse(helper, LivesManager.setActiveBadge(p, com.reystin.ninelives.core.Badge.DRAGON_SLAYER.id),
				"locked badge must be rejected");
		isTrue(helper, com.reystin.ninelives.advancement.NineLivesAdvancements
				.unlockBadge(p, com.reystin.ninelives.core.Badge.DRAGON_SLAYER), "unlocking dragon_slayer succeeds");
		eq(helper, com.reystin.ninelives.core.Badge.DRAGON_SLAYER.id, LivesManager.data(p).activeBadge(),
				"first unlocked badge auto-equips");
		isTrue(helper, ServerMessages.tabName(p).getString().contains(com.reystin.ninelives.core.Badge.DRAGON_SLAYER.vanillaGlyph),
				"vanilla tabName shows unlocked badge glyph");

		isTrue(helper, LivesManager.setActiveBadge(p, "none"), "none clears active badge");
		eq(helper, "", LivesManager.data(p).activeBadge(), "active badge cleared");
		helper.succeed();
	}

	/** Старые playerdata-сохранения 1.0.0/1.1.0 (7 полей) десериализуются с безопасными дефолтами 1.2.0. */
	@GameTest
	public void legacyPlayerDataCodecMigration(GameTestHelper helper) {
		com.google.gson.JsonObject json = new com.google.gson.JsonObject();
		json.addProperty("lives", 14);
		com.google.gson.JsonArray counted = new com.google.gson.JsonArray();
		counted.add("minecraft:story/root");
		json.add("counted", counted);
		json.addProperty("periodic_vanilla", 7);
		json.addProperty("periodic_bacap", 2);
		json.addProperty("eliminated", false);
		json.addProperty("protection_until", 0L);
		json.addProperty("new_life_pulse", true);

		var parsed = PlayerData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		eq(helper, 14, parsed.lives(), "legacy lives preserved");
		eq(helper, 7, parsed.periodicVanilla(), "legacy periodicVanilla preserved");
		eq(helper, com.reystin.ninelives.core.CompletionState.ACTIVE, parsed.completion(), "defaults to ACTIVE");
		isFalse(helper, parsed.fullHeartUnlocked(), "defaults fullHeartUnlocked=false");
		isFalse(helper, parsed.completionPrompted(), "defaults completionPrompted=false");
		eq(helper, "", parsed.activeBadge(), "defaults activeBadge empty");
		eq(helper, 0, parsed.unlockedBadges().size(), "defaults unlockedBadges empty");
		eq(helper, 0L, parsed.aegisReadyAt(), "defaults aegisReadyAt=0");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.DEFAULT, parsed.badgeStyle(), "defaults badgeStyle");
		helper.succeed();
	}

	/** В простом режиме (OPTED_OUT) новые достижения не начисляют жизни и не меняют счётчики. */
	@GameTest
	public void optedOutIgnoresAdvancementAwards(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ModeManager.setMode(helper.getLevel().getServer(), com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 5, false);
		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.OPTED_OUT);

		AdvancementHolder dragon = holder(helper, "minecraft:end/kill_dragon");
		awardAllCriteria(p, dragon);

		eq(helper, 5, LivesManager.lives(p), "opted-out player must not gain lives from advancements");
		isFalse(helper, LivesManager.data(p).counted().contains("minecraft:end/kill_dragon"),
				"opted-out player must not record counted advancements");
		isFalse(helper, LivesManager.data(p).unlockedBadges().contains(com.reystin.ninelives.core.Badge.DRAGON_SLAYER.id),
				"opted-out player must not unlock badges");
		helper.succeed();
	}

	/** Возврат из MASTER_HALF_HEART в ACTIVE снимает +12% модификаторы и возвращает 2.0 HP при 50%. */
	@GameTest
	public void masterToActiveRemovesModifiersAndRestoresHealthCap(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 9, false);
		p.modifyAttached(Attachments.PLAYER_DATA, d -> d.withFullHeartUnlocked(true));
		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.MASTER_HALF_HEART);
		com.reystin.ninelives.core.HealthEnforcer.enforce(p);
		eq(helper, 1.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "master is 1.0 HP");
		isTrue(helper, p.getAttribute(Attributes.MOVEMENT_SPEED)
				.hasModifier(com.reystin.ninelives.core.HealthEnforcer.MASTER_SPEED_ID), "master has speed bonus");

		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.ACTIVE);
		com.reystin.ninelives.core.HealthEnforcer.enforce(p);
		eq(helper, 2.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "active restores 2.0 HP when fullHeartUnlocked");
		isFalse(helper, p.getAttribute(Attributes.MOVEMENT_SPEED)
				.hasModifier(com.reystin.ninelives.core.HealthEnforcer.MASTER_SPEED_ID), "speed bonus removed");
		isFalse(helper, p.getAttribute(Attributes.BLOCK_BREAK_SPEED)
				.hasModifier(com.reystin.ninelives.core.HealthEnforcer.MASTER_MINING_ID), "mining bonus removed");
		helper.succeed();
	}

	/** Эгида Мастера пропускает урон пустоты (/kill) и сбрасывает кулдаун при возрождении. */
	@GameTest
	public void aegisBypassedByVoidAndResetOnRespawn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.MASTER_HALF_HEART);

		var voidSource = helper.getLevel().damageSources().fellOutOfWorld();
		isFalse(helper, LivesManager.tryAbsorbWithAegis(p, voidSource, 10.0F),
				"void / BYPASSES_INVULNERABILITY must bypass Aegis");
		eq(helper, 0L, LivesManager.data(p).aegisReadyAt(), "void damage must not consume Aegis cooldown");

		isTrue(helper, LivesManager.tryAbsorbWithAegis(p, helper.getLevel().damageSources().wither(), 1.0F),
				"normal hit triggers Aegis cooldown");
		isTrue(helper, LivesManager.data(p).aegisReadyAt() > 0L, "cooldown active");

		LivesManager.onRespawn(p);
		eq(helper, 0L, LivesManager.data(p).aegisReadyAt(), "respawn resets Aegis cooldown");
		helper.succeed();
	}

	/** В смешанном мультиплеере Tab зависит от ЗРИТЕЛЯ: ванильный видит глиф, модовый — отступ под спрайт. */
	@GameTest
	public void tabNamePerViewerModdedVsVanilla(GameTestHelper helper) {
		ServerPlayer target = player(helper);
		LivesManager.setLives(target, 9, false);
		com.reystin.ninelives.advancement.NineLivesAdvancements
				.unlockBadge(target, com.reystin.ninelives.core.Badge.TIER_100);
		// Даже если сам target модовый, ванильный зритель ДОЛЖЕН видеть глиф короны.
		target.setAttached(Attachments.MODDED_CLIENT, Boolean.TRUE);

		String forVanilla = ServerMessages.tabName(target, false).getString();
		String forModded = ServerMessages.tabName(target, true).getString();
		isTrue(helper, forVanilla.contains(com.reystin.ninelives.core.Badge.TIER_100.vanillaGlyph),
				"vanilla viewer must see badge Unicode glyph even for modded target");
		isFalse(helper, forModded.contains(com.reystin.ninelives.core.Badge.TIER_100.vanillaGlyph),
				"modded viewer must not see duplicate Unicode glyph");
		isTrue(helper, forModded.endsWith("   "),
				"modded viewer receives 3-space reservation for animated 9x9 sprite");
		helper.succeed();
	}

	/** На 100% достижений промпт выбора выставляется ровно один раз (идемпотентно). */
	@GameTest
	public void completionPromptFiresOnceAtHundredPercent(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 9, false);

		for (AdvancementHolder h : server.getAdvancements().getAllAdvancements()) {
			if (AdvancementCounter.isCountable(h.value())
					&& AdvancementCounter.isModeNamespace(com.reystin.ninelives.core.Mode.VANILLA, h.id())) {
				awardAllCriteria(p, h);
			}
		}
		com.reystin.ninelives.advancement.NineLivesAdvancements.evaluateMilestones(p);
		isTrue(helper, LivesManager.data(p).completionPrompted(), "100% sets completionPrompted");
		isTrue(helper, LivesManager.data(p).unlockedBadges().contains(com.reystin.ninelives.core.Badge.TIER_100.id),
				"100% unlocks tier_100 crown");
		isTrue(helper, p.getAdvancements().getOrStartProgress(holder(helper, "ninelives:progress_100")).isDone(),
				"100% grants ninelives:progress_100");
		isTrue(helper, LivesManager.canSwitchMastery(p), "player can switch mastery after 100%");
		helper.succeed();
	}

	/** Команда /ninelives progress <0..100> точно выставляет процент достижений, вехи 50%/100% и откатывает назад. */
	@GameTest
	public void progressPercentCommandGrantsRevokesAndTriggersMilestones(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 9, false);
		var src = server.createCommandSourceStack()
				.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);

		com.reystin.ninelives.command.NinelivesCommand.setProgressPercent(src, p, 50);
		var mp50 = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(p);
		isTrue(helper, mp50.percent() >= 50 && mp50.percent() <= 51, "progress 50 sets ~50%, got " + mp50.percent());
		isTrue(helper, LivesManager.data(p).fullHeartUnlocked(), "progress 50 unlocks 1 full heart");
		eq(helper, 2.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "progress 50 sets 2.0 HP");
		isFalse(helper, LivesManager.data(p).completionPrompted(), "50% must not fire 100% prompt");

		com.reystin.ninelives.command.NinelivesCommand.setProgressPercent(src, p, 100);
		var mp100 = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(p);
		eq(helper, mp100.total(), mp100.done(), "progress 100 completes all mode advancements");
		isTrue(helper, LivesManager.data(p).completionPrompted(), "progress 100 triggers completion prompt");
		isTrue(helper, p.getAdvancements().getOrStartProgress(holder(helper, "ninelives:progress_100")).isDone(),
				"progress 100 grants ninelives:progress_100");

		// Откат до 0% и повторное 100% с уже заполненным data.counted() тоже должны сработать!
		com.reystin.ninelives.command.NinelivesCommand.setProgressPercent(src, p, 0);
		var mp0 = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(p);
		eq(helper, 0, mp0.done(), "progress 0 revokes all mode advancements");
		isFalse(helper, LivesManager.data(p).completionPrompted(), "progress 0 resets completionPrompted");
		isFalse(helper, LivesManager.data(p).fullHeartUnlocked(), "progress 0 resets fullHeartUnlocked");
		eq(helper, 1.0, p.getAttribute(Attributes.MAX_HEALTH).getValue(), "progress 0 restores 1.0 HP");

		// Повторное достижение 100% (все id уже в counted!) всё равно должно триггернуть финальный выбор.
		com.reystin.ninelives.command.NinelivesCommand.setProgressPercent(src, p, 100);
		isTrue(helper, LivesManager.data(p).completionPrompted(),
				"re-reaching 100% with already-counted advancements still triggers completion choice");
		helper.succeed();
	}

	/** Повторная выдача уже засчитанного достижения (через revoke + award) всё равно оценивает вехи и 100%. */
	@GameTest
	public void regrantingCountedAdvancementStillTriggersHundredPercent(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		ModeManager.setMode(server, com.reystin.ninelives.core.Mode.VANILLA);
		LivesManager.setLives(p, 9, false);

		AdvancementHolder last = null;
		for (AdvancementHolder h : server.getAdvancements().getAllAdvancements()) {
			if (AdvancementCounter.isCountable(h.value())
					&& AdvancementCounter.isModeNamespace(com.reystin.ninelives.core.Mode.VANILLA, h.id())) {
				awardAllCriteria(p, h);
				last = h;
			}
		}
		isTrue(helper, last != null, "found vanilla advancement");
		// Откатываем последний и сбрасываем completionPrompted, оставляя id в counted (имитация revoke + grant).
		for (String c : last.value().criteria().keySet()) {
			p.getAdvancements().revoke(last, c);
		}
		p.modifyAttached(Attachments.PLAYER_DATA, d -> d.withCompletionPrompted(false));
		int livesBefore = LivesManager.lives(p);

		// Повторная выдача: жизнь не дублируется, но 100% промпт ОБЯЗАН сработать!
		awardAllCriteria(p, last);
		eq(helper, livesBefore, LivesManager.lives(p), "re-granted advancement must not award duplicate life");
		isTrue(helper, LivesManager.data(p).completionPrompted(),
				"re-granted final advancement must still trigger 100% completion choice");
		helper.succeed();
	}

	/** Ни одна пользовательская подсказка в EN/RU lang-файлах не должна содержать команду /ninelives. */
	@GameTest
	public void userFacingHintsContainNoSlashCommandText(GameTestHelper helper) {
		String[] keys = {
				"ninelives.msg.eliminated",
				"ninelives.msg.completion_opted_out",
				"ninelives.observer.subtitle",
				"ninelives.observer.banner",
				"ninelives.cmd.datapack_missing"
		};
		String prevLang = NineLives.config().chatLanguage;
		try {
			for (String lang : new String[]{"en", "ru"}) {
				NineLives.config().chatLanguage = lang;
				for (String key : keys) {
					String text = com.reystin.ninelives.config.L10n.fallback(key);
					isFalse(helper, text.contains("/ninelives"),
							lang + " hint '" + key + "' must not contain /ninelives, got: " + text);
				}
			}
		} finally {
			NineLives.config().chatLanguage = prevLang;
		}
		helper.succeed();
	}

	/** BadgeStyle.sanitized() жёстко зажимает NaN/Inf/экстремальные значения и неизвестные ID. */
	@GameTest
	public void badgeStyleSanitizationClampsHostileValues(GameTestHelper helper) {
		var bad = new com.reystin.ninelives.core.BadgeStyle(
				null, null, Float.NaN, 999.0f, Float.NEGATIVE_INFINITY, false).sanitized();
		eq(helper, com.reystin.ninelives.core.BadgeStyle.Position.ABOVE_HEAD, bad.position(), "null position defaults");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, bad.effect(), "null effect defaults");
		eq(helper, 0.0f, bad.heightOffset(), "NaN height defaults to 0");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.MAX_SCALE, bad.scale(), "huge scale clamped to 1.50");
		eq(helper, 1.0f, bad.spinSpeed(), "infinite spin defaults to 1.0");
		isFalse(helper, bad.glow(), "glow flag preserved");

		var low = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.BACK_HALO,
				com.reystin.ninelives.core.BadgeStyle.Effect.NONE, -50f, -2f, -3f, true).sanitized();
		eq(helper, com.reystin.ninelives.core.BadgeStyle.MIN_HEIGHT, low.heightOffset(), "low height clamped to -0.30");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.MIN_SCALE, low.scale(), "low scale clamped to 0.60");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.MIN_SPIN, low.spinSpeed(), "negative spin clamped to 0.0");

		eq(helper, com.reystin.ninelives.core.BadgeStyle.Position.ABOVE_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Position.byId("bogus"), "unknown pos falls back");
		eq(helper, com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES,
				com.reystin.ninelives.core.BadgeStyle.Effect.byWireId(99), "unknown wireId falls back");
		helper.succeed();
	}

	/** Настройка стиля 3D-бейджа сохраняется в PlayerData, переживает кодек и отклоняется в OPTED_OUT. */
	@GameTest
	public void badgeStylePersistenceAndOptedOutGuard(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 9, false);
		var custom = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.SHOULDER_RIGHT,
				com.reystin.ninelives.core.BadgeStyle.Effect.HALO_RING, 0.25f, 1.25f, 1.75f, false);
		isTrue(helper, LivesManager.setBadgeStyle(p, custom), "active player can set badge style");
		eq(helper, custom, LivesManager.data(p).badgeStyle(), "style saved on PlayerData");

		var encoded = PlayerData.CODEC.encodeStart(JsonOps.INSTANCE, LivesManager.data(p)).getOrThrow();
		var decoded = PlayerData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		eq(helper, custom, decoded.badgeStyle(), "PlayerData codec preserves badgeStyle");

		LivesManager.setCompletionState(p, com.reystin.ninelives.core.CompletionState.OPTED_OUT);
		isFalse(helper, LivesManager.setBadgeStyle(p, com.reystin.ninelives.core.BadgeStyle.DEFAULT),
				"opted-out player cannot mutate badgeStyle");
		helper.succeed();
	}

	/** Старый клиентский конфиг без overheadBadges десериализуется с overheadBadges = true. */
	@GameTest
	public void legacyClientConfigDefaultsOverheadBadgesTrue(GameTestHelper helper) {
		var parsed = com.reystin.ninelives.config.NLClientConfig.fromJson("{\"hudEnabled\":true,\"animations\":false}");
		isTrue(helper, parsed.overheadBadges, "legacy client config missing overheadBadges defaults to true");
		isFalse(helper, parsed.animations, "existing fields still respected");
		helper.succeed();
	}

	/** Стиль 3D-бейджа попадает в SyncPayload и BadgesSyncPayload, проходит StreamCodec и исключается для OPTED_OUT. */
	@GameTest
	public void badgeStyleSyncPayloadsAndOptedOutExclusion(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer a = player(helper);
		ServerPlayer b = player(helper);
		LivesManager.setLives(a, 9, false);
		LivesManager.setLives(b, 9, false);
		com.reystin.ninelives.advancement.NineLivesAdvancements.unlockBadge(a, com.reystin.ninelives.core.Badge.TIER_100);
		com.reystin.ninelives.advancement.NineLivesAdvancements.unlockBadge(b, com.reystin.ninelives.core.Badge.DRAGON_SLAYER);

		var custom = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ORBIT_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.ORBIT_RUNES, 0.35f, 1.30f, 2.0f, false);
		isTrue(helper, LivesManager.setBadgeStyle(a, custom), "a sets custom style");
		LivesManager.setCompletionState(b, com.reystin.ninelives.core.CompletionState.OPTED_OUT);

		var sync = ServerMessages.buildSync(a);
		eq(helper, custom, sync.badgeStyle(), "SyncPayload carries custom badgeStyle");

		var badgesSync = com.reystin.ninelives.core.Net.buildBadgesSync(server);
		eq(helper, custom, badgesSync.playerBadgeStyles().get(a.getUUID()), "BadgesSyncPayload carries a's custom style");
		isFalse(helper, badgesSync.playerBadgeStyles().containsKey(b.getUUID()), "OPTED_OUT player excluded from playerBadgeStyles");

		var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess());
		try {
			var hostile = new com.reystin.ninelives.core.BadgeStyle(
					com.reystin.ninelives.core.BadgeStyle.Position.BACK_HALO,
					com.reystin.ninelives.core.BadgeStyle.Effect.HALO_RING, 99f, -5f, Float.NaN, true);
			com.reystin.ninelives.net.PayloadTypes.SetBadgeStylePayload.CODEC.encode(
					buf, new com.reystin.ninelives.net.PayloadTypes.SetBadgeStylePayload(hostile));
			var decodedSet = com.reystin.ninelives.net.PayloadTypes.SetBadgeStylePayload.CODEC.decode(buf);
			eq(helper, com.reystin.ninelives.core.BadgeStyle.MAX_HEIGHT, decodedSet.style().heightOffset(), "wire height clamped");
			eq(helper, com.reystin.ninelives.core.BadgeStyle.MIN_SCALE, decodedSet.style().scale(), "wire scale clamped");
			eq(helper, 1.0f, decodedSet.style().spinSpeed(), "wire NaN spin defaults");

			com.reystin.ninelives.net.PayloadTypes.SyncPayload.CODEC.encode(buf, sync);
			var decodedSync = com.reystin.ninelives.net.PayloadTypes.SyncPayload.CODEC.decode(buf);
			eq(helper, custom, decodedSync.badgeStyle(), "SyncPayload wire roundtrip preserves badgeStyle");

			com.reystin.ninelives.net.PayloadTypes.BadgesSyncPayload.CODEC.encode(buf, badgesSync);
			var decodedBadges = com.reystin.ninelives.net.PayloadTypes.BadgesSyncPayload.CODEC.decode(buf);
			eq(helper, custom, decodedBadges.playerBadgeStyles().get(a.getUUID()), "BadgesSyncPayload wire roundtrip preserves style");
		} finally {
			buf.release();
		}
		helper.succeed();
	}

	/** Сдвиг ника над головой зависит от позиции, масштаба и смещения по высоте, никогда не уходя в минус. */
	@GameTest
	public void badgeStyleNametagLiftRespectsPositionScaleAndHeight(GameTestHelper helper) {
		double defLift = com.reystin.ninelives.core.BadgeStyle.DEFAULT.nametagLift();
		isTrue(helper, defLift >= 0.50 && defLift <= 0.56, "default ABOVE_HEAD lift ~0.52, got " + defLift);

		double maxLift = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ABOVE_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, 0.60f, 1.50f, 1.0f, true).nametagLift();
		isTrue(helper, maxLift > 1.30 && maxLift > defLift, "tall/large ABOVE_HEAD lift scales up, got " + maxLift);

		double lowLift = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ABOVE_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.NONE, -0.30f, 0.60f, 0.0f, false).nametagLift();
		isTrue(helper, lowLift >= 0.28, "small/low ABOVE_HEAD keeps minimum clearance, got " + lowLift);

		double shoulderLift = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.SHOULDER_RIGHT,
				com.reystin.ninelives.core.BadgeStyle.Effect.HALO_RING, 0.60f, 1.50f, 1.0f, true).nametagLift();
		eq(helper, 0.0, shoulderLift, "SHOULDER_RIGHT does not lift nametag");

		double backLift = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.BACK_HALO,
				com.reystin.ninelives.core.BadgeStyle.Effect.ORBIT_RUNES, 0.60f, 1.50f, 1.0f, true).nametagLift();
		eq(helper, 0.0, backLift, "BACK_HALO does not lift nametag");

		double orbitLow = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ORBIT_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, 0.0f, 1.0f, 1.0f, true).nametagLift();
		eq(helper, 0.0, orbitLow, "ORBIT_HEAD at height 0 does not lift nametag");

		double orbitHigh = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ORBIT_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, 0.60f, 1.0f, 1.0f, true).nametagLift();
		isTrue(helper, orbitHigh > 0.35, "raised ORBIT_HEAD lifts nametag, got " + orbitHigh);

		double orbitScaledMid = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ORBIT_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, 0.15f, 1.50f, 1.0f, true).nametagLift();
		isTrue(helper, orbitScaledMid >= 0.18, "large ORBIT_HEAD at height 0.15 must lift nametag, got " + orbitScaledMid);

		double orbitScaledMax = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.ORBIT_HEAD,
				com.reystin.ninelives.core.BadgeStyle.Effect.SPARKLES, 0.60f, 1.50f, 1.0f, true).nametagLift();
		isTrue(helper, orbitScaledMax >= 0.60, "large ORBIT_HEAD at max height must clear badge top, got " + orbitScaledMax);
		helper.succeed();
	}

	/** Повторная установка того же BadgeStyle пропускает рассылку, а частые C2S-пакеты ограничиваются rate-limit. */
	@GameTest
	public void badgeStyleNoOpDedupAndC2sRateLimit(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		LivesManager.setLives(p, 9, false);
		var custom = new com.reystin.ninelives.core.BadgeStyle(
				com.reystin.ninelives.core.BadgeStyle.Position.BACK_HALO,
				com.reystin.ninelives.core.BadgeStyle.Effect.HALO_RING, 0.10f, 1.20f, 1.50f, true);

		isTrue(helper, LivesManager.applyBadgeStyleChanged(p, custom), "first mutation reports changed=true");
		isFalse(helper, LivesManager.applyBadgeStyleChanged(p, custom), "identical style short-circuits as changed=false");

		java.util.UUID id = p.getUUID();
		isTrue(helper, com.reystin.ninelives.core.CommonEvents.tryConsumeBadgeStyleCooldown(id, 100L),
				"first packet accepted");
		isFalse(helper, com.reystin.ninelives.core.CommonEvents.tryConsumeBadgeStyleCooldown(id, 101L),
				"immediate burst packet rejected within cooldown");
		isTrue(helper, com.reystin.ninelives.core.CommonEvents.tryConsumeBadgeStyleCooldown(id, 104L),
				"packet accepted once cooldown expires");
		helper.succeed();
	}

	/** Математика 3D VFX: динамический наклон, фаза/высота/масштаб всплывающих искр и тонировка bloom. */
	@GameTest
	public void badgeVfxMathTiltSparklesAndGlowTint(GameTestHelper helper) {
		float staticX = com.reystin.ninelives.core.BadgeVfxMath.tiltXDeg(123.4f, false);
		float staticZ = com.reystin.ninelives.core.BadgeVfxMath.tiltZDeg(123.4f, false);
		eq(helper, staticX, com.reystin.ninelives.core.BadgeVfxMath.tiltXDeg(0.0f, false), "static tiltX must stay constant");
		eq(helper, staticZ, com.reystin.ninelives.core.BadgeVfxMath.tiltZDeg(999.0f, false), "static tiltZ must stay constant");

		boolean xMoved = false;
		boolean zMoved = false;
		float firstX = com.reystin.ninelives.core.BadgeVfxMath.tiltXDeg(0.0f, true);
		float firstZ = com.reystin.ninelives.core.BadgeVfxMath.tiltZDeg(0.0f, true);
		for (int t = 0; t <= 120; t += 5) {
			float tx = com.reystin.ninelives.core.BadgeVfxMath.tiltXDeg(t, true);
			float tz = com.reystin.ninelives.core.BadgeVfxMath.tiltZDeg(t, true);
			isTrue(helper, Math.abs(tx) <= 6.0f, "tiltX must stay within +-6 deg, got " + tx);
			isTrue(helper, Math.abs(tz) <= 6.0f, "tiltZ must stay within +-6 deg, got " + tz);
			if (Math.abs(tx - firstX) > 1.0f) xMoved = true;
			if (Math.abs(tz - firstZ) > 1.0f) zMoved = true;
		}
		isTrue(helper, xMoved && zMoved, "animated tilt must oscillate on both X and Z");

		// Всплывающие SPARKLES: фаза в [0,1), движение снизу вверх (-Y вверх), масштаб 0->1->0, статика при spin=0.
		for (int i = 0; i < 5; i++) {
			float frozenA = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(0.0f, i, 5, true, 0.0f);
			float frozenB = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(250.0f, i, 5, true, 0.0f);
			float noAnim = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(250.0f, i, 5, false, 1.5f);
			eq(helper, frozenA, frozenB, "sparkle phase must freeze when spinSpeed == 0");
			eq(helper, frozenA, noAnim, "sparkle phase must freeze when animations == false");
			isTrue(helper, frozenA >= 0.0f && frozenA < 1.0f, "frozen phase in [0,1)");
			isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.sparkleScale(frozenA) > 0.25f,
					"frozen sparkles must remain visible, phase=" + frozenA);

			float negPhase = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(-42.0f, i, 5, true, 1.0f);
			isTrue(helper, negPhase >= 0.0f && negPhase < 1.0f, "negative time wraps cleanly into [0,1)");
		}

		float p0 = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(0.0f, 0, 5, true, 1.0f);
		float p1 = com.reystin.ninelives.core.BadgeVfxMath.sparklePhase(10.0f, 0, 5, true, 1.0f);
		isTrue(helper, p1 > p0 + 0.30f && p1 < p0 + 0.40f, "phase advances by ~0.035/tick, delta=" + (p1 - p0));

		float yLow = com.reystin.ninelives.core.BadgeVfxMath.sparkleYOffset(0.1f);
		float yHigh = com.reystin.ninelives.core.BadgeVfxMath.sparkleYOffset(0.9f);
		isTrue(helper, yHigh < yLow, "sparkle must rise upward (-Y is up in ModelPart space)");

		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.sparkleScale(0.0f) < 0.01f, "scale starts at 0");
		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.sparkleScale(0.5f) > 0.99f, "scale peaks at 1 mid-rise");
		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.sparkleScale(1.0f) < 0.01f, "scale fades to 0 at top");

		eq(helper, 0x5CFFD980, com.reystin.ninelives.core.BadgeVfxMath.glowTintArgb(0xFFFFD980, 0x5C),
				"glowTintArgb preserves RGB and applies alpha");
		eq(helper, 0x00112233, com.reystin.ninelives.core.BadgeVfxMath.glowTintArgb(0xFF112233, -20),
				"glowTintArgb clamps negative alpha to 0");
		eq(helper, 0xFF112233, com.reystin.ninelives.core.BadgeVfxMath.glowTintArgb(0x10112233, 999),
				"glowTintArgb clamps overflow alpha to 255");
		helper.succeed();
	}

	/** Фиксы финального ревью: анти-z-fighting стыков нимба, billboard для Dinnerbone/GUI и заморозка при spinSpeed == 0. */
	@GameTest
	public void badgeVfxMathReviewFixesHaloStaggerBillboardAndSpinFreeze(GameTestHelper helper) {
		// 1. Все 8 соседних сегментов нимба (включая стык 7 -> 0) имеют строго разную высоту по Y (нет coplanar z-fighting).
		for (int i = 0; i < 8; i++) {
			float curr = com.reystin.ninelives.core.BadgeVfxMath.haloSegmentHalfHeightStagger(i);
			float next = com.reystin.ninelives.core.BadgeVfxMath.haloSegmentHalfHeightStagger((i + 1) % 8);
			isTrue(helper, Math.abs(curr - next) >= 0.01f,
					"adjacent halo segments " + i + " and " + ((i + 1) % 8) + " must not be coplanar");
			isTrue(helper, curr >= 0.0f && curr <= 0.05f, "stagger stays imperceptibly small, got " + curr);
		}

		// 2. Определение 3D-мира vs GUI-портрета работает и для обычных игроков, и для Dinnerbone/Grumm (isUpsideDown).
		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.isWorldBillboard(-0.69f, false),
				"normal world player uses camera billboard");
		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.isWorldBillboard(0.69f, true),
				"upside-down Dinnerbone world player still uses camera billboard");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.isWorldBillboard(0.69f, false),
				"normal InventoryScreen GUI portrait stays screen-aligned");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.isWorldBillboard(-0.69f, true),
				"upside-down Dinnerbone InventoryScreen GUI portrait stays screen-aligned");

		// 3. Внутренние анимации рига замораживаются при spinSpeed == 0 или выключенных анимациях.
		isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.shouldAnimate(true, 1.0f), "animates when enabled and spin > 0");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.shouldAnimate(true, 0.0f), "freezes when spinSpeed == 0");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.shouldAnimate(false, 1.5f), "freezes when animations == false");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.shouldAnimate(true, Float.NaN), "NaN spinSpeed freezes safely");
		isFalse(helper, com.reystin.ninelives.core.BadgeVfxMath.shouldAnimate(true, -0.5f), "negative spinSpeed freezes safely");
		helper.succeed();
	}

	/** OP-команда /ninelives badge give [игрок] <id|all> выдаёт один или все бейджи, уважает OP и OPTED_OUT. */
	@GameTest
	public void badgeGiveCommandUnlocksSingleAndAllBadges(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ServerPlayer optedOut = player(helper);
		LivesManager.setLives(p, 9, false);
		LivesManager.setLives(optedOut, 9, false);
		LivesManager.setCompletionState(optedOut, com.reystin.ninelives.core.CompletionState.OPTED_OUT);

		MinecraftServer server = helper.getLevel().getServer();
		var dispatcher = server.getCommands().getDispatcher();
		var opSrc = p.createCommandSourceStack()
				.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);
		var optOpSrc = optedOut.createCommandSourceStack()
				.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);

		try {
			int singleRes = dispatcher.execute("ninelives badge give @s heartkeeper", opSrc);
			eq(helper, 1, singleRes, "badge give single badge succeeds");
			isTrue(helper, LivesManager.data(p).unlockedBadges().contains(com.reystin.ninelives.core.Badge.HEARTKEEPER.id),
					"heartkeeper unlocked");
			eq(helper, com.reystin.ninelives.core.Badge.HEARTKEEPER.id, LivesManager.data(p).activeBadge(),
					"single badge give equips granted badge");

			int allRes = dispatcher.execute("ninelives badge give @s all", opSrc);
			eq(helper, 1, allRes, "badge give all succeeds");
			eq(helper, com.reystin.ninelives.core.Badge.ALL.size(), LivesManager.data(p).unlockedBadges().size(),
					"all 8 badges unlocked");

			int badRes = dispatcher.execute("ninelives badge give @s bogus_badge", opSrc);
			eq(helper, 0, badRes, "unknown badge rejected");

			int optRes = dispatcher.execute("ninelives badge give @s all", optOpSrc);
			eq(helper, 0, optRes, "OPTED_OUT player rejected");
			isTrue(helper, LivesManager.data(optedOut).unlockedBadges().isEmpty(),
					"OPTED_OUT player stays with no badges");

			// Самовыдача (1 аргумент без селектора игрока) от имени OP-игрока
			ServerPlayer selfOp = player(helper);
			LivesManager.setLives(selfOp, 9, false);
			var selfOpSrc = selfOp.createCommandSourceStack()
					.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);
			int selfRes = dispatcher.execute("ninelives badge give cheated_death", selfOpSrc);
			eq(helper, 1, selfRes, "self badge give succeeds");
			isTrue(helper, LivesManager.data(selfOp).unlockedBadges().contains(com.reystin.ninelives.core.Badge.CHEATED_DEATH.id),
					"self cheated_death unlocked");
			eq(helper, com.reystin.ninelives.core.Badge.CHEATED_DEATH.id, LivesManager.data(selfOp).activeBadge(),
					"self badge give equips granted badge");

			int selfAllRes = dispatcher.execute("ninelives badge give all", selfOpSrc);
			eq(helper, 1, selfAllRes, "self badge give all succeeds");
			eq(helper, com.reystin.ninelives.core.Badge.ALL.size(), LivesManager.data(selfOp).unlockedBadges().size(),
					"self all unlocks all 8 badges");

			// Существующий выбор /ninelives badge none продолжает работать без конфликтов
			int clearRes = dispatcher.execute("ninelives badge none", p.createCommandSourceStack());
			eq(helper, 1, clearRes, "badge none still clears active badge");
			eq(helper, "", LivesManager.data(p).activeBadge(), "active badge cleared");

			// Обычный игрок без OP не может выдавать бейджи через give
			boolean nonOpBlocked = false;
			try {
				int r = dispatcher.execute("ninelives badge give all", p.createCommandSourceStack());
				nonOpBlocked = (r == 0);
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
				nonOpBlocked = true;
			}
			isTrue(helper, nonOpBlocked, "non-OP must not be able to run badge give");
		} catch (Exception e) {
			helper.fail("badge give command test failed: " + e);
		}
		helper.succeed();
	}

	/** Математика живого анимированного пламени (TIER_80): пульсация ядра, языки пламени и взлетающие угольки. */
	@GameTest
	public void badgeVfxMathAnimatedFlameTonguesAndEmbers(GameTestHelper helper) {
		// Статика при выключенной анимации / spinSpeed == 0
		eq(helper, 1.0f, com.reystin.ninelives.core.BadgeVfxMath.flamePulseScale(50.0f, false), "frozen core pulse is 1.0");
		for (int i = 0; i < 4; i++) {
			float syA = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(0.0f, i, false);
			float syB = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(200.0f, i, false);
			eq(helper, syA, syB, "frozen tongue scaleY must stay constant");
			isTrue(helper, syA >= 0.75f && syA <= 1.20f, "frozen tongue scaleY readable, got " + syA);
		}

		// Динамика при включённой анимации: пульсация ядра, разные фазы языков, циклические угольки
		boolean pulseMoved = false;
		boolean tongueMoved = false;
		boolean swayMoved = false;
		float p0 = com.reystin.ninelives.core.BadgeVfxMath.flamePulseScale(0.0f, true);
		float t0 = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(0.0f, 0, true);
		float s0 = com.reystin.ninelives.core.BadgeVfxMath.flameTongueSwayRad(0.0f, 0, true);
		for (int tick = 0; tick <= 60; tick += 3) {
			float p = com.reystin.ninelives.core.BadgeVfxMath.flamePulseScale(tick, true);
			float ty = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(tick, 0, true);
			float sw = com.reystin.ninelives.core.BadgeVfxMath.flameTongueSwayRad(tick, 0, true);
			isTrue(helper, p >= 0.85f && p <= 1.20f, "core pulse in safe bounds, got " + p);
			isTrue(helper, ty >= 0.60f && ty <= 1.35f, "tongue scaleY in safe bounds, got " + ty);
			isTrue(helper, Math.abs(sw) <= 0.30f, "tongue sway bounded, got " + sw);
			if (Math.abs(p - p0) > 0.08f) pulseMoved = true;
			if (Math.abs(ty - t0) > 0.15f) tongueMoved = true;
			if (Math.abs(sw - s0) > 0.10f) swayMoved = true;
		}
		isTrue(helper, pulseMoved && tongueMoved && swayMoved, "animated flame must pulse, lick, and sway");

		// Соседние языки пламени не двигаются синхронно (разнесены по фазе)
		float t0a = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(7.0f, 0, true);
		float t1a = com.reystin.ninelives.core.BadgeVfxMath.flameTongueScaleY(7.0f, 1, true);
		isTrue(helper, Math.abs(t0a - t1a) > 0.05f, "adjacent flame tongues should be out of phase");

		// Взлетающие угольки: [0, 1), статика видима, динамика движется
		for (int i = 0; i < 3; i++) {
			float ef = com.reystin.ninelives.core.BadgeVfxMath.flameEmberPhase(99.0f, i, 3, false);
			eq(helper, ef, com.reystin.ninelives.core.BadgeVfxMath.flameEmberPhase(0.0f, i, 3, false), "frozen ember phase constant");
			isTrue(helper, com.reystin.ninelives.core.BadgeVfxMath.sparkleScale(ef) > 0.40f, "frozen ember stays visible");
			float ea = com.reystin.ninelives.core.BadgeVfxMath.flameEmberPhase(-15.0f, i, 3, true);
			isTrue(helper, ea >= 0.0f && ea < 1.0f, "ember phase wraps cleanly into [0,1)");
		}
		helper.succeed();
	}
}
