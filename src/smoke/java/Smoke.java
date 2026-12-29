import dev.sableforcebridge.Step;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Vector3d;
public class Smoke {
  public static void main(String[] args){
    var sys=new SubLevelPhysicsSystem();
    var other=new SubLevelPhysicsSystem();
    var a=new ServerSubLevel();
    var b=new ServerSubLevel();
    var off=new ServerSubLevel();
    var removed=new ServerSubLevel();
    off.tracked=false;
    var p=new Vector3d(2,4,6);
    var j=new Vector3d(42,0,0);
    try(var scope = new Step(sys)){
      Step.capture(sys,a,p,j);
      Step.begin(a);
      Step.begin(b);
      Step.capture(other,a,p,j);
      Step.capture(sys,a,p,j);
      Step.capture(sys,a,p,j);
      Step.capture(sys,b,p,j);
      Step.capture(sys,off,p,j);
      off.tracked=true;
      Step.capture(sys,removed,p,j);
      removed.removed=true;
      var group=new QueuedForceGroup(a);
      group.recordPointForce(new Vector3d(p),new Vector3d(j));
      Step.recorded(a, group);
      a.groups=new Object2ObjectOpenHashMap<>();
      a.groups.put(null,group);
      j.zero();
      Step.finish(0.09, 0.025);
      assert a.groups.size()==1 && a.groups.get(null)==group;
      assert b.groups==null;
      assert off.shown==null && removed.shown==null;
      if(Boolean.getBoolean("sfb.diagnostic")){
         assert a.shown==null && b.shown==null;
      }else{
         assert a.shown.getRecordedPointForces().size()==1;
         assert b.shown.getRecordedPointForces().size()==1;
         assert a.shown.getRecordedPointForces().getFirst().force().x()==42;
      }
      a.shown=null;
      Step.capture(sys,a,p,p);
      Step.begin(a);
      Step.capture(sys,a,p,new Vector3d(0,0,0.001));
      Step.finish(0.09, 0.025);
      assert a.shown==null;
      // Both continuous tracking and isolated requests should capture every tracked step.
      var target = new ServerSubLevel();
      for (int i = 0; i < 40; i++) {
        target.tracked = i < 20 || i % 4 == 0;
        target.shown = null;
        Step.begin(target);
        Step.capture(sys, target, p, p);
        Step.finish(0.09, 0.025);
        assert (target.shown != null) == (target.tracked && !Boolean.getBoolean("sfb.diagnostic"));
      }
    }
    BatchSmoke.run();
    CategorySmoke.run();
    DampingSmoke.run();
    PairingSmoke.run();
    JointSmoke.run();
    ResidualSmoke.run();
    dev.sableforcebridge.FluidSmoke.run();
    System.out.println("Substep smoke passed");
  }
}
