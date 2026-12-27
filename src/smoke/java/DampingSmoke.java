import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.DisplayForces;
import dev.sableforcebridge.Step;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Vector3d;

final class DampingSmoke {
    static void run() {
        var sys = new SubLevelPhysicsSystem();
        var body = new ServerSubLevel();
        body.kilograms = 1000;
        body.center.set(4, 5, 6);
        body.logicalPose().orientation().rotationZ(Math.PI / 2);
        var original = new QueuedForceGroup(body);
        body.groups = new Object2ObjectOpenHashMap<>();
        body.groups.put(null, original);
        double k = 0.09;
        for (double dt : new double[]{0.025, 0.05}) {
            double after = 100 / (1 + k * dt);
            double expected = body.kilograms * (100 - after);
            body.velocity.set(after, 0, 0);
            original.reset();
            original.recordPointForce(body.center, new Vector3d(0, expected, 0));
            body.displayed = null;
            try (var scope = new Step(sys)) {
                Step.begin(body);
                // No L1/L2 candidates. An equal native Drag point must not cancel damping.
                Step.finish(k, dt);
            }
            assert body.velocity.x == after;
            if (Boolean.getBoolean("sfb.diagnostic")) {
                assert body.displayed == null;
                continue;
            }
            assert body.displayed.size() == 1;
            var drag = body.displayed.get(Category.DRAG);
            var point = drag.getRecordedPointForces().getFirst();
            assert point.point() != body.center && point.point().equals(body.center);
            assert point.force().distance(0, expected, 0) < 1e-8 : point.force();
            assert drag.getForceTotal().getLocalForce().lengthSquared() == 0;
            assert drag.getForceTotal().getLocalTorque().lengthSquared() == 0;
            assert DisplayForces.combine(body, original, drag).getRecordedPointForces().size() == 2;
            assert original.getRecordedPointForces().size() == 1;
        }
        try (var scope = new Step(sys)) {
            body.displayed = null;
            for (double disabled : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
                Step.begin(body);
                Step.finish(disabled, 0.025);
                assert body.displayed == null;
            }
            for (double speed : new double[]{0, 0.00001, Double.NaN, Double.POSITIVE_INFINITY}) {
                body.velocity.set(speed, 0, 0);
                Step.begin(body);
                Step.finish(k, 0.025);
                assert body.displayed == null;
            }
            body.velocity.set(10, 0, 0);
            Step.begin(body);
            body.removed = true;
            Step.finish(k, 0.025);
            assert body.displayed == null;
        }
        System.out.println("Linear damping smoke passed");
    }
}
