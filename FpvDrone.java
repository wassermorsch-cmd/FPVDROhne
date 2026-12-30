package de.fpvdrone;

import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Meldet Drohnen (zum Hinstellen), Fernbedienung und Goggles an. */
public final class FpvDrone implements ModInitializer {
    public static final Item[] ITEMS = new Item[DroneType.values().length];
    public static final Block[] BLOCKS = new Block[DroneType.values().length];
    public static Item REMOTE;
    public static Item GOGGLES;
    public static Item POSE;
    public static Block STARTPLATZ;
    public static Item STARTPLATZ_ITEM;

    @Override
    public void onInitialize() {
        for (DroneType type : DroneType.values()) {
            String name = type.name().toLowerCase(Locale.ROOT);
            ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
            Block block = new Block(BlockBehaviour.Properties.of().setId(blockKey)
                    .instabreak().noCollision().noOcclusion());
            Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
            BLOCKS[type.ordinal()] = block;

            ResourceKey<Item> itemKey = itemKey(name);
            Item item = new BlockItem(block, new Item.Properties().setId(itemKey)
                    .useBlockDescriptionPrefix().stacksTo(1));
            Registry.register(BuiltInRegistries.ITEM, itemKey, item);
            ITEMS[type.ordinal()] = item;
        }

        // Startplatz: flache Platte mit H (muss registriert bleiben, damit aeltere Welten laden)
        ResourceKey<Block> padKey = ResourceKey.create(Registries.BLOCK, id("startplatz"));
        STARTPLATZ = Registry.register(BuiltInRegistries.BLOCK, padKey,
                new CarpetBlock(BlockBehaviour.Properties.of().setId(padKey).strength(0.5f).lightLevel(st -> 5)));
        ResourceKey<Item> padItemKey = itemKey("startplatz");
        STARTPLATZ_ITEM = Registry.register(BuiltInRegistries.ITEM, padItemKey,
                new BlockItem(STARTPLATZ, new Item.Properties().setId(padItemKey).useBlockDescriptionPrefix()));

        ResourceKey<Item> remoteKey = itemKey("remote");
        Item remote = new Item(new Item.Properties().setId(remoteKey).stacksTo(1));
        Registry.register(BuiltInRegistries.ITEM, remoteKey, remote);
        REMOTE = remote;

        ResourceKey<Item> poseKey = itemKey("pose");
        POSE = new Item(new Item.Properties().setId(poseKey).stacksTo(1));
        Registry.register(BuiltInRegistries.ITEM, poseKey, POSE);

        ResourceKey<Item> gogglesKey = itemKey("goggles");
        Item goggles = new Item(new Item.Properties().setId(gogglesKey).stacksTo(1)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).build()));
        Registry.register(BuiltInRegistries.ITEM, gogglesKey, goggles);
        GOGGLES = goggles;

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> {
            for (Item item : ITEMS) tab.accept(item);
            tab.accept(STARTPLATZ_ITEM);
            tab.accept(remote);
            tab.accept(goggles);
        });
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("fpvdrone", name);
    }

    private static ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, id(name));
    }
}
