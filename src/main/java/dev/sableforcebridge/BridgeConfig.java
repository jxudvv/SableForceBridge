package dev.sableforcebridge;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class BridgeConfig {
    static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CONSTRAINTS;
    public static final ModConfigSpec.BooleanValue RESIDUAL;

    static {
        var builder = new ModConfigSpec.Builder();
        CONSTRAINTS = builder.comment("Track estimated linear reactions at fixed and rotary joints.")
                .define("trackConstraintReactions", true);
        RESIDUAL = builder.comment("Estimate the net force left after subtracting gravity and recorded forces.")
                .define("trackResidualForce", false);
        SPEC = builder.build();
    }

    private BridgeConfig() {}
}
