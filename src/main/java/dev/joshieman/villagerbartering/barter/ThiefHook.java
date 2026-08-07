package dev.joshieman.villagerbartering.barter;

import java.util.function.BiPredicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public final class ThiefHook {
    private static BiPredicate<Mob, Player> canBarterCheck;

    public static void install(BiPredicate<Mob, Player> canBarter) {
        canBarterCheck = canBarter;
    }

    public static boolean canBarter(Mob mob, Player player) {
        return canBarterCheck == null || canBarterCheck.test(mob, player);
    }

    private ThiefHook() {}
}
