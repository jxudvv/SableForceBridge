import dev.ryanhcode.sable.api.physics.constraint.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.JointTracker;
import dev.sableforcebridge.Step;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class JointSmoke {
    private static final boolean DRY = Boolean.getBoolean("sfb.diagnostic");

    static final class Handle implements FixedConstraintHandle, RotaryConstraintHandle {
        final Vector3d value = new Vector3d(1, 0, 0);
        int reads;
        boolean valid = true;
        public boolean isValid() { return valid; }
        public void getJointImpulses(Vector3d linear, Vector3d angular) {
            assert valid;
            reads++;
            linear.set(value);
            angular.set(100, 200, 300);
        }
        public void setContactsEnabled(boolean enabled) { throw new AssertionError(); }
        public void setMotor(ConstraintJointAxis axis, double p, double v, double k, boolean a, double m) {
            throw new AssertionError();
        }
        public void remove() { throw new AssertionError(); }
    }

    private static void solve(JointTracker tracker, ServerSubLevel... bodies) {
        try (var scope = new Step(new SubLevelPhysicsSystem())) {
            for (var body : bodies) {
                body.displayed = null;
                Step.begin(body);
            }
            tracker.afterSolve();
            Step.finish(0, 0.025);
        }
    }

    private static void check(ServerSubLevel body, double x, double y, double z, double anchorX) {
        assert body.groups == null;
        if (DRY) {
            assert body.displayed == null;
            return;
        }
        var group = body.displayed.get(Category.CONSTRAINT);
        assert group.getRecordedPointForces().size() == 1;
        var point = group.getRecordedPointForces().getFirst();
        assert point.point().x() == anchorX;
        assert point.force().distance(x, y, z) < 1e-8 : point.force();
        assert group.getForceTotal().getLocalForce().lengthSquared() == 0;
        assert group.getForceTotal().getLocalTorque().lengthSquared() == 0;
    }

    static void run() {
        var tracker = new JointTracker();
        tracker.iterations(4);
        var a = new ServerSubLevel();
        var b = new ServerSubLevel();
        var handle = new Handle();
        var anchor = new Vector3d(2, 0, 0);
        var fixed = new FixedConstraintConfiguration(anchor, new Vector3d(3, 0, 0),
                new Quaterniond().rotationZ(Math.PI / 2));
        tracker.add(a, b, fixed, handle);
        tracker.add(a, b, fixed, handle);
        anchor.zero();
        a.logicalPose().orientation().rotationZ(Math.PI / 2);
        solve(tracker, a, b);
        check(a, 0, 4, 0, 2);
        check(b, 4, 0, 0, 3);
        assert handle.reads == 1;
        a.tracked = false;
        solve(tracker, a, b);
        assert a.displayed == null;
        check(b, 4, 0, 0, 3);
        b.tracked = false;
        solve(tracker, a, b);
        assert handle.reads == 2;
        b.tracked = true;
        handle.valid = false;
        solve(tracker, b);
        assert b.displayed == null;
        handle.valid = true;
        solve(tracker, b);
        assert handle.reads == 2;

        var rotary = new RotaryConstraintConfiguration(new Vector3d(), new Vector3d(7, 0, 0),
                new Vector3d(0, 0, 1), new Vector3d(0, 0, 1));
        tracker.add(null, b, rotary, handle);
        tracker.iterations(1);
        handle.value.set(1, 2, 3);
        solve(tracker, b);
        check(b, -2, -3, -1, 7);
        handle.value.zero();
        solve(tracker, b);
        assert b.displayed == null;
        handle.value.set(0, 0.0005, 0);
        solve(tracker, b);
        assert b.displayed == null;
        handle.value.set(Double.NaN, 1, 2);
        solve(tracker, b);
        assert b.displayed == null;
        tracker.remove(b);
        handle.value.set(1, 2, 3);
        solve(tracker, b);
        assert b.displayed == null;
        tracker.add(b, null, rotary, handle);
        solve(tracker, b);
        check(b, 2, 3, 1, 0);
        assert DRY || b.displayed.size() == 1;
        // Equal point and impulse on the same body must remain independently selectable.
        var sys = new SubLevelPhysicsSystem();
        b.displayed = null;
        try (var scope = new Step(sys)) {
            Step.begin(b);
            try (var actor = Step.enterActor(Category.MECHANICAL)) {
                Step.capture(sys, b, new Vector3d(), new Vector3d(2, 3, 1));
            }
            tracker.afterSolve();
            Step.finish(0, 0.025);
        }
        check(b, 2, 3, 1, 0);
        if (!DRY) {
            assert b.displayed.size() == 2;
            var mechanical = b.displayed.get(Category.MECHANICAL);
            assert mechanical != b.displayed.get(Category.CONSTRAINT);
            assert mechanical.getRecordedPointForces().size() == 1;
        }
        tracker.clear();
        solve(tracker, b);
        assert b.displayed == null;
        System.out.println("Joint reaction smoke passed");
    }
}
