package dev.joshieman.villagerbartering;

import net.neoforged.neoforge.common.ModConfigSpec;

public class VBConfig {
    public enum SamplingMode {
        FLAT,
        SKEW
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BARTER_COST;
    public static final ModConfigSpec.IntValue BARTER_COOLDOWN_TICKS;
    public static final ModConfigSpec.EnumValue<SamplingMode> SAMPLING_MODE;
    public static final ModConfigSpec.DoubleValue SKEW_STRENGTH;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("bartering");
        BARTER_COST = builder
                .comment("Flat emerald cost per barter drop. Every pool entry costs the same;",
                        "item quality is gated by leveling/skew and luck, never by per-item price.")
                .defineInRange("barter_cost", 8, 1, 1024);
        BARTER_COOLDOWN_TICKS = builder
                .comment("Ticks the barterer spends inspecting the emeralds (looking down, holding them out)",
                        "after the threshold is met, before the drop appears. 0 = instant. No pickup during it.")
                .defineInRange("barter_cooldown_ticks", 60, 0, 1200);
        SAMPLING_MODE = builder
                .comment("FLAT: sample by authored weights, level is ignored.",
                        "SKEW: villager level lifts rare (low-weight) entries; see skew_strength.")
                .defineEnum("sampling_mode", SamplingMode.SKEW);
        SKEW_STRENGTH = builder
                .comment("Skew mode only. Strength of the level-scaled exponent applied to inverse rarity.",
                        "0 behaves exactly like FLAT. Higher values make leveling matter more.")
                .defineInRange("skew_strength", 0.5D, 0.0D, 10.0D);
        builder.pop();

        SPEC = builder.build();
    }
}
