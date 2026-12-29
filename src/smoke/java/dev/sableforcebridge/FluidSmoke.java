package dev.sableforcebridge;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import static dev.sableforcebridge.FluidForces.Cell.*;

public final class FluidSmoke {
    private static final boolean DRY_RUN = Boolean.getBoolean("sfb.diagnostic");
    private static final Vector3d CENTER = new Vector3d(0.5);
    private static final FluidForces.FluidGrid FULL = (x, y, z) -> FLUID;

    private static FluidForces.Sum cube(int span, double vx) {
        return new FluidForces.Sum(CENTER, new Vector3d(-1.1, 0, -0.9), new Quaterniond(),
                new Vector3d(vx, 0, 0), new Vector3d(), span, FluidForces.DEFAULT_LIMIT);
    }

    private static void budgets() {
        assert FluidForces.boxVolume(64, 16, 32) == FluidForces.DEFAULT_LIMIT;
        assert FluidForces.boxVolume(80, 20, 15) == 24000;
        assert FluidForces.boxVolume(0, 1, 1) == 0;
        assert FluidForces.boxVolume(1L << 32, 1L << 32, 1L << 32) == Long.MAX_VALUE;
        assert FluidForces.checkLimit(FluidForces.DEFAULT_LIMIT) == 65536;
        assert FluidForces.checkLimit(65536) == 131072;
        var sum = new FluidForces.Sum(CENTER, CENTER, new Quaterniond(), new Vector3d(),
                new Vector3d(), 10, 65536);
        sum.candidates = 131071;
        assert sum.block(0, 0, 0, 1, FULL);
        assert sum.candidates == 131072 && !sum.overBudget;
        assert !sum.block(0, 0, 0, 1, (x, y, z) -> { throw new AssertionError(); });
        assert sum.candidates == 131072 && sum.overBudget && !sum.missingChunk;

        var stats = new FluidStats();
        var a = new ServerSubLevel();
        var b = new ServerSubLevel();
        var window = stats.window(a, 16384);
        window.add(FluidStats.Outcome.WET, 1000, 10, 40);
        stats.window(b, 16384).add(FluidStats.Outcome.BOX_LIMIT, 1500, 0, 0);
        stats.endTick();
        assert stats.window(a, 16384) == window;
        window.add(FluidStats.Outcome.CHECK_LIMIT, 3000, 4100, 32768);
        stats.endTick();
        assert window.totalNs == 4000 && window.peakNs == 3000 && window.attempts == 2;
        assert window.voxels == 4110 && window.checks == 32808 && window.maxChecks == 32768;
        assert window.count(FluidStats.Outcome.CHECK_LIMIT) == 1 && window.count(FluidStats.Outcome.BOX_LIMIT) == 0;
        assert stats.window(b, 16384).attempts == 0;
        stats.window(b, 16384).add(FluidStats.Outcome.DRY, 100, 1, 1);
        var next = stats.window(a, 65536);
        assert next != window && next.attempts == 0;
        for (int i = 0; i < 100; i++) {
            next.add(FluidStats.Outcome.MISSING_CHUNK, 200, 0, 1);
            stats.endTick();
        }
        assert stats.window(a, 65536) != next;
    }

    private static void geometry() {
        assert FluidForces.samples(9) == 8 && FluidForces.samples(10) == 1;
        for (int span : new int[]{9, 10}) {
            var sum = cube(span, 0);
            assert sum.block(0, 0, 0, 1, (x, y, z) -> DRY);
            assert sum.result(true, true) == null;
            assert !sum.block(0, 0, 0, 1, (x, y, z) -> UNKNOWN);
            assert sum.missingChunk && !sum.overBudget;
            sum = cube(span, 0);
            assert sum.block(0, 0, 0, 1, (x, y, z) -> y < 0 ? FLUID : DRY);
            var half = sum.result(true, true);
            assert Math.abs(half.lift() - 5.25) < 1e-9;
            assert half.drag().length() == 0;
            assert Math.abs(half.buoyancyPoint().y() - (span == 9 ? 0.25 : 0.5)) < 1e-9;
            sum = cube(span, -2);
            assert sum.block(0, 0, 0, 0.5, FULL);
            var reverse = sum.result(true, true);
            assert Math.abs(reverse.lift() - 5.25) < 1e-9;
            assert Math.abs(reverse.drag().x() - 3.4) < 1e-9;
            // Two collision boxes in one voxel, matching the native stair-shaped probe.
            var stairs = cube(span, 2);
            assert stairs.block(0, 0, 0, 0.75, FULL);
            var forces = stairs.result(true, true);
            assert Math.abs(forces.lift() - 7.875) < 1e-9;
            assert Math.abs(forces.drag().x() + 3.4) < 1e-9;
            sum.candidates = FluidForces.checkLimit(FluidForces.DEFAULT_LIMIT);
            assert !sum.block(0, 0, 0, 1, FULL);
        }
        var spin = new FluidForces.Sum(CENTER, new Vector3d(), new Quaterniond().rotationZ(Math.PI / 2),
                new Vector3d(), new Vector3d(0, 0, 2), 1, FluidForces.DEFAULT_LIMIT);
        assert spin.block(1, 0, 0, 1, FULL);
        assert spin.result(true, true).drag().distance(new Vector3d(3.4, 0, 0)) < 1e-9;
        assert spin.block(-1, 0, 0, 3, FULL);
        var pair = spin.result(true, true);
        assert pair.drag().length() < 1e-9;
        assert pair.buoyancyPoint().distance(new Vector3d(0, 0.5, 0.5)) < 1e-9;
    }

    private static void check(ServerSubLevel body, Category category, Vector3d world) {
        var group = body.displayed == null ? null : body.displayed.get(category);
        if (DRY_RUN || world.length() <= 0.001) {
            assert group == null;
            return;
        }
        assert group != null && group.getRecordedPointForces().size() == 1 : category;
        var point = group.getRecordedPointForces().getFirst();
        assert body.logicalPose().orientation().transform(new Vector3d(point.force())).distance(world) < 1e-9;
        assert group.getForceTotal().getLocalForce().lengthSquared() == 0;
        assert group.getForceTotal().getLocalTorque().lengthSquared() == 0;
    }

    private static void tick(int hz, boolean lift, boolean drag) {
        var body = new ServerSubLevel();
        body.center.set(CENTER);
        var sum = cube(0, 2);
        assert sum.block(0, 0, 0, 1, FULL);
        double dt = 1.0 / hz;
        try (var step = new Step(new SubLevelPhysicsSystem(), false, new Vector3d())) {
            step.fluid(body, sum.result(lift, drag), () -> true);
            for (int i = 0; i < hz / 20; i++) {
                body.displayed = null;
                Step.begin(body);
                Step.beforeForces();
                body.velocity.add(-3.4 * dt, 10.5 * dt, 0);
                body.logicalPose().orientation().rotateZ(0.7);
                Step.finish(0, dt);
                check(body, Category.FLUID_BUOYANCY, new Vector3d(0, lift ? 10.5 * dt : 0, 0));
                check(body, Category.FLUID_DRAG, new Vector3d(drag ? -3.4 * dt : 0, 0, 0));
                check(body, Category.RESIDUAL, new Vector3d(drag ? 0 : -3.4 * dt, lift ? 0 : 10.5 * dt, 0));
                assert body.groups == null;
            }
            assert body.velocity.distance(new Vector3d(-0.17, 0.525, 0)) < 1e-9;
            body.displayed = null;
            body.tracked = false;
            Step.begin(body);
            Step.finish(0, dt);
            body.tracked = true;
            Step.begin(body);
            Step.finish(0, dt);
            assert body.displayed == null;
        }
    }

    private static void filtered() {
        var body = new ServerSubLevel();
        var forces = new FluidForces(body.center, body.center, 63, new Vector3d(-0.01, 0, 0));
        body.kilograms = 3.5;
        try (var step = new Step(new SubLevelPhysicsSystem(), true, new Vector3d(0, -11, 0))) {
            step.fluid(body, forces, () -> true);
            Step.begin(body);
            Step.beforeForces();
            step.reaction(body, body.center, new Vector3d(0, -24.5 * 0.025, 0), "fixed");
            body.velocity.x = 0.1;
            Step.finish(0, 0.025);
            check(body, Category.FLUID_BUOYANCY, new Vector3d(0, 63 * 0.025, 0));
            check(body, Category.FLUID_DRAG, new Vector3d());
            check(body, Category.RESIDUAL, new Vector3d(0.35, 0, 0));
            body.displayed = null;
            step.fluid(body, forces, () -> false);
            Step.begin(body);
            Step.finish(0, 0.025);
            assert body.displayed == null;
        }
    }

    private static void columns() {
        var surface = new FluidForces.FluidGrid() {
            public int top(int x, int z) { return x < -1 ? -2 : z < -1 ? 2 : 0; }
            public FluidForces.Cell at(int x, int y, int z) {
                assert y <= top(x, z);
                return FLUID;
            }
        };
        for (int span : new int[]{9, 10}) {
            var rotation = new Quaterniond().rotateXYZ(0.2, -0.35, 0.1);
            var full = new FluidForces.Sum(CENTER, new Vector3d(-1.1, 0, -0.9), rotation,
                    new Vector3d(2, 0, 0), new Vector3d(0, 0, 1), span, 16384);
            var fast = new FluidForces.Sum(CENTER, new Vector3d(-1.1, 0, -0.9), rotation,
                    new Vector3d(2, 0, 0), new Vector3d(0, 0, 1), span, 16384);
            for (int y = -3; y < 8; y++) {
                assert full.block(0, y, 0, 0.75, (a, b, c) -> b <= surface.top(a, c) ? FLUID : DRY);
                assert fast.block(0, y, 0, 0.75, surface);
            }
            assert full.result(true, true).equals(fast.result(true, true));
            assert fast.pruned > 0 && fast.candidates + fast.pruned == full.candidates;
        }
    }

    public static void run() {
        Step.configureTrace(true);
        assert Step.trace;
        tick(40, true, true);
        Step.configureTrace(false);
        assert Step.trace == (DRY_RUN || Boolean.getBoolean("sfb.trace"));
        columns();
        budgets();
        filtered();
        geometry();
        for (int hz : new int[]{20, 40, 80}) {
            for (int mask = 0; mask < 4; mask++) tick(hz, (mask & 1) != 0, (mask & 2) != 0);
        }
        System.out.println("Fluid force smoke passed");
    }
}
