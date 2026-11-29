package dev.rustjaw;

import dev.rustjaw.entity.RustjawEntity;
import dev.rustjaw.haunt.HauntManager;
import dev.rustjaw.network.RemoteActionPayload;
import dev.rustjaw.registry.RustjawEntities;
import dev.rustjaw.registry.RustjawSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;

/** Shared server-side actions used by the remote and by /rustjaw. */
public final class RustjawActions {
	public static final int MAX_AWAKE = 3;
	/** Minimum ticks between two remote actions from the same player. */
	private static final int PLAYER_COOLDOWN_TICKS = 20;
	/** Minimum ticks between two haunt toggles server-wide (each one runs commands and writes a file). */
	private static final int HAUNT_TOGGLE_COOLDOWN_TICKS = 100;

	private static final Map<UUID, Integer> LAST_ACTION_TICK = new HashMap<>();
	private static int lastHauntToggleTick = Integer.MIN_VALUE / 2;

	private RustjawActions() {
	}

	public static void forget(UUID player) {
		LAST_ACTION_TICK.remove(player);
	}

	/**
	 * Remote packets come from any player holding the (craftable) remote, so every
	 * action is rate limited per player, and the world-wide haunt toggle also globally.
	 */
	public static void handleRemote(ServerPlayer player, int action) {
		MinecraftServer server = player.level().getServer();
		int now = server.getTickCount();
		Integer last = LAST_ACTION_TICK.get(player.getUUID());
		if (last != null && now - last < PLAYER_COOLDOWN_TICKS) {
			return;
		}
		LAST_ACTION_TICK.put(player.getUUID(), now);

		switch (action) {
			case RemoteActionPayload.SUMMON_HUNT -> summon(player, false);
			case RemoteActionPayload.SUMMON_BEHIND -> summon(player, true);
			case RemoteActionPayload.TOGGLE_HAUNT -> {
				if (now - lastHauntToggleTick < HAUNT_TOGGLE_COOLDOWN_TICKS) {
					player.sendOverlayMessage(Component.translatable("message.rustjaw.wait").withStyle(ChatFormatting.GRAY));
					return;
				}
				lastHauntToggleTick = now;
				HauntManager.setActive(server, !HauntManager.isActive(server));
			}
			case RemoteActionPayload.DISMISS -> dismissAll(player.level().getServer(), player);
			case RemoteActionPayload.TEST_JUMPSCARE -> RustjawEntity.scare(player);
			default -> {
			}
		}
	}

	/** Spawns a Rustjaw hunting {@code player}. Returns false if the limit is hit or no spot was found. */
	public static boolean summon(ServerPlayer player, boolean rightBehind) {
		ServerLevel level = player.level();
		if (countAwake(level) >= MAX_AWAKE) {
			player.sendOverlayMessage(Component.translatable("message.rustjaw.too_many").withStyle(ChatFormatting.DARK_RED));
			return false;
		}
		RustjawEntity rustjaw = RustjawEntities.RUSTJAW.create(level, EntitySpawnReason.COMMAND);
		if (rustjaw == null) {
			return false;
		}
		rustjaw.setPos(player.getX(), player.getY(), player.getZ());
		level.addFreshEntity(rustjaw);
		boolean placed = rightBehind
			? rustjaw.teleportNear(level, player, 2.5, 4.0, false)
			: (rustjaw.teleportNear(level, player, 22.0, 32.0, true) || rustjaw.teleportNear(level, player, 16.0, 26.0, false));
		if (!placed) {
			rustjaw.discard();
			player.sendOverlayMessage(Component.translatable("message.rustjaw.no_room").withStyle(ChatFormatting.GRAY));
			return false;
		}
		rustjaw.setTarget(player);
		if (rightBehind) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), RustjawSounds.SERVO, SoundSource.HOSTILE, 1.4F, 0.6F);
			player.sendOverlayMessage(Component.translatable("message.rustjaw.behind").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		} else {
			level.playSound(null, rustjaw.getX(), rustjaw.getY(), rustjaw.getZ(), RustjawSounds.DISTANT_BANG, SoundSource.HOSTILE, 3.0F, 0.8F);
			player.sendOverlayMessage(Component.translatable("message.rustjaw.hunt").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		}
		return true;
	}

	public static int countAwake(ServerLevel level) {
		return level.getEntities(RustjawEntities.RUSTJAW, e -> e.isAlive()).size();
	}

	public static int dismissAll(MinecraftServer server, ServerPlayer requester) {
		int count = 0;
		for (ServerLevel level : server.getAllLevels()) {
			List<RustjawEntity> all = new ArrayList<>(level.getEntities(RustjawEntities.RUSTJAW, e -> true));
			for (RustjawEntity rustjaw : all) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, rustjaw.getX(), rustjaw.getY() + 1.0, rustjaw.getZ(), 30, 0.4, 1.0, 0.4, 0.02);
				level.playSound(null, rustjaw.getX(), rustjaw.getY(), rustjaw.getZ(), RustjawSounds.DEATH, SoundSource.HOSTILE, 1.0F, 1.2F);
				rustjaw.discard();
				count++;
			}
		}
		if (requester != null) {
			requester.sendOverlayMessage(Component.translatable("message.rustjaw.dismissed", count).withStyle(ChatFormatting.GRAY));
		}
		return count;
	}
}
