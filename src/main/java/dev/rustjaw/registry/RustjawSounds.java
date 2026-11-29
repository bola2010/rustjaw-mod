package dev.rustjaw.registry;

import dev.rustjaw.Rustjaw;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class RustjawSounds {
	public static final SoundEvent JUMPSCARE = register("jumpscare");
	public static final SoundEvent FOOTSTEP = register("footstep");
	public static final SoundEvent SERVO = register("servo");
	public static final SoundEvent JAW_CLACK = register("jaw_clack");
	public static final SoundEvent STINGER = register("stinger");
	public static final SoundEvent MUSIC_BOX = register("music_box");
	public static final SoundEvent WHISPER = register("whisper");
	public static final SoundEvent STATIC_BURST = register("static_burst");
	public static final SoundEvent HEARTBEAT = register("heartbeat");
	public static final SoundEvent AMBIENT_DRONE = register("ambient_drone");
	public static final SoundEvent DISTANT_BANG = register("distant_bang");
	public static final SoundEvent HURT = register("hurt");
	public static final SoundEvent DEATH = register("death");
	public static final SoundEvent REMOTE_CLICK = register("remote_click");

	private RustjawSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = Rustjaw.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
