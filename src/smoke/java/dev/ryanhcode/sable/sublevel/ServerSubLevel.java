package dev.ryanhcode.sable.sublevel;
import dev.sableforcebridge.DisplayForces;
import dev.sableforcebridge.Category;
import dev.ryanhcode.sable.api.physics.force.*;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.Pose3d;
import it.unimi.dsi.fastutil.objects.*;
import org.joml.Matrix3d;
import org.joml.Vector3d;
public class ServerSubLevel implements DisplayForces, dev.ryanhcode.sable.api.physics.PhysicsPipelineBody {
    public int getRuntimeId() { return 1; }
    public double kilograms = 1;
    public final Vector3d center = new Vector3d();
    public final Vector3d velocity = new Vector3d();
    private final Pose3d pose = new Pose3d();
    public Pose3d logicalPose() { return pose; }
    private final MassData mass = new MassData() {
        public double getMass() { return kilograms; }
        public double getInverseMass() { return 1 / kilograms; }
        public Matrix3d getInertiaTensor() { return new Matrix3d(); }
        public Matrix3d getInverseInertiaTensor() { return new Matrix3d(); }
        public Vector3d getCenterOfMass() { return center; }
    };
    public MassData getMassTracker() { return mass; }
    public boolean removed, tracked = true;
    public QueuedForceGroup shown;
    public Object2ObjectMap<ForceGroup,QueuedForceGroup> groups;
    public boolean isRemoved(){return removed;}
    public boolean isTrackingIndividualQueuedForces(){return tracked;}
    public Object2ObjectMap<ForceGroup,QueuedForceGroup> getQueuedForceGroups(){return groups;}
    public java.util.Map<Category, QueuedForceGroup> displayed;
    public void sfb$show(java.util.Map<Category, QueuedForceGroup> groups){
        displayed = groups;
        shown = groups.get(Category.UNCLASSIFIED);
    }
}
