package dev.joshieman.villagerbartering.barter;

import dev.joshieman.villagerbartering.VBConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import org.jetbrains.annotations.Nullable;

public final class BarterSampler {
    public record Pick(LootPoolEntry entry, int authoredWeight, int totalAuthoredWeight, int entryCount) {}

    @Nullable
    public static Pick pick(LootTable table, LootContext context, int villagerLevel) {
        List<LootPoolEntry> entries = new ArrayList<>();
        for (LootPool pool : table.pools) {
            for (LootPoolEntryContainer container : pool.entries) {
                container.expand(context, entries::add);
            }
        }
        if (entries.isEmpty()) {
            return null;
        }

        int count = entries.size();
        int[] weights = new int[count];
        int totalWeight = 0;
        for (int i = 0; i < count; i++) {
            weights[i] = Math.max(0, entries.get(i).getWeight(0.0F));
            totalWeight += weights[i];
        }
        if (totalWeight <= 0) {
            return null;
        }

        double exponent = exponentFor(villagerLevel);
        double[] adjusted = new double[count];
        double totalAdjusted = 0.0D;
        for (int i = 0; i < count; i++) {
            adjusted[i] = weights[i] > 0 ? Math.pow(weights[i], exponent) : 0.0D;
            totalAdjusted += adjusted[i];
        }

        double roll = context.getRandom().nextDouble() * totalAdjusted;
        int chosen = count - 1;
        for (int i = 0; i < count; i++) {
            roll -= adjusted[i];
            if (roll < 0.0D) {
                chosen = i;
                break;
            }
        }
        return new Pick(entries.get(chosen), Math.max(1, weights[chosen]), totalWeight, count);
    }

    private static double exponentFor(int villagerLevel) {
        if (VBConfig.SAMPLING_MODE.get() == VBConfig.SamplingMode.FLAT) {
            return 1.0D;
        }
        double skew = VBConfig.SKEW_STRENGTH.get();
        return 1.0D / (1.0D + skew * Math.max(0, villagerLevel - 1));
    }
}
