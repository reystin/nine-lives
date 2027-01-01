package com.reystin.ninelives.client.render;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.BadgeStyle;
import com.reystin.ninelives.core.CompletionState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;

import java.util.UUID;

/**
 * Ключи состояния рендера для 3D-бейджей над игроками и единая логика видимости,
 * проверки вертикальной позы и сдвига ника.
 */
public final class BadgeRenderData {
	public static final RenderStateDataKey<String> ACTIVE_BADGE =
			RenderStateDataKey.create(() -> "ninelives:active_badge");
	public static final RenderStateDataKey<BadgeStyle> BADGE_STYLE =
			RenderStateDataKey.create(() -> "ninelives:badge_style");

	public static final double MAX_RENDER_DIST_SQ = 48.0 * 48.0;

	private BadgeRenderData() {
	}

	/** Бейдж рисуется только в вертикальных позах (стоя / присев / верхом), но не лёжа, в полёте или при вращении. */
	public static boolean isUprightPose(Avatar avatar) {
		if (avatar == null) return false;
		Pose pose = avatar.getPose();
		boolean upright = (pose == Pose.STANDING || pose == Pose.CROUCHING);
		return upright
				&& !avatar.isSleeping()
				&& !avatar.isVisuallySwimming()
				&& !avatar.isFallFlying()
				&& !avatar.isAutoSpinAttack();
	}

	/**
	 * Извлекает активный бейдж и стиль в {@link AvatarRenderState} и при необходимости
	 * поднимает точку привязки ника. Всегда очищает ключи перед проверкой, чтобы
	 * переиспользуемый state не «протекал» между игроками.
	 */
	public static void extract(Avatar avatar, AvatarRenderState state) {
		state.setData(ACTIVE_BADGE, null);
		state.setData(BADGE_STYLE, null);

		if (avatar == null || ClientState.isModDisabled() || !NLClientConfig.get().overheadBadges) {
			return;
		}
		if (avatar.isSpectator() || state.isInvisible || state.isInvisibleToPlayer || !isUprightPose(avatar)) {
			return;
		}

		UUID uuid = avatar.getUUID();
		Integer targetState = ClientState.tabStates.get(uuid);
		if (targetState != null && targetState == CompletionState.OPTED_OUT.wireId) {
			return;
		}

		String badgeId = ClientState.tabBadges.get(uuid);
		Minecraft mc = Minecraft.getInstance();
		boolean isSelf = mc.player != null && uuid.equals(mc.player.getUUID());
		if ((badgeId == null || badgeId.isEmpty()) && isSelf && ClientState.sync != null) {
			badgeId = ClientState.sync.activeBadge();
		}
		if (badgeId == null || badgeId.isEmpty() || Badge.byId(badgeId) == null) {
			return;
		}

		BadgeStyle style = ClientState.tabBadgeStyles.get(uuid);
		if (style == null) {
			style = isSelf ? ClientState.ownBadgeStyle() : BadgeStyle.DEFAULT;
		}
		style = style.sanitized();

		state.setData(ACTIVE_BADGE, badgeId);
		state.setData(BADGE_STYLE, style);

		if (state.nameTagAttachment != null) {
			double lift = style.nametagLift();
			if (lift > 0.0) {
				state.nameTagAttachment = state.nameTagAttachment.add(0.0, lift, 0.0);
			}
		}
	}
}
