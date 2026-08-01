package dev.joshieman.villagerbartering.barter;

import dev.joshieman.villagerbartering.VillagerBartering;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

public class PoolResolver {
    public enum Gate {
        BARTER,
        NITWIT_SINK,
        REFUSE
    }

    private static final Set<ResourceLocation> WARNED_MISSING = ConcurrentHashMap.newKeySet();

    public static Gate gate(Mob mob, ServerLevel level) {
        if (mob.isBaby()) {
            return Gate.REFUSE;
        }
        if (mob instanceof VillagerDataHolder holder) {
            VillagerProfession profession = holder.getVillagerData().getProfession();
            if (profession == VillagerProfession.NONE) {
                return Gate.REFUSE;
            }
            if (profession == VillagerProfession.NITWIT) {
                return Gate.NITWIT_SINK;
            }
            if (get(level, professionTableId(profession)) != null) {
                return Gate.BARTER;
            }
        }
        if (get(level, entityTableId(mob.getType())) != null) {
            return Gate.BARTER;
        }
        warnMissing(mob);
        return Gate.REFUSE;
    }

    @Nullable
    public static LootTable resolveTable(Mob mob, ServerLevel level) {
        if (mob instanceof VillagerDataHolder holder) {
            VillagerProfession profession = holder.getVillagerData().getProfession();
            if (profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT) {
                LootTable table = get(level, professionTableId(profession));
                if (table != null) {
                    return table;
                }
            }
        }
        return get(level, entityTableId(mob.getType()));
    }

    public static ResourceLocation professionTableId(VillagerProfession profession) {
        ResourceLocation key = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        return VillagerBartering.modLoc("bartering/profession/" + key.getNamespace() + "/" + key.getPath());
    }

    public static ResourceLocation entityTableId(EntityType<?> type) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return VillagerBartering.modLoc("bartering/entity/" + key.getNamespace() + "/" + key.getPath());
    }

    @Nullable
    private static LootTable get(ServerLevel level, ResourceLocation id) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        return table == LootTable.EMPTY ? null : table;
    }

    private static void warnMissing(Mob mob) {
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (WARNED_MISSING.add(typeId)) {
            VillagerBartering.LOGGER.warn(
                    "{} is tagged {} but has no barter loot table at {} (or a matching profession table). Refusing emeralds until a table is authored.",
                    typeId, "villagerbartering:barterers", entityTableId(mob.getType()));
        }
    }
}
