package de.fpvdrone;

import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Meldet je Drohnentyp einen Gegenstand an. */
public final class FpvDrone implements ModInitializer {
    public static final Item[] ITEMS = new Item[DroneType.values().length];

    @Override
    public void onInitialize() {
        for (DroneType type : DroneType.values()) {
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
                    Identifier.fromNamespaceAndPath("fpvdrone", type.name().toLowerCase(Locale.ROOT)));
            Item item = new Item(new Item.Properties().setId(key).stacksTo(1));
            Registry.register(BuiltInRegistries.ITEM, key, item);
            ITEMS[type.ordinal()] = item;
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> {
            for (Item item : ITEMS) tab.accept(item);
        });
    }
}
