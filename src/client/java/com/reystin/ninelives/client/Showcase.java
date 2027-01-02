package com.reystin.ninelives.client;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.advancement.NineLivesAdvancements;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.client.ui.AdvancementJump;
import com.reystin.ninelives.client.ui.ClientPlayBridge;
import com.reystin.ninelives.client.ui.CompletionChoiceScreen;
import com.reystin.ninelives.client.ui.ConfigScreen;
import com.reystin.ninelives.client.ui.DatapackDialogScreen;
import com.reystin.ninelives.client.ui.LivesScreen;
import com.reystin.ninelives.client.ui.ModeSelectScreen;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.BadgeStyle;
import com.reystin.ninelives.core.LivesManager;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Dev-showcase: автоматический сценарий для скриншотов интерфейса
 * (активируется -Dninelives.showcase=true). В обычной работе не включается.
 *
 * Сценарий: создать тестовый мир → выдать жизни/достижения/поглощение →
 * дождаться данных → экран жизней (3 вкладки) → Tab → инвентарь → HUD.
 * Перед каждым кадром чат и тосты очищаются, Tab удерживается ≥20 тиков.
 */
public final class Showcase {
	private static final boolean ENABLED = Boolean.getBoolean("ninelives.showcase");
	/** Отдельный сценарий: выбор BACAP → реальная авто-установка с Modrinth. */
	private static final boolean AUTO_BACAP = Boolean.getBoolean("ninelives.showcase.bacap");
	/** Студийная фотозона день/ночь для всех 8 3D-бейджей (активируется -Dninelives.photozone=true или одноразовым файлом-триггером). */
	private static final boolean PHOTOZONE = Boolean.getBoolean("ninelives.photozone") || consumeTrigger("ninelives_photozone.trigger");
	/** Расширенная киносъёмка для GitHub README: свежие скриншоты + 3 серии кадров для GIF (движение, орбита на закате, ночной огонёк). */
	private static final boolean MEDIASHOW = Boolean.getBoolean("ninelives.mediashow") || consumeTrigger("ninelives_mediashow.trigger");
	private static int tick;
	private static int phase;
	private static boolean wasInLevel;
	private static final String WORLD = MEDIASHOW
			? "nlmediashow"
			: (PHOTOZONE
					? "nlphotozone"
					: (AUTO_BACAP ? "nlbacap" + (System.currentTimeMillis() / 1000) : "nlshowcase"));

	private record PhotoShot(String file, String badgeId, BadgeStyle style, int waitTicks) {
	}

	private static final java.util.List<PhotoShot> PHOTO_SHOTS = java.util.List.of(
			new PhotoShot("tier_20", Badge.TIER_20.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14),
			new PhotoShot("tier_40", Badge.TIER_40.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14),
			new PhotoShot("tier_60", Badge.TIER_60.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14),
			new PhotoShot("tier_80_f1", Badge.TIER_80.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14),
			new PhotoShot("tier_80_f2", Badge.TIER_80.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 10),
			new PhotoShot("tier_80_f3", Badge.TIER_80.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 10),
			new PhotoShot("tier_100", Badge.TIER_100.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.HALO_RING, 0.0f, 1.10f, 1.0f, true), 14),
			new PhotoShot("heartkeeper", Badge.HEARTKEEPER.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.ORBIT_RUNES, 0.0f, 1.10f, 1.0f, true), 14),
			new PhotoShot("dragon_slayer", Badge.DRAGON_SLAYER.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14),
			new PhotoShot("cheated_death", Badge.CHEATED_DEATH.id, new BadgeStyle(BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true), 14)
	);
	private static int photoIdx;
	private static boolean photoNight;
	private static CameraType prevCameraType;
	private static int mediaBaseX;
	private static int mediaBaseY;
	private static int mediaBaseZ;
	private static int mediaFrame;

	private Showcase() {
	}

	private static boolean consumeTrigger(String fileName) {
		try {
			java.nio.file.Path trigger = net.fabricmc.loader.api.FabricLoader.getInstance()
					.getGameDir().resolve(fileName);
			if (java.nio.file.Files.exists(trigger)) {
				java.nio.file.Files.deleteIfExists(trigger);
				return true;
			}
		} catch (Exception ignored) {
		}
		return false;
	}

	public static void init() {
		if (!ENABLED && !PHOTOZONE && !MEDIASHOW) return;
		String mode = MEDIASHOW ? "MEDIASHOW" : (PHOTOZONE ? "PHOTOZONE" : "SHOWCASE");
		NineLives.LOGGER.info("[Nine Lives] {} mode enabled", mode);
		ClientTickEvents.END_CLIENT_TICK.register(Showcase::tick);
	}

	private static void tick(Minecraft mc) {
		tick++;
		boolean inLevel = mc.level != null;
		if (inLevel && !wasInLevel) {
			tick = 0;
			phase = 0;
		}
		wasInLevel = inLevel;
		if (mc.level == null) {
			if (tick % 40 == 0) {
				boolean studioMode = PHOTOZONE || MEDIASHOW;
				var screen = mc.gui.screen();
				if (screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) {
					onboarding.onClose();
				} else if (studioMode && screen != null && !(screen instanceof TitleScreen)
						&& (screen.getClass().getName().toLowerCase(java.util.Locale.ROOT).contains("modernfix")
								|| screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT).contains("modernfix"))) {
					NineLives.LOGGER.info("[Nine Lives] studio: dismissing startup warning screen {} ({})",
							screen.getClass().getSimpleName(), screen.getTitle().getString());
					screen.onClose();
					if (mc.gui.screen() == screen) {
						mc.gui.setScreen(new TitleScreen());
					}
				} else if (screen instanceof TitleScreen) {
					NineLives.LOGGER.info("[Nine Lives] showcase: creating world {}", WORLD);
					GameType gt = PHOTOZONE ? GameType.CREATIVE : GameType.SURVIVAL;
					mc.createWorldOpenFlows().createFreshLevel(WORLD,
							new LevelSettings(WORLD, gt, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
							new WorldOptions("ninelives".hashCode(), !studioMode, false),
							studioMode
									? registries -> registries.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
											.getOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
									: WorldPresets::createNormalWorldDimensions,
							screen);
				}
			}
			return;
		}

		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null) return;

		// Не даём экрану выбора режима/паузе испортить кадры.
		var current = mc.gui.screen();
		if ((current instanceof ModeSelectScreen && phase < 8)
				|| (inLevel && current instanceof net.minecraft.client.gui.screens.PauseScreen)) {
			mc.gui.setScreen(null);
		}

		if (MEDIASHOW) {
			tickMediaShow(mc, server);
			return;
		}

		if (PHOTOZONE) {
			tickPhotoZone(mc, server);
			return;
		}

		if (AUTO_BACAP) {
			tickAutoBacap(mc, server);
			return;
		}

		switch (phase) {
			case 0 -> {
				if (tick == 10) {
					cmd(server, "ninelives mode vanilla");
					asPlayer(mc, "advancement grant @s only minecraft:end/kill_dragon");
					asPlayer(mc, "ninelives set @s 12");
					asPlayer(mc, "effect give @s minecraft:absorption 99999 3 true");
					ClientNet.requestScreenData();
					log("world ready, data requested");
				}
				if (tick >= 20) {
					if (ClientState.screenData == null) {
						if (tick % 20 == 0) ClientNet.requestScreenData();
					} else {
						next();
					}
				}
			}
			case 1 -> {
				if (tick >= 15) {
					LivesScreen.debugTab = 0;
					mc.gui.setScreen(new LivesScreen());
					log("screen: overview");
					next();
				}
			}
			case 2 -> {
				if (tick >= 10) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 40) {
					snap(mc, "ninelives_screen_overview");
					LivesScreen.debugTab = 1;
					mc.gui.setScreen(new LivesScreen());
					log("screen: advancements");
					next();
				}
			}
			case 3 -> {
				if (tick >= 10) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 40) {
					snap(mc, "ninelives_screen_advancements");
					LivesScreen.debugTab = 2;
					mc.gui.setScreen(new LivesScreen());
					log("screen: players");
					next();
				}
			}
			case 4 -> {
				if (tick >= 10) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 40) {
					snap(mc, "ninelives_screen_players");
					mc.gui.setScreen(null);
					LivesScreen.debugTab = -1;
					cmd(server, "scoreboard objectives add nl dummy");
					cmd(server, "scoreboard objectives setdisplay list nl");
					mc.options.keyPlayerList.setDown(true);
					log("tab list (holding key)");
					next();
				}
			}
			case 5 -> {
				if (tick >= 10) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 30) {
					snap(mc, "ninelives_tab");
					mc.options.keyPlayerList.setDown(false);
					mc.gui.setScreen(new InventoryScreen(mc.player));
					log("inventory button");
					next();
				}
			}
			case 6 -> {
				if (tick >= 10) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 30) {
					snap(mc, "ninelives_inventory_button");
					mc.gui.setScreen(null);
					// Показываем компактную HUD-анимацию над счётчиком жизней (вместо старых тостов).
					ClientState.addHudFloat(Component.literal("+1"), 0xFFE39A, Textures.HEART_FULL_GOLD, null, 6000L);
					ClientState.addHudFloat(Component.translatable("ninelives.hud.float.full_heart"),
							0xFFE39A, Textures.HEART_FULL_GOLD, null, 6000L);
					log("hud");
					next();
				}
			}
			case 7 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 20) {
					snap(mc, "ninelives_hud");
					mc.gui.setScreen(new ModeSelectScreen(10, 50));
					log("mode select");
					next();
				}
			}
			case 8 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 25) {
					snap(mc, "ninelives_mode_select");
					ClientState.downloadStage = PayloadTypes.DownloadProgressPayload.STAGE_DOWNLOADING;
					ClientState.downloadPercent = 47;
					mc.gui.setScreen(DatapackDialogScreen.progressScreen(null));
					log("datapack progress");
					next();
				}
			}
			case 9 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 25) {
					snap(mc, "ninelives_datapack_progress");
					mc.gui.setScreen(new ConfigScreen(null));
					log("config screen");
					next();
				}
			}
			case 10 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 25) {
					snap(mc, "ninelives_config");
					mc.gui.setScreen(new CompletionChoiceScreen(121, 121, null, 1));
					log("completion choice screen");
					next();
				}
			}
			case 11 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 25) {
					snap(mc, "ninelives_completion_choice");
					// Живая проверка реального клика по карточкам и кнопке «Применить» через MouseHandler.
					verifyCompletionClicks(mc);
					log("completion clicks dispatched, waiting for server sync");
					next();
				}
			}
			case 12 -> {
				if (tick == 12) {
					boolean isMaster = ClientState.isMasterMode();
					log("completion roundtrip check: clientIsMaster=" + isMaster);
					if (!isMaster) {
						throw new IllegalStateException("CompletionChoiceScreen Apply did not switch player to Master mode!");
					}
					// Возвращаем игрока в активное состояние перед скриншотом древа.
					cmd(server, "ninelives mastery " + mc.player.getGameProfile().name() + " active");
					AdvancementJump.jumpTo("minecraft:end/kill_dragon", null);
					log("tree jump");
					next();
				}
			}
			case 13 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 24) {
					snap(mc, "ninelives_tree_jump");
					mc.gui.setScreen(new ConfigScreen(null, ConfigScreen.Tab.BADGE_3D));
					log("config 3d tab");
					next();
				}
			}
			case 14 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 24) {
					snap(mc, "ninelives_config_3d");
					mc.gui.setScreen(null);
					// Разблокируем все бейджи для 3D-превью в F5 (вид спереди).
					java.util.UUID playerId = mc.player.getUUID();
					server.execute(() -> {
						var sp = server.getPlayerList().getPlayer(playerId);
						if (sp != null) {
							for (Badge b : Badge.ALL) {
								NineLivesAdvancements.unlockBadge(sp, b);
							}
							LivesManager.setActiveBadge(sp, Badge.TIER_100.id);
						}
					});
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.HALO_RING, 0.0f, 1.0f, 1.0f, true));
					// Выравниваем камеру по горизонту, чтобы в F5 был чистый фронтальный ракурс.
					mc.player.setXRot(6.0f);
					mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
					log("badge3d: crown + halo");
					next();
				}
			}
			case 15 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
					ClientState.hudFloats.clear();
				}
				if (tick >= 28) {
					snap(mc, "ninelives_badge3d_crown_halo");
					ClientPlayBridge.selectBadge(Badge.DRAGON_SLAYER.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.SHOULDER_RIGHT, BadgeStyle.Effect.SPARKLES, 0.0f, 1.0f, 1.0f, true));
					log("badge3d: dragon + shoulder + sparkles");
					next();
				}
			}
			case 16 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
					ClientState.hudFloats.clear();
				}
				if (tick >= 28) {
					snap(mc, "ninelives_badge3d_dragon_shoulder");
					ClientPlayBridge.selectBadge(Badge.HEARTKEEPER.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.ORBIT_RUNES, 0.0f, 1.0f, 1.0f, true));
					log("badge3d: heartkeeper + orbit_runes");
					next();
				}
			}
			case 17 -> {
				if (tick >= 8) {
					cleanOverlays(mc);
					parkCursor(mc);
					ClientState.hudFloats.clear();
				}
				if (tick >= 28) {
					snap(mc, "ninelives_badge3d_heart_runes");
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					ClientPlayBridge.setBadgeStyle(BadgeStyle.DEFAULT);
					log("done, stopping");
					mc.stop();
				}
			}
		}
	}

	/**
	 * Киносъёмка для GitHub README: строит аллею с фонарями в суперплоском мире,
	 * снимает 4 свежих статичных кадра + 3 плавные серии кадров для GIF
	 * (бег и прыжок от 3-го лица, прогулка с орбитальным бейджем на закате, ночной живой огонёк).
	 */
	private static void tickMediaShow(Minecraft mc, MinecraftServer server) {
		String playerName = mc.player.getGameProfile().name();
		switch (phase) {
			case 0 -> {
				// Ждём полного закрытия экрана «Loading terrain...», иначе первые кадры поймают экран загрузки.
				if (mc.gui.screen() != null) {
					tick = 0;
					return;
				}
				if (tick == 10) {
					prevCameraType = mc.options.getCameraType();
					mediaBaseX = mc.player.getBlockX();
					mediaBaseY = mc.player.getBlockY();
					mediaBaseZ = mc.player.getBlockZ();
					cmd(server, "ninelives mode vanilla");
					cmd(server, "difficulty peaceful");
					cmd(server, "weather clear 999999");
					cmd(server, "time set 2200");
					cmd(server, "gamemode survival " + playerName);
					cmd(server, "ninelives set " + playerName + " 12");
					cmd(server, "ninelives badge give " + playerName + " all");
					// Строим приподнятую (+1 блок над травой) каменную аллею с живой изгородью и фонарями вдоль -Z.
					int bx = mediaBaseX;
					int by = mediaBaseY + 1;
					int bz = mediaBaseZ;
					mediaBaseY = by;
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:air",
							bx - 6, by, bz + 8, bx + 6, by + 8, bz - 64));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:stone_bricks",
							bx - 2, by - 1, bz + 6, bx + 2, by - 1, bz - 62));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:polished_deepslate",
							bx, by - 1, bz + 6, bx, by - 1, bz - 62));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:cobblestone",
							bx - 3, by - 1, bz + 6, bx - 3, by - 1, bz - 62));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:cobblestone",
							bx + 3, by - 1, bz + 6, bx + 3, by - 1, bz - 62));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:oak_leaves[persistent=true]",
							bx - 4, by - 1, bz + 4, bx - 4, by, bz - 60));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d %d %d %d %d %d minecraft:oak_leaves[persistent=true]",
							bx + 4, by - 1, bz + 4, bx + 4, by, bz - 60));
					for (int z = bz + 2; z >= bz - 58; z -= 8) {
						for (int dx : new int[]{-3, 3}) {
							cmd(server, String.format(java.util.Locale.ROOT,
									"fill %d %d %d %d %d %d minecraft:spruce_fence",
									bx + dx, by, z, bx + dx, by + 1, z));
							cmd(server, String.format(java.util.Locale.ROOT,
									"setblock %d %d %d minecraft:lantern",
									bx + dx, by + 2, z));
						}
					}
					cmd(server, String.format(java.util.Locale.ROOT,
							"tp %s %.1f %.1f %.1f 180 6", playerName, bx + 0.5, (double) by, bz + 2.5));
					mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
					ClientPlayBridge.selectBadge(Badge.TIER_100.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.HALO_RING, 0.0f, 1.15f, 1.0f, true));
				}
				if (tick >= 12) {
					cleanOverlays(mc);
					parkCursor(mc);
					ClientState.hudFloats.clear();
					mc.player.setYRot(180.0f);
					mc.player.setYBodyRot(180.0f);
					mc.player.setYHeadRot(180.0f);
					mc.player.setXRot(6.0f);
				}
				// Даём 60 тиков после /fill, чтобы все чанки и свет фонарей полностью прогрузились.
				if (tick >= 70) {
					snap(mc, "nl_media_crown_halo");
					log("mediashow: snapped nl_media_crown_halo");
					ClientPlayBridge.selectBadge(Badge.DRAGON_SLAYER.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.SHOULDER_RIGHT, BadgeStyle.Effect.SPARKLES, 0.0f, 1.15f, 1.0f, true));
					next();
				}
			}
			case 1 -> {
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(166.0f);
				mc.player.setYBodyRot(166.0f);
				mc.player.setYHeadRot(166.0f);
				mc.player.setXRot(6.0f);
				if (tick >= 22) {
					snap(mc, "nl_media_dragon_shoulder");
					log("mediashow: snapped nl_media_dragon_shoulder");
					ClientPlayBridge.selectBadge(Badge.HEARTKEEPER.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.ORBIT_RUNES, 0.0f, 1.15f, 1.0f, true));
					next();
				}
			}
			case 2 -> {
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(180.0f);
				mc.player.setYBodyRot(180.0f);
				mc.player.setYHeadRot(180.0f);
				mc.player.setXRot(6.0f);
				if (tick >= 22) {
					snap(mc, "nl_media_heart_runes");
					log("mediashow: snapped nl_media_heart_runes");
					ClientPlayBridge.selectBadge(Badge.TIER_100.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.HALO_RING, 0.0f, 1.10f, 1.0f, true));
					mc.gui.setScreen(new InventoryScreen(mc.player));
					next();
				}
			}
			case 3 -> {
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				if (tick >= 22) {
					snap(mc, "nl_media_inventory");
					log("mediashow: snapped nl_media_inventory");
					mc.gui.setScreen(null);
					// Подготовка GIF 1: бег + прыжок по аллее от 3-го лица (Корона + нимб)
					cmd(server, "effect give " + playerName + " minecraft:saturation 30 5 true");
					cmd(server, String.format(java.util.Locale.ROOT,
							"tp %s %.1f %.1f %.1f 180 8", playerName, mediaBaseX + 0.5, (double) mediaBaseY, mediaBaseZ + 2.5));
					mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
					ClientPlayBridge.selectBadge(Badge.TIER_100.id);
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.HALO_RING, 0.0f, 1.18f, 1.0f, true));
					mediaFrame = 0;
					next();
				}
			}
			case 4 -> {
				// GIF 1: бег и прыжок по аллее (36 кадров, шаг 2 тика = 3.6с движения)
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(180.0f);
				mc.player.setXRot(8.0f);
				if (tick >= 12) {
					mc.options.keyUp.setDown(true);
					mc.options.keySprint.setDown(true);
					mc.player.setSprinting(true);
					// Аккуратный прыжок в середине ролика (на тиках 38..41)
					mc.options.keyJump.setDown(tick >= 38 && tick <= 41);
					if (tick >= 16 && (tick - 16) % 2 == 0) {
						snap(mc, String.format(java.util.Locale.ROOT, "nl_gif_move_%03d", mediaFrame++));
					}
					if (mediaFrame >= 36) {
						mc.options.keyUp.setDown(false);
						mc.options.keySprint.setDown(false);
						mc.options.keyJump.setDown(false);
						log("mediashow: captured 36 frames for nl_gif_move");
						// Подготовка GIF 2: закатная прогулка к камере с орбитальным Heartkeeper
						cmd(server, "time set 12780");
						cmd(server, String.format(java.util.Locale.ROOT,
								"tp %s %.1f %.1f %.1f 180 4", playerName, mediaBaseX + 0.5, (double) mediaBaseY, mediaBaseZ + 2.5));
						mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
						ClientPlayBridge.selectBadge(Badge.HEARTKEEPER.id);
						ClientPlayBridge.setBadgeStyle(new BadgeStyle(
								BadgeStyle.Position.ORBIT_HEAD, BadgeStyle.Effect.ORBIT_RUNES, 0.05f, 1.12f, 1.15f, true));
						mediaFrame = 0;
						next();
					}
				}
			}
			case 5 -> {
				// GIF 2: закатная прогулка к камере + 3D-орбита вокруг головы (36 кадров)
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(180.0f);
				mc.player.setXRot(4.0f);
				if (tick >= 20) {
					mc.options.keyUp.setDown(true);
					mc.options.keySprint.setDown(false);
					mc.options.keyJump.setDown(false);
					if (tick >= 24 && (tick - 24) % 2 == 0) {
						snap(mc, String.format(java.util.Locale.ROOT, "nl_gif_orbit_%03d", mediaFrame++));
					}
					if (mediaFrame >= 36) {
						mc.options.keyUp.setDown(false);
						log("mediashow: captured 36 frames for nl_gif_orbit");
						// Подготовка GIF 3: ночной крупный план живого огонька TIER_80
						cmd(server, "time set 18000");
						cmd(server, String.format(java.util.Locale.ROOT,
								"tp %s %.1f %.1f %.1f 180 6", playerName, mediaBaseX + 0.5, (double) mediaBaseY, mediaBaseZ + 2.5));
						mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
						ClientPlayBridge.selectBadge(Badge.TIER_80.id);
						ClientPlayBridge.setBadgeStyle(new BadgeStyle(
								BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Effect.SPARKLES, 0.0f, 1.22f, 1.0f, true));
						mediaFrame = 0;
						next();
					}
				}
			}
			case 6 -> {
				// GIF 3: ночной живой 3D-огонёк TIER_80 (36 кадров танцующих языков пламени и угольков)
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(180.0f);
				mc.player.setYBodyRot(180.0f);
				mc.player.setYHeadRot(180.0f);
				mc.player.setXRot(6.0f);
				if (tick >= 24 && (tick - 24) % 2 == 0) {
					snap(mc, String.format(java.util.Locale.ROOT, "nl_gif_flame_%03d", mediaFrame++));
				}
				if (mediaFrame >= 36) {
					log("mediashow: captured 36 frames for nl_gif_flame");
					next();
				}
			}
			case 7 -> {
				// Даём IO-пулу гарантированно дописать все PNG и восстанавливаем камеру игрока.
				if (tick >= 50) {
					mc.options.keyUp.setDown(false);
					mc.options.keySprint.setDown(false);
					mc.options.keyJump.setDown(false);
					mc.options.setCameraType(prevCameraType != null ? prevCameraType : CameraType.FIRST_PERSON);
					ClientPlayBridge.setBadgeStyle(BadgeStyle.DEFAULT);
					log("mediashow: done, stopping");
					mc.stop();
				}
			}
			default -> mc.stop();
		}
	}

	/**
	 * Студийная фотозона день/ночь: строит чистую площадку на y=180 в суперплоском мире, фиксирует ясную погоду,
	 * снимает все 8 бейджей днём (6000) и ночью (18000), включая 3 кадра анимации пламени TIER_80.
	 */
	private static void tickPhotoZone(Minecraft mc, MinecraftServer server) {
		switch (phase) {
			case 0 -> {
				if (tick == 10) {
					prevCameraType = mc.options.getCameraType();
					cmd(server, "ninelives mode vanilla");
					cmd(server, "difficulty peaceful");
					cmd(server, "weather clear 999999");
					cmd(server, "time set 6000");
					// Чистая подиумная площадка высоко в небе (y=180, чистое небо на фоне днём и ночью).
					int px = mc.player.getBlockX();
					int pz = mc.player.getBlockZ();
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d 179 %d %d 179 %d minecraft:polished_deepslate",
							px - 5, pz - 5, px + 5, pz + 5));
					cmd(server, String.format(java.util.Locale.ROOT,
							"fill %d 180 %d %d 188 %d minecraft:air",
							px - 5, pz - 5, px + 5, pz + 5));
					String playerName = mc.player.getGameProfile().name();
					cmd(server, "gamemode creative " + playerName);
					cmd(server, "ninelives badge give " + playerName + " all");
				}
				if (tick == 16) {
					int px = mc.player.getBlockX();
					int pz = mc.player.getBlockZ();
					String playerName = mc.player.getGameProfile().name();
					cmd(server, String.format(java.util.Locale.ROOT,
							"tp %s %.1f 180.0 %.1f 180 6", playerName, px + 0.5, pz + 0.5));
					mc.player.setYRot(180.0f);
					mc.player.setYBodyRot(180.0f);
					mc.player.setYHeadRot(180.0f);
					mc.player.setXRot(6.0f);
					mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				}
				// Ждём, пока игрок уверенно встанет на студийную платформу (y=180) перед первым кадром.
				if (tick >= 36 && ((mc.player.onGround() && mc.player.getY() >= 179.0) || tick >= 90)) {
					photoIdx = 0;
					photoNight = false;
					log("photozone: studio ready on y=" + String.format(java.util.Locale.ROOT, "%.1f", mc.player.getY()) + " (DAY)");
					next();
				}
			}
			case 1 -> {
				cleanOverlays(mc);
				parkCursor(mc);
				ClientState.hudFloats.clear();
				mc.player.setYRot(180.0f);
				mc.player.setYBodyRot(180.0f);
				mc.player.setYHeadRot(180.0f);
				mc.player.setXRot(6.0f);
				if (tick == 1) {
					PhotoShot shot = PHOTO_SHOTS.get(photoIdx);
					ClientPlayBridge.selectBadge(shot.badgeId());
					ClientPlayBridge.setBadgeStyle(shot.style());
				}
				PhotoShot shot = PHOTO_SHOTS.get(photoIdx);
				// Даём чуть больше времени на первый кадр после смены времени суток, чтобы свет/небо стабилизировались.
				int targetTicks = (photoIdx == 0) ? Math.max(30, shot.waitTicks()) : shot.waitTicks();
				if (tick >= targetTicks) {
					String prefix = photoNight ? "nl_photo_night_" : "nl_photo_day_";
					snap(mc, prefix + shot.file());
					log("photozone: snapped " + prefix + shot.file());
					photoIdx++;
					tick = 0;
					if (photoIdx >= PHOTO_SHOTS.size()) {
						if (!photoNight) {
							photoNight = true;
							photoIdx = 0;
							cmd(server, "time set 18000");
							log("photozone: switching to NIGHT (18000)");
						} else {
							next();
						}
					}
				}
			}
			case 2 -> {
				// Ждём завершения асинхронной записи последнего PNG и возвращаем камеру игрока.
				if (tick >= 20) {
					mc.options.setCameraType(prevCameraType != null ? prevCameraType : CameraType.FIRST_PERSON);
					ClientPlayBridge.setBadgeStyle(BadgeStyle.DEFAULT);
					log("photozone: done, stopping");
					mc.stop();
				}
			}
			default -> mc.stop();
		}
	}

	/** Сценарий авто-установки: выбор BACAP пакетом, ожидание загрузки, проверка экрана. */
	private static void tickAutoBacap(Minecraft mc, MinecraftServer server) {
		switch (phase) {
			case 0 -> {
				if (tick == 10) {
					cmd(server, "ninelives mode clear");
					ClientPlayNetworking.send(new PayloadTypes.ModeSelectPayload(1));
					log("auto-bacap: BACAP mode select sent");
				}
				if (tick >= 20) {
					if (ClientState.downloadStage == PayloadTypes.DownloadProgressPayload.STAGE_PROMPT) {
						log("auto-bacap: consent prompt received, confirming install");
						ClientState.downloadStage = PayloadTypes.DownloadProgressPayload.STAGE_PREPARING;
						ClientPlayNetworking.send(PayloadTypes.DatapackInstallPayload.INSTANCE);
						next();
					} else if (ClientState.downloadStage >= 0
							|| ClientState.downloadStage == PayloadTypes.DownloadProgressPayload.STAGE_ERROR) {
						log("auto-bacap: install stage " + ClientState.downloadStage);
						next();
					} else if (tick > 300) {
						log("auto-bacap: install did not start");
						mc.stop();
					}
				}
			}
			case 1 -> {
				if (tick >= 5) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				int stage = ClientState.downloadStage;
				boolean finished = stage == PayloadTypes.DownloadProgressPayload.STAGE_DONE
						|| stage == PayloadTypes.DownloadProgressPayload.STAGE_ERROR;
				if (finished && tick >= 10) {
					if (mc.gui.screen() instanceof DatapackDialogScreen) {
						snap(mc, stage == PayloadTypes.DownloadProgressPayload.STAGE_DONE
								? "ninelives_bacap_done" : "ninelives_bacap_error");
					}
					log("auto-bacap: finished at stage " + stage
							+ " percent " + ClientState.downloadPercent);
					next();
				} else if (tick > 2400) {
					log("auto-bacap: timeout at stage " + stage);
					mc.stop();
				}
			}
			case 2 -> {
				if (tick == 1) {
					mc.gui.setScreen(null);
					ClientNet.requestScreenData();
				}
				if (tick >= 20 && ClientState.screenData != null) {
					var self = ClientState.screenData.self();
					log("auto-bacap: mode=" + self.mode() + " adv=" + self.advCount()
							+ " hard=" + ClientState.screenData.hard().size()
							+ " nearest=" + ClientState.screenData.nearest().size());
					LivesScreen.debugTab = 1;
					mc.gui.setScreen(new LivesScreen());
					next();
				} else if (tick > 200) {
					log("auto-bacap: no screen data");
					mc.stop();
				}
			}
			case 3 -> {
				if (tick >= 5) {
					cleanOverlays(mc);
					parkCursor(mc);
				}
				if (tick >= 30) {
					snap(mc, "ninelives_bacap_advancements");
					log("auto-bacap: done, stopping");
					mc.stop();
				}
			}
			default -> mc.stop();
		}
	}

	/** Проверка реальных кликов по CompletionChoiceScreen через MouseHandler (карточки + Применить). */
	private static void verifyCompletionClicks(Minecraft mc) {
		var s = new CompletionChoiceScreen(121, 121);
		mc.gui.setScreen(s);
		var win = mc.getWindow();
		double guiScale = win.getGuiScale();
		double gw = win.getGuiScaledWidth();
		double gh = win.getGuiScaledHeight();
		double effScale = Math.min(1.0, Math.min((gw - 12.0) / 396.0, (gh - 12.0) / 236.0));
		double leftX = (gw / 2.0 - 95.0 * effScale) * guiScale;
		double rightX = (gw / 2.0 + 95.0 * effScale) * guiScale;
		double cardY = (gh / 2.0 + 8.0 * effScale) * guiScale;
		double applyX = (gw / 2.0) * guiScale;
		double applyY = (gh / 2.0 + 97.0 * effScale) * guiScale;
		var lmb = new net.minecraft.client.input.MouseButtonInfo(
				com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
		var rmb = new net.minecraft.client.input.MouseButtonInfo(
				com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0);

		// A / D / Enter и ПКМ не должны выбирать карточку или подтверждать выбор.
		s.keyPressed(new net.minecraft.client.input.KeyEvent(
				com.mojang.blaze3d.platform.InputConstants.KEY_A, 0, 0));
		s.keyPressed(new net.minecraft.client.input.KeyEvent(
				com.mojang.blaze3d.platform.InputConstants.KEY_D, 0, 0));
		s.keyPressed(new net.minecraft.client.input.KeyEvent(
				com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
		mc.mouseHandler.onMove(win.handle(), leftX, cardY, 0, 0);
		mc.mouseHandler.onButton(win.handle(), rmb, 1);
		mc.mouseHandler.onButton(win.handle(), rmb, 0);
		int afterIgnoredInputs = s.selectedChoice();

		mc.mouseHandler.onMove(win.handle(), leftX, cardY, 0, 0);
		mc.mouseHandler.onButton(win.handle(), lmb, 1);
		mc.mouseHandler.onButton(win.handle(), lmb, 0);
		int afterLeft = s.selectedChoice();

		mc.mouseHandler.onMove(win.handle(), rightX, cardY, 0, 0);
		mc.mouseHandler.onButton(win.handle(), lmb, 1);
		mc.mouseHandler.onButton(win.handle(), lmb, 0);
		int afterRight = s.selectedChoice();

		mc.mouseHandler.onMove(win.handle(), applyX, applyY, 0, 0);
		mc.mouseHandler.onButton(win.handle(), lmb, 1);
		mc.mouseHandler.onButton(win.handle(), lmb, 0);
		boolean closed = mc.gui.screen() == null;

		log("completion click check: afterIgnored=" + afterIgnoredInputs
				+ " afterLeft=" + afterLeft
				+ " afterRight=" + afterRight + " closedAfterApply=" + closed);
		if (afterIgnoredInputs != -1 || afterLeft != 0 || afterRight != 1 || !closed) {
			throw new IllegalStateException("CompletionChoiceScreen click check failed: afterIgnored="
					+ afterIgnoredInputs + ", afterLeft=" + afterLeft
					+ ", afterRight=" + afterRight + ", closed=" + closed);
		}
	}

	/** Убрать чат и тосты, чтобы они не перекрывали HUD/экраны. */
	private static void cleanOverlays(Minecraft mc) {
		mc.gui.hud.getChat().clearMessages(true);
		mc.gui.toastManager().clear();
	}

	/** Курсор в угол окна: иначе случайный hover рисует тултип поверх кадра. */
	private static void parkCursor(Minecraft mc) {
		var window = mc.getWindow();
		mc.mouseHandler.onMove(window.handle(), 8, window.getHeight() - 8, 0, 0);
	}

	private static void next() {
		phase++;
		tick = 0;
	}

	/** Команда от имени игрока (op в одиночной игре с читами). */
	private static void asPlayer(Minecraft mc, String command) {
		mc.player.connection.sendCommand(command);
	}

	/** Команда на интегрированном сервере от имени консоли (уровень 4), строго на серверном потоке. */
	private static void cmd(MinecraftServer server, String command) {
		server.execute(() -> server.getCommands().performPrefixedCommand(
				server.createCommandSourceStack()
						.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER),
				command));
	}

	private static void snap(Minecraft mc, String name) {
		// 26.3 пишет имя файла дословно, расширение не добавляется автоматически.
		Screenshot.grab(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().toFile(), name + ".png",
				mc.gameRenderer.mainRenderTarget(), 1,
				component -> NineLives.LOGGER.info("[Nine Lives] screenshot {}: {}", name, component.getString()));
	}

	private static void log(String message) {
		NineLives.LOGGER.info("[Nine Lives] showcase: {}", message);
	}
}
