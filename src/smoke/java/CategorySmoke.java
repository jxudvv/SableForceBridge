import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.DisplayForces;
import dev.sableforcebridge.Step;
import org.joml.Vector3d;

final class CategorySmoke {
    static void run() {
        var body = new ServerSubLevel();
        var sys = new SubLevelPhysicsSystem();
        var total = new ForceTotal();
        var j = new Vector3d(0, 9, 0);
        var p = new Vector3d(1, 2, 3);
        var engine = Category.forActor("com.maxenonyme.highseas.block.entity.BoatEngineBlockEntity");
        var tracks = Category.forActor("dev.qwxon.tracks.content.blocks.sable_track.SableTrackBlockEntity");
        assert Category.forActor("dev.devce.rocketnautics.content.blocks.RocketThrusterBlockEntity") == Category.PROPULSION;
        assert Category.forActor("other.UnknownBlockEntity") == Category.UNCLASSIFIED;
        try (var scope = new Step(sys)) {
            Step.begin(body);
            try (var engineScope = Step.enterActor(engine)) {
                Step.capture(sys, body, p, j);
                try (var tracksScope = Step.enterActor(tracks)) {
                    Step.accumulate(total, body.getMassTracker(), p, j);
                }
                Step.capture(sys, body, p, j);
            }
            Step.submit(total, sys, body);
            Step.capture(sys, body, p, j);
            Step.finish(0.09, 0.025);
        }
        if (Boolean.getBoolean("sfb.diagnostic")) {
            assert body.displayed == null;
            return;
        }
        assert body.displayed.size() == 3;
        assert body.displayed.get(Category.MECHANICAL).getRecordedPointForces().size() == 1;
        assert body.displayed.get(Category.UNCLASSIFIED).getRecordedPointForces().size() == 1;
        var original = new QueuedForceGroup(body);
        original.recordPointForce(p, j);
        var extra = body.displayed.get(Category.PROPULSION);
        for (int reader = 0; reader < 2; reader++) {
            assert DisplayForces.combine(body, original, extra).getRecordedPointForces().size() == 3;
        }
        assert original.getRecordedPointForces().size() == 1;
        assert extra.getRecordedPointForces().size() == 2;
        System.out.println("Source classification and shared propulsion group passed");
    }
}
