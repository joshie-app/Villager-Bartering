package dev.joshieman.villagerbartering.compat;

import dev.joshieman.villagerbartering.barter.ThiefHook;
import io.github.mortuusars.thief.world.Reputation;
import net.minecraft.world.entity.npc.Villager;

public final class ThiefCompat {
    public static void init() {
        ThiefHook.install((mob, player) -> !(mob instanceof Villager villager) || Reputation.fromValue(villager, player).canTrade());
    }

    private ThiefCompat() {}
}
