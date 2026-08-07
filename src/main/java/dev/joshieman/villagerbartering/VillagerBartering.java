package dev.joshieman.villagerbartering;

import dev.joshieman.villagerbartering.barter.BarterHandler;
import dev.joshieman.villagerbartering.compat.ThiefCompat;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VillagerBartering.MOD_ID)
public class VillagerBartering {
    public static final String MOD_ID = "villagerbartering";
    public static final String MOD_NAME = "Villager Bartering";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    public VillagerBartering(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, VBConfig.SPEC);

        VBAttachments.ATTACHMENT_TYPES.register(modEventBus);

        NeoForge.EVENT_BUS.addListener(BarterHandler::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(BarterHandler::onEntityTick);

        if (ModList.get().isLoaded("thief")) {
            ThiefCompat.init();
        }
    }

    public static ResourceLocation modLoc(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
