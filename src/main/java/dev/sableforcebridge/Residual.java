package dev.sableforcebridge;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.List;

import static dev.sableforcebridge.Matcher.Sample;

/** One tracked body's state just before external impulses in a Sable substep. */
record Residual(double mass, Vector3d before, Quaterniond orientation) {
    static Residual snapshot(SubLevelPhysicsSystem system, ServerSubLevel body) {
        var data = body.getMassTracker();
        if (data == null || data.isInvalid() || !(data.getMass() > 0) || !Double.isFinite(data.getMass())) return null;
        var velocity = system.getPhysicsHandle(body).getLinearVelocity(new Vector3d());
        if (!velocity.isFinite()) return null;
        return new Residual(data.getMass(), velocity, new Quaterniond(body.logicalPose().orientation()));
    }

    Sample estimate(ServerSubLevel body, Vector3dc after, Vector3dc gravity, double dt,
                    List<Sample> extras, Sample damping) {
        if (!(dt > 0) || !Double.isFinite(dt) || body.getMassTracker().getMass() != mass) return null;
        var center = body.getMassTracker().getCenterOfMass();
        if (center == null || !center.isFinite()) return null;

        // Native records and deduplicated extras use the pre-solve local axes.
        // Read before installing our overlay. Gravity is applied by the scene separately.
        var known = new Vector3d();
        var groups = body.getQueuedForceGroups();
        if (groups != null) {
            for (var group : groups.values()) {
                for (var point : group.getRecordedPointForces()) known.add(point.force());
            }
        }
        // Fluid and damping already use the post-solve axes. Keep those separate.
        var postSolve = new Vector3d();
        for (var sample : extras) {
            switch (sample.category()) {
                case FLUID_BUOYANCY, FLUID_DRAG -> postSolve.add(sample.impulse());
                default -> known.add(sample.impulse());
            }
        }
        orientation.transform(known);
        var impulse = new Vector3d(after).sub(before).fma(-dt, gravity).mul(mass).sub(known);
        body.logicalPose().transformNormalInverse(impulse);
        impulse.sub(postSolve);
        if (damping != null) impulse.sub(damping.impulse());
        var result = new Sample(new Vector3d(center), impulse, Category.RESIDUAL);
        return result.visible() ? result : null;
    }
}
