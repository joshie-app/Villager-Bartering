package dev.joshieman.villagerbartering;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public class VBTags {
    public static final TagKey<EntityType<?>> BARTERERS = TagKey.create(Registries.ENTITY_TYPE, VillagerBartering.modLoc("barterers"));
}
