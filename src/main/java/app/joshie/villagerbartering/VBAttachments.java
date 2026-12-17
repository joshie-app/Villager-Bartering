package app.joshie.villagerbartering;

import com.mojang.serialization.Codec;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

public class VBAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VillagerBartering.MOD_ID);

    public static final Supplier<AttachmentType<Integer>> EMERALD_BANK = ATTACHMENT_TYPES.register("emerald_bank", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    public static final Supplier<AttachmentType<BarterState>> BARTER_STATE = ATTACHMENT_TYPES.register("barter_state", () -> AttachmentType.builder(BarterState::new).build());

    public static class BarterState {
        public long inspectUntil;
        @Nullable
        public UUID payer;
        public ItemStack display = ItemStack.EMPTY;
        public long nextShowcaseSwap;
        public long glanceUntil;
    }
}
