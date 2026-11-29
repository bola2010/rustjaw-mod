package dev.rustjaw.registry;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.item.ShowtimeRemoteItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

public final class RustjawItems {
	public static final ResourceKey<Item> REMOTE_KEY = ResourceKey.create(Registries.ITEM, Rustjaw.id("showtime_remote"));
	public static final Item SHOWTIME_REMOTE = Registry.register(
		BuiltInRegistries.ITEM, REMOTE_KEY, new ShowtimeRemoteItem(new Item.Properties().setId(REMOTE_KEY).stacksTo(1).rarity(Rarity.UNCOMMON))
	);

	public static final ResourceKey<Item> SPAWN_EGG_KEY = ResourceKey.create(Registries.ITEM, Rustjaw.id("rustjaw_spawn_egg"));
	public static final Item RUSTJAW_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM, SPAWN_EGG_KEY, new SpawnEggItem(new Item.Properties().setId(SPAWN_EGG_KEY).spawnEgg(RustjawEntities.RUSTJAW))
	);

	private RustjawItems() {
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
			.register(out -> out.accept(new ItemStack(RUSTJAW_SPAWN_EGG), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(out -> out.accept(new ItemStack(SHOWTIME_REMOTE), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
