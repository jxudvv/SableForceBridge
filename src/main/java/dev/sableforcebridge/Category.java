package dev.sableforcebridge;

/** Class names avoid loading optional addon classes on either side. */
public enum Category {
    PROPULSION, MECHANICAL, UNCLASSIFIED, DRAG, CONSTRAINT, FLUID_BUOYANCY, FLUID_DRAG, RESIDUAL;

    public static Category forActor(String name) {
        return switch (name) {
            case "dev.devce.rocketnautics.content.blocks.BoosterThrusterBlockEntity",
                 "dev.devce.rocketnautics.content.blocks.CreativeThrusterBlockEntity",
                 "dev.devce.rocketnautics.content.blocks.RCSThrusterBlockEntity",
                 "dev.devce.rocketnautics.content.blocks.RocketThrusterBlockEntity",
                 "dev.devce.rocketnautics.content.blocks.VectorThrusterBlockEntity",
                 "dev.devce.rocketnautics.content.blocks.ThrusterMountBlockEntity",
                 "com.maxenonyme.highseas.block.entity.BoatEngineBlockEntity" -> PROPULSION;
            case "dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity",
                 "dev.simulated_team.simulated.content.blocks.spring.SpringBlockEntity",
                 "dev.qwxon.tracks.content.blocks.sable_track.SableTrackBlockEntity",
                 "com.enxv.aerouniversaljoint.content.HydraulicConnectionHeadBlockEntity",
                 "com.enxv.aerouniversaljoint.content.UniversalJointBlockEntity",
                 "com.maxenonyme.theabyss.block.entity.SubmarineLianaBlockEntity" -> MECHANICAL;
            default -> UNCLASSIFIED;
        };
    }
}
