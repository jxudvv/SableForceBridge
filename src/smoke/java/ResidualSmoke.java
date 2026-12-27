import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.JointTracker;
import dev.sableforcebridge.Step;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class ResidualSmoke {
    private static final boolean DRY = Boolean.getBoolean("sfb.diagnostic");
    private static final Vector3d GRAVITY = new Vector3d(0, -11, 0);
    private static final double DT = 0.025;

    private static void check(ServerSubLevel body, Vector3d expected) {
        if (DRY) {
            assert body.displayed == null;
            return;
        }
        var group = body.displayed == null ? null : body.displayed.get(Category.RESIDUAL);
        if (expected == null) {
            assert group == null;
            return;
        }
        assert group != null && group.getRecordedPointForces().size() == 1;
        var point = group.getRecordedPointForces().getFirst();
        assert point.point() != body.center && point.point().equals(body.center);
        assert point.force().distance(expected) < 1e-8 : point.force();
        assert group.getForceTotal().getLocalForce().lengthSquared() == 0;
        assert group.getForceTotal().getLocalTorque().lengthSquared() == 0;
    }

    private static void suspended(boolean constraints, boolean residual, double support) {
        var body = new ServerSubLevel();
        body.kilograms = 5;
        body.center.set(13, 24, 7);
        var tracker = new JointTracker();
        var handle = new JointSmoke.Handle();
        handle.value.set(0, support * DT, 0);
        tracker.add(body, null, new FixedConstraintConfiguration(new Vector3d(), new Vector3d(),
                new Quaterniond()), handle);
        try (var scope = new Step(new SubLevelPhysicsSystem(), constraints, residual ? GRAVITY : null)) {
            Step.begin(body);
            Step.beforeForces();
            tracker.afterSolve();
            Step.finish(0.09, DT);
        }
        assert handle.reads == (constraints ? 1 : 0);
        boolean visible = constraints && support * DT > 0.001;
        assert (body.displayed != null && body.displayed.containsKey(Category.CONSTRAINT)) == (visible && !DRY);
        double remainder = 55 - (visible ? support : 0);
        check(body, residual && remainder > 0 ? new Vector3d(0, remainder * DT, 0) : null);
        assert body.groups == null && body.velocity.lengthSquared() == 0;
    }

    static void run() {
        for (boolean constraints : new boolean[]{false, true}) {
            for (boolean residual : new boolean[]{false, true}) {
                suspended(constraints, residual, 55);
                suspended(constraints, residual, 54.68);
                suspended(constraints, residual, 0.00053);
            }
        }
        var sys = new SubLevelPhysicsSystem();
        var body = new ServerSubLevel();
        var group = new QueuedForceGroup(body);
        body.groups = new Object2ObjectOpenHashMap<>();
        body.groups.put(null, group);
        try (var scope = new Step(sys, true, GRAVITY)) {
            // Input X points up. A native record and its matching capture count once.
            body.logicalPose().orientation().rotationZ(Math.PI / 2);
            Step.begin(body);
            Step.beforeForces();
            var p = new Vector3d(8, 1, 0);
            var j = new Vector3d(2, 0, 0);
            group.recordPointForce(p, j);
            Step.recorded(body, group);
            Step.capture(sys, body, p, j);
            Step.capture(sys, body, p, new Vector3d(0, -3, 0));
            body.velocity.set(3, 2 - 11 * DT, 4);
            body.logicalPose().orientation().rotationY(Math.PI / 2);
            Step.finish(0, DT);
            check(body, new Vector3d(-4, 0, 0));
            assert group.getRecordedPointForces().size() == 1;
            assert body.velocity.equals(new Vector3d(3, 2 - 11 * DT, 4));

            // Free fall plus damping, no other force. Reuse the physics scope.
            group.reset();
            body.displayed = null;
            Step.begin(body);
            Step.beforeForces();
            body.velocity.fma(DT, GRAVITY).div(1 + 0.09 * DT);
            Step.finish(0.09, DT);
            check(body, null);

            body.displayed = null;
            Step.begin(body);
            Step.beforeForces();
            body.kilograms++;
            Step.finish(0, DT);
            check(body, null);

            body.tracked = false;
            Step.begin(body);
            Step.beforeForces();
            Step.finish(0, DT);
            check(body, null);
        }
        System.out.println("Residual force smoke passed");
    }
}
