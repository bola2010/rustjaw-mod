package dev.rustjaw.client.fx;

import net.minecraft.network.chat.Component;

public enum JumpscareStyle {
	LUNGE("lunge"),
	STATIC("static"),
	GLITCH("glitch"),
	SOUND_ONLY("sound_only"),
	RANDOM("random");

	private final String key;

	JumpscareStyle(String key) {
		this.key = key;
	}

	public String key() {
		return this.key;
	}

	public Component label() {
		return Component.translatable("jumpscare.rustjaw.style." + this.key);
	}

	public JumpscareStyle next() {
		JumpscareStyle[] all = values();
		return all[(this.ordinal() + 1) % all.length];
	}

	public static JumpscareStyle byKey(String key) {
		for (JumpscareStyle style : values()) {
			if (style.key.equals(key)) {
				return style;
			}
		}
		return LUNGE;
	}
}
