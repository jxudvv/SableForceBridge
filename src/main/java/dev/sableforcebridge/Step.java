package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static dev.sableforcebridge.Matcher.Sample;

public final class Step implements AutoCloseable {
    private static final ThreadLocal<Step> CURRENT = new ThreadLocal<>();
    private static final boolean DIAGNOSTIC = Boolean.getBoolean("sfb.diagnostic");
    private static final boolean TRACE = DIAGNOSTIC || Boolean.getBoolean("sfb.trace");
    private static final Logger LOG = LoggerFactory.getLogger(SableForceBridge.ID);

    static void logSettings() {
        LOG.info("Sable Force Bridge trace={} diagnostic={}", TRACE, DIAGNOSTIC);
    }

    private final Step previous = CURRENT.get();
    private final SubLevelPhysicsSystem system;
    private final Map<ServerSubLevel, List<Pairing>> pending = new IdentityHashMap<>();
    private final Map<ServerSubLevel, Integer> nativeCounts = new IdentityHashMap<>();
    private final Map<MassData, ServerSubLevel> tracked = new IdentityHashMap<>();
    private final Map<ForceTotal, Batch> batches = new IdentityHashMap<>();
    private record Deferred(Pairing origin, Sample point) {}
    private record Batch(ServerSubLevel owner, List<Deferred> points) {}
    private boolean collecting;
    private QueuedForceGroup nativeGroup;
    private final Source fallback = new Source(null, Category.UNCLASSIFIED);
    private Source source = fallback;

    // The fallback source lasts one substep. Every actor invocation gets its own source,
    // even if two actors have the same implementation class or category.
    public final class Source implements AutoCloseable {
        private final Source parent;
        private final Category category;
        private ServerSubLevel first;
        private Pairing primary;
        private Map<ServerSubLevel, Pairing> others;

        private Source(Source parent, Category category) {
            this.parent = parent;
            this.category = category;
        }

        private Pairing part(ServerSubLevel body) {
            if (first == null) {
                first = body;
                primary = createPart(body);
            }
            if (body == first) return primary;
            if (others == null) others = new IdentityHashMap<>(1);
            return others.computeIfAbsent(body, this::createPart);
        }

        private Pairing createPart(ServerSubLevel owner) {
            var pairing = new Pairing();
            pending.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(pairing);
            return pairing;
        }

        private void reset() {
            first = null;
            primary = null;
            if (others != null) others.clear();
        }

        @Override
        public void close() {
            source = parent;
            if (primary != null) primary.endCallback();
            if (others != null) others.values().forEach(Pairing::endCallback);
        }
    }

    public static Source enterActor(Category category) {
        Step step = CURRENT.get();
        if (step == null || !step.collecting || step.tracked.isEmpty()) return null;
        step.source = step.new Source(step.source, category);
        return step.source;
    }

    public static QueuedForceGroup swapNative(QueuedForceGroup group) {
        Step step = CURRENT.get();
        if (step == null || !step.collecting) return null;
        var old = step.nativeGroup;
        step.nativeGroup = group;
        return old;
    }

    public static void recorded(ServerSubLevel body, QueuedForceGroup group) {
        Step step = CURRENT.get();
        if (step == null || !step.collecting || body.isRemoved() || !body.isTrackingIndividualQueuedForces()) return;
        if (step.nativeGroup == group) {
            if (TRACE) step.nativeCounts.merge(body, 1, Integer::sum);
            return;
        }
        step.source.part(body).recorded(group);
    }

    public Step(SubLevelPhysicsSystem system) {
        this.system = system;
        CURRENT.set(this);
    }

    public static void begin(ServerSubLevel body) {
        Step step = CURRENT.get();
        if (step == null) return;
        step.collecting = true;
        if (body.isTrackingIndividualQueuedForces() && body.getMassTracker() != null) {
            step.tracked.put(body.getMassTracker(), body);
        }
    }

    public static void capture(SubLevelPhysicsSystem system, ServerSubLevel body, Vector3dc p, Vector3dc j) {
        Step step = CURRENT.get();
        if (step == null || step.system != system || !step.collecting || body.isRemoved()
                || !body.isTrackingIndividualQueuedForces()) return;
        step.source.part(body).add(Sample.copy(p, j, step.source.category));
    }

    // A ForceTotal is reusable. Nothing enters the display queue until applyForces returns.
    public static void accumulate(ForceTotal total, MassData mass, Vector3dc point, Vector3dc impulse) {
        Step step = CURRENT.get();
        if (step == null || !step.collecting) return;
        ServerSubLevel body = step.tracked.get(mass);
        if (body == null || body.isRemoved() || !body.isTrackingIndividualQueuedForces()) return;
        if (step.nativeGroup != null && step.nativeGroup.getForceTotal() == total) return;
        Batch batch = step.batches.computeIfAbsent(total, ignored -> new Batch(body, new ArrayList<>()));
        if (batch.owner == body) {
            batch.points.add(new Deferred(step.source.part(body), Sample.copy(point, impulse, step.source.category)));
        }
    }

    public static void discard(ForceTotal total) {
        Step step = CURRENT.get();
        if (step != null) step.batches.remove(total);
    }

    public static void merge(ForceTotal target, ForceTotal source) {
        Step step = CURRENT.get();
        if (step == null || !step.collecting) return;
        Batch from = step.batches.get(source);
        if (from == null) return;
        Batch into = step.batches.computeIfAbsent(target, ignored -> new Batch(from.owner, new ArrayList<>()));
        // Sable adds a copy of the source total without consuming it.
        if (into.owner == from.owner) into.points.addAll(from.points);
    }

    public static void submit(ForceTotal total, SubLevelPhysicsSystem system, ServerSubLevel body) {
        Step step = CURRENT.get();
        if (step == null) return;
        Batch batch = step.batches.remove(total);
        if (batch == null || step.system != system || !step.collecting || body != batch.owner
                || body.isRemoved() || !body.isTrackingIndividualQueuedForces()) return;
        for (Deferred point : batch.points) point.origin.add(point.point);
        if (TRACE) LOG.info("L2 body={} submitted={}", body, batch.points.size());
    }

    public static void finish(double drag, double dt) {
        Step step = CURRENT.get();
        if (step == null) throw new IllegalStateException("Missing Sable physics context");
        step.collecting = false;
        double dragDt = drag * dt;
        for (var body : step.tracked.values()) {
            if (body.isRemoved() || !body.isTrackingIndividualQueuedForces()) continue;
            var damping = drag > 0 && dt > 0 && Double.isFinite(dragDt) ? step.linearDamping(body, dragDt) : null;
            var parts = step.pending.remove(body);
            if (parts != null || damping != null || step.nativeCounts.containsKey(body)) {
                step.publish(body, parts, damping);
            }
        }
        step.pending.forEach((body, parts) -> step.publish(body, parts, null));
        step.clear();
    }

    private Sample linearDamping(ServerSubLevel body, double dragDt) {
        var mass = body.getMassTracker();
        if (mass == null || mass.isInvalid() || !Double.isFinite(mass.getMass())) return null;
        var center = mass.getCenterOfMass();
        if (center == null || !center.isFinite()) return null;
        // Rapier writes vAfter = vBefore / (1 + k*dt). Inverting that single update gives
        // J = -m*k*dt*vAfter. CCD may split a step, so this is an equivalent estimate.
        var impulse = system.getPhysicsHandle(body).getLinearVelocity(new Vector3d());
        impulse.mul(-mass.getMass() * dragDt);
        if (!impulse.isFinite() || impulse.lengthSquared() <= 1e-6) return null;
        body.logicalPose().transformNormalInverse(impulse);
        return impulse.isFinite() ? new Sample(new Vector3d(center), impulse, Category.DRAG) : null;
    }

    private void publish(ServerSubLevel body, List<Pairing> parts, Sample damping) {
        if (body.isRemoved() || !body.isTrackingIndividualQueuedForces()) return;
        var report = new Pairing.Report();
        if (parts != null) {
            for (var pairing : parts) pairing.collect(body, report);
        }
        if (TRACE) {
            LOG.info("body={} native={} captured={} filtered={} matched={} identity={} missing={} ambiguous={} comparisons={} dampingImpulse={} diagnostic={}",
                    body, nativeCounts.getOrDefault(body, 0), report.captured + report.filtered, report.filtered,
                    report.captured - report.missing.size(), report.identity, report.missing.size(), report.ambiguous,
                    report.comparisons, damping == null ? 0 : damping.impulse().length(), DIAGNOSTIC);
        }
        if (!DIAGNOSTIC && (damping != null || !report.missing.isEmpty())) {
            // Keep this group outside the physical queue, even on the next substep.
            var display = new EnumMap<Category, QueuedForceGroup>(Category.class);
            // Engine damping is independent of any identical aerodynamic Drag point.
            if (damping != null) {
                var drag = new QueuedForceGroup(body);
                drag.recordPointForce(damping.point(), damping.impulse());
                display.put(Category.DRAG, drag);
            }
            for (Sample sample : report.missing) {
                display.computeIfAbsent(sample.category(), ignored -> new QueuedForceGroup(body))
                        .recordPointForce(sample.point(), sample.impulse());
            }
            ((DisplayForces) body).sfb$show(display);
        }
    }

    private void clear() {
        collecting = false;
        nativeGroup = null;
        nativeCounts.clear();
        fallback.reset();
        source = fallback;
        tracked.clear();
        batches.clear();
        pending.clear();
    }

    @Override
    public void close() {
        clear();
        if (previous == null) CURRENT.remove();
        else CURRENT.set(previous);
    }
}
