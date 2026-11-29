package dev.rustjaw.item;

import dev.rustjaw.registry.RustjawSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Right-click opens the Showtime Remote menu (client side). The menu sends
 * {@link dev.rustjaw.network.RemoteActionPayload}s back to the server.
 */
public class ShowtimeRemoteItem extends Item {
	/** Set by the client entrypoint; a no-op on dedicated servers. */
	public static Runnable clientOpenScreen = () -> {
	};

	public ShowtimeRemoteItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			clientOpenScreen.run();
		} else {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), RustjawSounds.REMOTE_CLICK, SoundSource.PLAYERS, 0.7F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}
}
