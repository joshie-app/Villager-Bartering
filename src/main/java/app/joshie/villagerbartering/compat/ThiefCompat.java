package app.joshie.villagerbartering.compat;

import app.joshie.villagerbartering.barter.ThiefHook;
import io.github.mortuusars.thief.world.Reputation;
import net.minecraft.world.entity.npc.Villager;

public final class ThiefCompat {
    public static void init() {
        ThiefHook.install((mob, player) -> !(mob instanceof Villager villager) || Reputation.fromValue(villager, player).canTrade());
    }

    private ThiefCompat() {}
}
