package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;

public interface DisplayForces {
    void sfb$show(Map<Category, QueuedForceGroup> groups);

    static QueuedForceGroup combine(ServerSubLevel body, QueuedForceGroup existing, QueuedForceGroup extra) {
        if (existing == null) return extra;
        // Never append to the live group. Multiple UI readers may request the same snapshot.
        var view = new QueuedForceGroup(body);
        view.getRecordedPointForces().addAll(existing.getRecordedPointForces());
        view.getRecordedPointForces().addAll(extra.getRecordedPointForces());
        return view;
    }
}
