package dev.sableforcebridge;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.IdentityHashMap;
import java.util.Map;

/** One instance per physics system. Only the server thread updates the windows. */
public final class FluidStats {
    private static final Logger LOG = LoggerFactory.getLogger(SableForceBridge.ID);
    private final Map<ServerSubLevel, Window> windows = new IdentityHashMap<>(1);

    enum Outcome { WET, DRY, BOX_LIMIT, CHECK_LIMIT, MISSING_CHUNK, INVALID }

    static final class Window {
        final int limit;
        final int[] counts = new int[Outcome.values().length];
        long x, y, z, totalNs, peakNs, voxels, checks, pruned;
        int cacheHits, missingPlot;
        int attempts, maxChecks;
        boolean seen;

        Window(int limit) {
            this.limit = limit;
        }

        void add(Outcome status, long elapsed, int eligible, int queries) {
            seen = true;
            attempts++;
            counts[status.ordinal()]++;
            totalNs += elapsed;
            peakNs = Math.max(peakNs, elapsed);
            voxels += eligible;
            checks += queries;
            maxChecks = Math.max(maxChecks, queries);
        }

        int count(Outcome status) {
            return counts[status.ordinal()];
        }

        void log(ServerSubLevel body) {
            LOG.info("fluid-stats body={} size={}x{}x{} volume={}/{} attempts={} avgUs={} peakUs={} " +
                            "avgVoxels={} avgChecks={} maxChecks={}/{} wet={} dry={} boxLimit={} checkLimit={} missingChunk={} invalid={} cacheHits={} avgPruned={} missingPlot={} missingWorld={}",
                    body, x, y, z, FluidForces.boxVolume(x, y, z), limit, attempts,
                    totalNs / (1000.0 * attempts), peakNs / 1000.0, (double) voxels / attempts,
                    (double) checks / attempts, maxChecks, FluidForces.checkLimit(limit),
                    count(Outcome.WET), count(Outcome.DRY), count(Outcome.BOX_LIMIT),
                    count(Outcome.CHECK_LIMIT), count(Outcome.MISSING_CHUNK), count(Outcome.INVALID),
                    cacheHits, (double) pruned / attempts, missingPlot, count(Outcome.MISSING_CHUNK) - missingPlot);
        }
    }

    Window window(ServerSubLevel body, int limit) {
        var window = windows.get(body);
        if (window == null || window.limit != limit) {
            if (window != null) window.log(body);
            window = new Window(limit);
            windows.put(body, window);
        }
        return window;
    }

    public void endTick() {
        if (windows.isEmpty()) return;
        var it = windows.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var window = entry.getValue();
            if (!window.seen || window.attempts >= 100) {
                window.log(entry.getKey());
                it.remove();
            } else {
                window.seen = false;
            }
        }
    }
}
