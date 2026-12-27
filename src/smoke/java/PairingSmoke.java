import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.Step;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Vector3d;

/** Invoke the same callbacks as the mixins, using real Sable point records. */
final class PairingSmoke {
    private final SubLevelPhysicsSystem sys = new SubLevelPhysicsSystem();
    private final ServerSubLevel body = new ServerSubLevel();
    private final QueuedForceGroup group = new QueuedForceGroup(body);
    private final Vector3d p = new Vector3d(1, 2, 3);
    private final Vector3d j = new Vector3d(0, 5, 0);

    private PairingSmoke() {
        body.groups = new Object2ObjectOpenHashMap<>();
        body.groups.put(null, group);
    }

    private void record() {
        int before = group.getRecordedPointForces().size();
        group.recordPointForce(p, j);
        if (group.getRecordedPointForces().size() > before) Step.recorded(body, group);
    }

    private void start() {
        group.reset();
        body.displayed = null;
        Step.begin(body);
    }

    private void expect(int originals, Category category, int missing) {
        Step.finish(0, 0.025);
        assert group.getRecordedPointForces().size() == originals;
        if (missing == 0 || Boolean.getBoolean("sfb.diagnostic")) {
            assert body.displayed == null : body.displayed;
        } else {
            assert body.displayed != null && body.displayed.size() == 1;
            assert body.displayed.get(category).getRecordedPointForces().size() == missing;
        }
    }

    private void verify() {
        try (var step = new Step(sys)) {
            start();
            // A record-only actor must not swallow a different actor's identical point.
            try (var a = Step.enterActor(Category.MECHANICAL)) { record(); }
            try (var b = Step.enterActor(Category.MECHANICAL)) { Step.capture(sys, body, p, j); }
            expect(1, Category.MECHANICAL, 1);

            start();
            try (var a = Step.enterActor(Category.PROPULSION)) {
                record();
                Step.capture(sys, body, p, j);
                Step.capture(sys, body, p, j);
            }
            expect(1, Category.PROPULSION, 1);

            start();
            try (var a = Step.enterActor(Category.PROPULSION)) {
                Step.capture(sys, body, p, j);
                record();
            }
            expect(1, Category.PROPULSION, 0);

            start();
            try (var a = Step.enterActor(Category.MECHANICAL)) {
                Step.capture(sys, body, p, j);
                record();
            }
            group.reset();
            record(); // Same slot, new entry, no owner.
            expect(1, Category.MECHANICAL, 1);

            start();
            // Nested scopes must unwind on exceptions. Native and manual operations
            // may even target the very same ForceTotal with identical arguments.
            var total = group.getForceTotal();
            try (var a = Step.enterActor(Category.MECHANICAL)) {
                try (var b = Step.enterActor(Category.PROPULSION)) {
                    var old = Step.swapNative(group);
                    try {
                        Step.accumulate(total, body.getMassTracker(), p, j);
                        record();
                        throw new IllegalStateException("scope test");
                    } finally {
                        Step.swapNative(old);
                    }
                } catch (IllegalStateException expected) {
                    assert "scope test".equals(expected.getMessage());
                }
                Step.accumulate(total, body.getMassTracker(), p, j);
            }
            Step.submit(total, sys, body);
            expect(1, Category.MECHANICAL, 1);

            start();
            var delayed = new ForceTotal();
            try (var a = Step.enterActor(Category.MECHANICAL)) {
                Step.accumulate(delayed, body.getMassTracker(), p, j);
                record();
            }
            try (var b = Step.enterActor(Category.PROPULSION)) {
                Step.capture(sys, body, p, j);
                Step.merge(total, delayed);
                Step.discard(delayed);
            }
            Step.submit(total, sys, body);
            expect(1, Category.PROPULSION, 1);

            start();
            record();
            try (var a = Step.enterActor(Category.UNCLASSIFIED)) { Step.capture(sys, body, p, j); }
            expect(1, Category.UNCLASSIFIED, 1);
            start();
            Step.capture(sys, body, p, j);
            expect(0, Category.UNCLASSIFIED, 1);

            start();
            for (int i = 0; i < 100; i++) {
                try (var a = Step.enterActor(Category.MECHANICAL)) {
                    for (int k = 0; k < 5; k++) {
                        p.set(i, 0, k);
                        Step.capture(sys, body, p, j);
                        record();
                    }
                }
            }
            expect(500, Category.MECHANICAL, 0);
        }
    }

    static void run() {
        new PairingSmoke().verify();
        System.out.println("Actor-local deduplication smoke passed");
    }
}
