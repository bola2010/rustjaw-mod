package dev.rustjaw;

import dev.rustjaw.entity.RustjawEntity;
import dev.rustjaw.haunt.HauntManager;
import dev.rustjaw.network.RemoteActionPayload;
import dev.rustjaw.registry.RustjawEntities;
import dev.rustjaw.registry.RustjawSounds;
import java.util.ArrayList;
import java.util.List;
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

	private RustjawActions() {
	}

	public static void handleRemote(ServerPlayer player, int action) {
		switch (action) {
			case RemoteActionPayload.SUMMON_HUNT -> summon(player, false);
			case RemoteActionPayload.SUMMON_BEHIND -> summon(player, true);
			case RemoteActionPayload.TOGGLE_HAUNT -> {
				MinecraftServer server = player.level().getServer();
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
