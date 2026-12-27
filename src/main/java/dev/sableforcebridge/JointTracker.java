package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.IdentityHashMap;
import java.util.Map;

/** Owned by one physics scene. Null endpoints denote the static world. */
public final class JointTracker {
    private static final Logger LOG = LoggerFactory.getLogger(SableForceBridge.ID);
    private record Joint(ServerSubLevel a, ServerSubLevel b, Vector3d anchorA, Vector3d anchorB,
                         Matrix3d frame, String type) {}

    private final Map<PhysicsConstraintHandle, Joint> joints = new IdentityHashMap<>();
    private final Vector3d linear = new Vector3d();
    private final Vector3d angular = new Vector3d();
    private int sweep;
    private int iterations = 1;

    public void iterations(int count) {
        iterations = Math.max(1, count);
    }

    public void add(PhysicsPipelineBody first, PhysicsPipelineBody second,
                    PhysicsConstraintConfiguration<?> config, PhysicsConstraintHandle handle) {
        if (handle == null || first == second || (first != null && !(first instanceof ServerSubLevel))
                || (second != null && !(second instanceof ServerSubLevel))) return;
        var a = (ServerSubLevel) first;
        var b = (ServerSubLevel) second;
        if (config instanceof FixedConstraintConfiguration fixed) {
            joints.put(handle, new Joint(a, b, new Vector3d(fixed.pos1()), new Vector3d(fixed.pos2()),
                    new Matrix3d().rotation(fixed.orientation()), "fixed"));
        } else if (config instanceof RotaryConstraintConfiguration rotary) {
            var axis = rotary.normal1();
            if (!axis.isFinite() || axis.lengthSquared() < 1e-12) return;
            joints.put(handle, new Joint(a, b, new Vector3d(rotary.pos1()), new Vector3d(rotary.pos2()),
                    rotaryFrame(axis), "rotary"));
        } else {
            return;
        }
        if (Step.TRACE) LOG.info("jointAdded={} handle={} a={} b={}", joints.get(handle).type,
                System.identityHashCode(handle), a, b);
    }

    // Rapier GenericJoint::complete_ang_frame uses the axis as X and the Duff et al.
    // orthonormal basis as Y/Z. An arbitrary perpendicular would rotate the reaction.
    private static Matrix3d rotaryFrame(Vector3dc axis) {
        var n = new Vector3d(axis).normalize();
        double sign = Math.copySign(1.0, n.z);
        double k = -1.0 / (sign + n.z);
        double xy = n.x * n.y * k;
        return new Matrix3d(n.x, n.y, n.z,
                1 + sign * n.x * n.x * k, sign * xy, -sign * n.x,
                xy, sign + n.y * n.y * k, -n.y);
    }

    public void remove(ServerSubLevel body) {
        joints.values().removeIf(j -> j.a == body || j.b == body);
    }

    public void clear() {
        joints.clear();
    }

    public void afterSolve() {
        if (joints.isEmpty()) return;
        // A handle can be removed while both bodies survive, even with no viewers.
        boolean prune = ++sweep % 80 == 0;
        var step = Step.trackingStep();
        if (step == null && !prune) return;
        var it = joints.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var joint = entry.getValue();
            var handle = entry.getKey();
            if ((joint.a != null && joint.a.isRemoved()) || (joint.b != null && joint.b.isRemoved())) {
                it.remove();
                continue;
            }
            boolean showA = step != null && step.tracks(joint.a);
            boolean showB = step != null && step.tracks(joint.b);
            if (!showA && !showB && !prune) continue;
            if (!handle.isValid()) {
                if (Step.TRACE) LOG.info("jointInvalid={} handle={} a={} b={}", joint.type,
                        System.identityHashCode(handle), joint.a, joint.b);
                it.remove();
                continue;
            }
            if (!showA && !showB) continue;
            handle.getJointImpulses(linear.zero(), angular.zero());
            // Snapshot before transforming the shared scratch vector, including zero readings.
            if (Step.TRACE) LOG.info("jointRead={} handle={} a={} b={} showA={} showB={} rawLinear={} rawAngular={} iterations={}",
                    joint.type, System.identityHashCode(handle), joint.a, joint.b, showA, showB,
                    linear.toString(), angular.toString(), iterations);
            // Only the last internal solver interval is written back. Extrapolate
            // steady load to Sable's full step. Never apply this impulse to a body.
            joint.frame.transform(linear).mul(iterations);
            if (!linear.isFinite() || linear.lengthSquared() <= 1e-6) {
                if (Step.TRACE) LOG.info("jointFiltered={} handle={} magnitude={}", joint.type,
                        System.identityHashCode(handle), linear.length());
                continue;
            }
            if (showA) step.reaction(joint.a, joint.anchorA, linear, joint.type);
            if (showB) {
                if (joint.a != null) joint.a.logicalPose().orientation().transform(linear);
                joint.b.logicalPose().transformNormalInverse(linear);
                step.reaction(joint.b, joint.anchorB, linear.negate(), joint.type);
            }
        }
    }
}
