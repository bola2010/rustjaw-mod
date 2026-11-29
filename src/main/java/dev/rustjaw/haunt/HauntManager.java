package dev.rustjaw.haunt;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.network.RustjawNetwork;
import dev.rustjaw.registry.RustjawSounds;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * The "haunting": a world-wide scary ambience that can be toggled from the
 * Showtime Remote or /rustjaw haunt. While active it keeps the night and the
 * storm going and torments every player with flickering lights, darkness
 * pulses, footsteps behind them, whispers, a far-away music box and ash.
 * Clients additionally get heavy red fog and a vignette (see client package).
 */
public final class HauntManager {
	private static final String STATE_FILE = "rustjaw_haunt.txt";
	private static final int WHISPER_COUNT = 10;

	private static boolean active;
	private static long ticks;
	private static final List<Scheduled> SCHEDULED = new ArrayList<>();

	private record Scheduled(long due, Runnable action) {
	}

	private HauntManager() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(HauntManager::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			active = false;
			SCHEDULED.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(HauntManager::tick);
	}

	public static boolean isActive(MinecraftServer server) {
		return active;
	}

	public static void setActive(MinecraftServer server, boolean value) {
		if (active == value) {
			return;
		}
		active = value;
		save(server);
		if (value) {
			run(server, "time set midnight");
			run(server, "weather thunder 12000");
		} else {
			run(server, "weather clear");
			run(server, "time set day");
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			RustjawNetwork.sendHauntState(player, value);
			if (value) {
				player.sendSystemMessage(Component.translatable("message.rustjaw.haunt_on").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
				playTo(player, RustjawSounds.STINGER, 0.0, 1.0F, 0.8F);
			} else {
				player.sendSystemMessage(Component.translatable("message.rustjaw.haunt_off").withStyle(ChatFormatting.GOLD));
			}
		}
	}

	// ------------------------------------------------------------------ persistence

	private static Path stateFile(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve(STATE_FILE);
	}

	private static void load(MinecraftServer server) {
		try {
			Path file = stateFile(server);
			active = Files.exists(file) && Files.readString(file, StandardCharsets.UTF_8).trim().equals("active=true");
		} catch (IOException e) {
			Rustjaw.LOGGER.warn("Could not read haunt state", e);
			active = false;
		}
	}

	private static void save(MinecraftServer server) {
		try {
			Files.writeString(stateFile(server), "active=" + active + "\n", StandardCharsets.UTF_8);
		} catch (IOException e) {
			Rustjaw.LOGGER.warn("Could not save haunt state", e);
		}
	}

	private static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}

	// ------------------------------------------------------------------ ticking

	private static void tick(MinecraftServer server) {
		ticks++;
		runScheduled();
		if (!active) {
			return;
		}
		ServerLevel overworld = server.overworld();
		if (ticks % 200 == 0) {
			if (overworld.isBrightOutside()) {
				run(server, "time set midnight");
			}
			if (!overworld.isThundering()) {
				run(server, "weather thunder 12000");
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if (ticks % 10 == 0) {
				ashAround(player);
			}
			if (ticks % 20 == (player.getId() & 15)) {
				torment(player);
			}
		}
	}

	private static void ashAround(ServerPlayer player) {
		ServerLevel level = player.level();
		level.sendParticles(player, ParticleTypes.ASH, false, false, player.getX(), player.getY() + 1.5, player.getZ(), 40, 8.0, 4.0, 8.0, 0.0);
		level.sendParticles(player, ParticleTypes.WHITE_ASH, false, false, player.getX(), player.getY() + 1.5, player.getZ(), 6, 6.0, 3.0, 6.0, 0.0);
	}

	/** Roll for one random scare event for this player (called once a second). */
	private static void torment(ServerPlayer player) {
		RandomSource random = player.getRandom();
		float roll = random.nextFloat();
		if (roll < 0.035F) {
			// darkness pulse + heartbeat
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100 + random.nextInt(80), 0, false, false));
			playTo(player, RustjawSounds.HEARTBEAT, 0.0, 1.0F, 0.9F);
		} else if (roll < 0.08F) {
			flickerLights(player, random);
		} else if (roll < 0.11F) {
			footstepsBehind(player, random);
		} else if (roll < 0.14F) {
			playTo(player, RustjawSounds.WHISPER, 2.5, 0.9F, 0.8F + random.nextFloat() * 0.3F);
		} else if (roll < 0.16F) {
			playTo(player, RustjawSounds.DISTANT_BANG, 24.0, 2.5F, 0.8F + random.nextFloat() * 0.3F);
		} else if (roll < 0.17F) {
			playTo(player, RustjawSounds.MUSIC_BOX, 18.0, 1.6F, 0.95F);
		} else if (roll < 0.19F) {
			playTo(player, RustjawSounds.STATIC_BURST, 0.0, 0.5F, 1.0F);
		} else if (roll < 0.205F) {
			playTo(player, RustjawSounds.AMBIENT_DRONE, 6.0, 1.0F, 0.8F);
		} else if (roll < 0.235F) {
			int line = random.nextInt(WHISPER_COUNT);
			player.sendOverlayMessage(Component.translatable("whisper.rustjaw." + line).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		}
	}

	private static void flickerLights(ServerPlayer player, RandomSource random) {
		int flickers = 2 + random.nextInt(3);
		long at = ticks;
		for (int i = 0; i < flickers; i++) {
			at += 3 + random.nextInt(6);
			schedule(at, () -> {
				if (!player.isRemoved()) {
					player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 4, 0, false, false));
				}
			});
		}
		playTo(player, RustjawSounds.STATIC_BURST, 0.0, 0.25F, 1.6F);
	}

	private static void footstepsBehind(ServerPlayer player, RandomSource random) {
		int steps = 3 + random.nextInt(3);
		for (int i = 0; i < steps; i++) {
			double distance = 6.0 - i * 0.9;
			schedule(ticks + 9L * i, () -> {
				if (player.isRemoved()) {
					return;
				}
				float yaw = player.getYRot() + 180.0F;
				Vec3 pos = player.position().add(-Mth.sin(yaw * Mth.DEG_TO_RAD) * distance, 0.0, Mth.cos(yaw * Mth.DEG_TO_RAD) * distance);
				player.connection.send(soundPacket(player, RustjawSounds.FOOTSTEP, pos, 1.3F, 0.9F + player.getRandom().nextFloat() * 0.1F));
			});
		}
	}

	/** Plays a sound only this player can hear, {@code distance} blocks away in a random direction. */
	private static void playTo(ServerPlayer player, SoundEvent sound, double distance, float volume, float pitch) {
		float angle = player.getRandom().nextFloat() * Mth.TWO_PI;
		Vec3 pos = player.position().add(Mth.cos(angle) * distance, 1.0, Mth.sin(angle) * distance);
		player.connection.send(soundPacket(player, sound, pos, volume, pitch));
	}

	private static net.minecraft.network.protocol.game.ClientboundSoundPacket soundPacket(ServerPlayer player, SoundEvent sound, Vec3 pos, float volume, float pitch) {
		return new net.minecraft.network.protocol.game.ClientboundSoundPacket(
			net.minecraft.core.Holder.direct(sound), SoundSource.AMBIENT, pos.x, pos.y, pos.z, volume, pitch, player.getRandom().nextLong()
		);
	}

	private static void schedule(long due, Runnable action) {
		SCHEDULED.add(new Scheduled(due, action));
	}

	private static void runScheduled() {
		if (SCHEDULED.isEmpty()) {
			return;
		}
		List<Runnable> due = new ArrayList<>();
		for (Iterator<Scheduled> it = SCHEDULED.iterator(); it.hasNext(); ) {
			Scheduled s = it.next();
			if (s.due() <= ticks) {
				due.add(s.action());
				it.remove();
			}
		}
		due.forEach(Runnable::run);
	}
}
