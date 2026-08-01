package dev.joshieman.villagerbartering;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class VBAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VillagerBartering.MOD_ID);

    public static final Supplier<AttachmentType<Integer>> EMERALD_BANK = ATTACHMENT_TYPES.register("emerald_bank", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
}
