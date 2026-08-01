package dev.joshieman.villagerbartering;

import net.neoforged.neoforge.common.ModConfigSpec;

public class VBConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BARTER_COST;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("bartering");
        BARTER_COST = builder
                .comment("Flat emerald cost per barter drop. Every pool entry costs the same;",
                        "item quality is gated by leveling/skew and luck, never by per-item price.")
                .defineInRange("barter_cost", 8, 1, 1024);
        builder.pop();

        SPEC = builder.build();
    }
}
