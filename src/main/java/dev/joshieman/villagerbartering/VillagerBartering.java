package dev.joshieman.villagerbartering;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VillagerBartering.MOD_ID)
public class VillagerBartering {
    public static final String MOD_ID = "villagerbartering";
    public static final String MOD_NAME = "Villager Bartering";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    public VillagerBartering(IEventBus modEventBus) {}

    public static ResourceLocation modLoc(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
