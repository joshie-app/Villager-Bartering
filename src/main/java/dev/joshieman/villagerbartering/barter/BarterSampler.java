package dev.joshieman.villagerbartering.barter;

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
    public static Pick pick(LootTable table, LootContext context) {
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

        int roll = context.getRandom().nextInt(totalWeight);
        int chosen = count - 1;
        for (int i = 0; i < count; i++) {
            roll -= weights[i];
            if (roll < 0) {
                chosen = i;
                break;
            }
        }
        return new Pick(entries.get(chosen), Math.max(1, weights[chosen]), totalWeight, count);
    }
}
