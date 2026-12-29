package dev.sableforcebridge;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class BridgeConfig {
    static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CONSTRAINTS;
    public static final ModConfigSpec.BooleanValue RESIDUAL;
    public static final ModConfigSpec.BooleanValue FLUID_BUOYANCY;
    public static final ModConfigSpec.BooleanValue FLUID_DRAG;
    static final ModConfigSpec.BooleanValue FORCE_LOG;
    public static final ModConfigSpec.BooleanValue FLUID_STATS;
    public static final ModConfigSpec.BooleanValue CACHE_LOG;
    public static final ModConfigSpec.IntValue FLUID_SCAN_LIMIT;

    static {
        var builder = new ModConfigSpec.Builder();
        FLUID_SCAN_LIMIT = builder.comment("Maximum local bounding box volume per body, including air.",
                        "Liquid cell checks are capped at twice this value per tick. Larger limits can increase tick time.")
                .defineInRange("fluidScanVolumeLimit", FluidForces.DEFAULT_LIMIT, 2048, 1048576);

        builder.push("tracking");
        CONSTRAINTS = builder.comment("Track estimated linear reactions at fixed and rotary joints.")
                .define("trackConstraintReactions", true);
        RESIDUAL = builder.comment("Estimate the net force left after subtracting gravity and recorded forces.")
                .define("trackResidualForce", true);
        FLUID_BUOYANCY = builder.comment("May affect performance on large vehicles. Estimate buoyancy in water and lava (experimental).")
                .define("trackWaterBuoyancy", false);
        FLUID_DRAG = builder.comment("May affect performance on large vehicles. Estimate net drag in water and lava (experimental).")
                .define("trackWaterDrag", false);
        builder.pop();

        builder.push("debug");
        FORCE_LOG = builder.comment("Log detailed force tracking for troubleshooting. Can produce large logs and slow down the server.")
                .define("logForceTracking", false);
        FLUID_STATS = builder.comment("Log per-body fluid scan statistics every 100 attempts and when tracking stops.")
                .define("logFluidScanStats", false);
        CACHE_LOG = builder.comment("Log fluid hull cache invalidations and frequent block updates on tracked bodies.")
                .define("logFluidCacheInvalidations", false);
        builder.pop();
        SPEC = builder.build();
    }

    static void onConfig(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            Step.configureTrace(!(event instanceof ModConfigEvent.Unloading) && FORCE_LOG.get());
        }
    }

    private BridgeConfig() {}
}
