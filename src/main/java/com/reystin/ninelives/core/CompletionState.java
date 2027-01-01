package com.reystin.ninelives.core;

/**
 * Состояние прохождения игрока:
 * - {@link #ACTIVE} — обычный режим Nine Lives (0.5❤ до 50%, 1❤ с 50%, система жизней);
 * - {@link #OPTED_OUT} — на 100% игрок отключил мод полностью (20 HP, без UI, бейджей и бонусов);
 * - {@link #MASTER_HALF_HEART} — на 100% игрок остался на пол-сердца (1.0 HP, ∞ жизней, Эгида + 12% скорости/копания + Корона).
 */
public enum CompletionState {
	ACTIVE(0, "active"),
	OPTED_OUT(1, "off"),
	MASTER_HALF_HEART(2, "master");

	public final int wireId;
	public final String id;

	CompletionState(int wireId, String id) {
		this.wireId = wireId;
		this.id = id;
	}

	public static CompletionState fromId(String id) {
		if (id == null) return ACTIVE;
		return switch (id.toLowerCase()) {
			case "off", "opted_out", "disabled" -> OPTED_OUT;
			case "master", "master_half_heart" -> MASTER_HALF_HEART;
			default -> ACTIVE;
		};
	}

	public static CompletionState fromWireId(int wireId) {
		return switch (wireId) {
			case 1 -> OPTED_OUT;
			case 2 -> MASTER_HALF_HEART;
			default -> ACTIVE;
		};
	}
}
