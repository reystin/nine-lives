package com.reystin.ninelives.core;

import net.minecraft.ChatFormatting;

import java.util.List;

/**
 * 8 анимированных пиксельных бейджей Nine Lives в стиле Minecraft / Discord.
 * На клиенте с модом рисуются 4-кадровым 9×9 спрайтом в Tab и в «Игроках» LivesScreen;
 * на ванильном клиенте показываются компактным цветным Unicode-глифом.
 */
public enum Badge {
	TIER_20("tier_20", "✦", ChatFormatting.GOLD, 1),
	TIER_40("tier_40", "◆", ChatFormatting.GREEN, 2),
	TIER_60("tier_60", "❖", ChatFormatting.LIGHT_PURPLE, 3),
	TIER_80("tier_80", "✹", ChatFormatting.RED, 4),
	TIER_100("tier_100", "♛", ChatFormatting.GOLD, 5),
	HEARTKEEPER("heartkeeper", "♥", ChatFormatting.LIGHT_PURPLE, 6),
	DRAGON_SLAYER("dragon_slayer", "☠", ChatFormatting.DARK_PURPLE, 7),
	CHEATED_DEATH("cheated_death", "⚡", ChatFormatting.YELLOW, 8);

	public static final List<Badge> ALL = List.of(values());

	public final String id;
	public final String vanillaGlyph;
	public final ChatFormatting vanillaColor;
	public final int priority;

	Badge(String id, String vanillaGlyph, ChatFormatting vanillaColor, int priority) {
		this.id = id;
		this.vanillaGlyph = vanillaGlyph;
		this.vanillaColor = vanillaColor;
		this.priority = priority;
	}

	public String titleKey() {
		return "ninelives.badge." + id;
	}

	public String descKey() {
		return "ninelives.badge." + id + ".desc";
	}

	public static Badge byId(String id) {
		if (id == null || id.isEmpty()) return null;
		for (Badge b : values()) {
			if (b.id.equalsIgnoreCase(id)) return b;
		}
		return null;
	}
}
