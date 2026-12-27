package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import java.util.ArrayList;
import java.util.List;

import static dev.sableforcebridge.Matcher.Sample;

/** One actor invocation on one recipient, or the substep's unattributed bucket for that body. */
final class Pairing {
    private record Write(QueuedForceGroup group, int index, QueuedForceGroup.PointForce entry, Sample sample) {
        boolean live(ServerSubLevel body) {
            var groups = body.getQueuedForceGroups();
            var entries = group.getRecordedPointForces();
            return groups != null && groups.containsValue(group)
                    && index < entries.size() && entries.get(index) == entry;
        }
    }

    private final List<Sample> candidates = new ArrayList<>();
    private List<Write> writes;
    private Matcher.Result paired;
    private long comparisons;
    private int filtered;

    void add(Sample sample) {
        // A late batch can change which candidate deserves an identity match.
        paired = null;
        if (sample.visible()) candidates.add(sample);
        else filtered++;
    }

    void recorded(QueuedForceGroup group) {
        var entries = group.getRecordedPointForces();
        int index = entries.size() - 1;
        var entry = entries.get(index);
        if (writes == null) writes = new ArrayList<>();
        writes.add(new Write(group, index, entry, Sample.copy(entry.point(), entry.force(), Category.UNCLASSIFIED)));
        paired = null;
    }

    void endCallback() {
        if (!candidates.isEmpty() && writes != null) match(null);
    }

    private void match(ServerSubLevel validate) {
        var records = new ArrayList<Sample>(writes.size());
        for (var write : writes) {
            if (validate == null || write.live(validate)) records.add(write.sample);
        }
        paired = Matcher.reconcile(candidates, records);
        comparisons += paired.comparisons();
    }

    void collect(ServerSubLevel body, Report report) {
        report.filtered += filtered;
        if (candidates.isEmpty()) return;
        report.captured += candidates.size();
        if (writes == null) {
            report.missing.addAll(candidates);
            return;
        }
        // A group may be reset or detached after a successful write.
        if (paired != null) {
            for (var write : writes) {
                if (!write.live(body)) {
                    paired = null;
                    break;
                }
            }
        }
        if (paired == null) match(body);
        report.identity += paired.identity();
        report.comparisons += comparisons;
        report.ambiguous += paired.ambiguous();
        report.missing.addAll(paired.missing());
    }

    static final class Report {
        final List<Sample> missing = new ArrayList<>();
        int captured, filtered, ambiguous, identity;
        long comparisons;
    }
}
