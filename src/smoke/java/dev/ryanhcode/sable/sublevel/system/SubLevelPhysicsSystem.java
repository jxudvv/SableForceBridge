package dev.ryanhcode.sable.sublevel.system;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;

public class SubLevelPhysicsSystem {
    public RigidBodyHandle getPhysicsHandle(ServerSubLevel body) {
        assert body.tracked && !body.removed;
        return new RigidBodyHandle(null, this) {
            @Override
            public Vector3d getLinearVelocity(Vector3d out) {
                return out.set(body.velocity);
            }
        };
    }
}
