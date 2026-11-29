package dev.rustjaw.command;

import dev.rustjaw.RustjawActions;
import dev.rustjaw.entity.RustjawEntity;
import dev.rustjaw.haunt.HauntManager;
import dev.rustjaw.registry.RustjawItems;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /rustjaw summon [hunt|behind] | dismiss | haunt on|off | jumpscare &lt;targets&gt; | remote
 */
public final class RustjawCommands {
	private RustjawCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("rustjaw")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("summon")
					.executes(c -> summon(c.getSource(), false))
					.then(Commands.literal("hunt").executes(c -> summon(c.getSource(), false)))
					.then(Commands.literal("behind").executes(c -> summon(c.getSource(), true))))
				.then(Commands.literal("dismiss").executes(c -> {
					int n = RustjawActions.dismissAll(c.getSource().getServer(), c.getSource().getPlayer());
					c.getSource().sendSuccess(() -> Component.literal("Dismissed " + n + " animatronic(s)."), true);
					return n;
				}))
				.then(Commands.literal("haunt")
					.then(Commands.literal("on").executes(c -> haunt(c.getSource(), true)))
					.then(Commands.literal("off").executes(c -> haunt(c.getSource(), false))))
				.then(Commands.literal("jumpscare")
					.then(Commands.argument("targets", EntityArgument.players()).executes(c -> {
						int n = 0;
						for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
							RustjawEntity.scare(p);
							n++;
						}
						return n;
					})))
				.then(Commands.literal("remote").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					p.getInventory().add(new ItemStack(RustjawItems.SHOWTIME_REMOTE));
					return 1;
				}))
		));
	}

	private static int summon(CommandSourceStack source, boolean behind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		return RustjawActions.summon(player, behind) ? 1 : 0;
	}

	private static int haunt(CommandSourceStack source, boolean on) {
		HauntManager.setActive(source.getServer(), on);
		source.sendSuccess(() -> Component.literal("Haunting " + (on ? "started" : "ended") + "."), true);
		return 1;
	}
}
