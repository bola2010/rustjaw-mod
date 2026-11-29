package dev.rustjaw;

import dev.rustjaw.command.RustjawCommands;
import dev.rustjaw.haunt.HauntManager;
import dev.rustjaw.network.RustjawNetwork;
import dev.rustjaw.registry.RustjawEntities;
import dev.rustjaw.registry.RustjawItems;
import dev.rustjaw.registry.RustjawSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Rustjaw implements ModInitializer {
	public static final String MOD_ID = "rustjaw";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		RustjawSounds.init();
		RustjawEntities.init();
		RustjawItems.init();
		RustjawNetwork.init();
		HauntManager.init();
		RustjawCommands.init();
		LOGGER.info("Rustjaw is awake. Don't look away.");
	}
}
