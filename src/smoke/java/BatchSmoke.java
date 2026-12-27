import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Step;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Vector3d;

/** Exercise the callbacks explicitly, without a Minecraft or Mixin runtime. */
final class BatchSmoke {
    private static void add(ForceTotal total, ServerSubLevel body, double x) {
        var point = new Vector3d(x, 0, 0);
        var impulse = new Vector3d(0, 5, 0);
        total.applyImpulseAtPoint(body, point, impulse);
        Step.accumulate(total, body.getMassTracker(), point, impulse);
        point.zero();
        impulse.zero();
    }

    static void run() {
        var sys = new SubLevelPhysicsSystem();
        var a = new ServerSubLevel();
        var b = new ServerSubLevel();
        var nativeGroup = new QueuedForceGroup(a);
        a.groups = new Object2ObjectOpenHashMap<>();
        a.groups.put(null, nativeGroup);
        var total = new ForceTotal();
        var source = new ForceTotal();
        try (var scope = new Step(sys)) {
            Step.begin(a);
            Step.begin(b);
            var previous = Step.swapNative(nativeGroup);
            try {
                add(nativeGroup.getForceTotal(), a, 99);
            } finally {
                Step.swapNative(previous);
            }
            Step.submit(nativeGroup.getForceTotal(), sys, a);
            add(total, a, 98);
            total.reset();
            Step.discard(total);
            add(total, a, 1);
            add(total, a, 2);
            add(source, a, 3);
            total.applyForceTotal(source);
            Step.merge(total, source);
            source.reset();
            Step.discard(source);
            assert total.getLocalForce().y == 15 && total.getLocalTorque().z == 30;
            assert a.shown == null;
            Step.submit(total, sys, a);
            Step.submit(total, sys, a);
            total.reset();
            add(total, a, 4);
            Step.submit(total, sys, a);
            nativeGroup.recordPointForce(new Vector3d(2, 0, 0), new Vector3d(0, 5, 0));
            Step.recorded(a, nativeGroup);
            Step.capture(sys, a, new Vector3d(2, 0, 0), new Vector3d(0, 5, 0));
            add(source, b, 97);
            Step.submit(source, sys, a);
            Step.submit(source, sys, b);
            add(new ForceTotal(), a, 96);
            add(source, b, 95);
            Step.finish(0.09, 0.025);
            assert b.shown == null;
            if (Boolean.getBoolean("sfb.diagnostic")) {
                assert a.shown == null;
            } else {
                var points = a.shown.getRecordedPointForces();
                assert points.size() == 4 : points;
                assert points.stream().map(p -> p.point().x()).sorted().toList()
                        .equals(java.util.List.of(1d, 2d, 3d, 4d));
                assert points.stream().allMatch(p -> p.force().y() == 5);
            }
            Step.begin(b);
            Step.submit(source, sys, b);
            add(total, b, 94);
            Step.submit(total, new SubLevelPhysicsSystem(), b);
            Step.finish(0.09, 0.025);
            assert b.shown == null;
        }
        System.out.println("L2 batch smoke passed");
    }
}
