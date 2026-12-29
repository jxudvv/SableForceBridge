package dev.sableforcebridge;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Server-thread diagnostics. Observe plot notifications separately from actual state transitions. */
public final class FluidCacheLog {
    public interface Owner {
        Window sfb$cacheLog();
        void sfb$cacheLog(Window window);
    }

    private final Map<ServerSubLevel, Window> active = new IdentityHashMap<>();
    private long clock;

    public void tick(ServerSubLevelContainer container, boolean enabled) {
        clock++;
        if (!enabled && active.isEmpty()) return;
        var it = active.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var body = entry.getKey();
            var w = entry.getValue();
            if (!enabled || body.isRemoved() || clock - w.first >= 100 || clock - w.last >= 20) {
                ((Owner) (Object) body.getPlot()).sfb$cacheLog(null);
                LoggerFactory.getLogger(SableForceBridge.ID).info("fluid-cache body={} ticks={} {}",
                        body, clock - w.first, w.summary());
                it.remove();
            }
        }
        if (!enabled) return;
        for (var body : container.getAllSubLevels()) {
            if (body.isRemoved() || !body.isTrackingIndividualQueuedForces()) continue;
            var plot = body.getPlot();
            var box = plot.getBoundingBox();
            if (box == null) continue;
            var w = active.get(body);
            if (w == null) {
                w = new Window(clock, box);
                active.put(body, w);
                ((Owner) (Object) plot).sfb$cacheLog(w);
            }
            w.last = clock;
        }
    }

    static final class Site {
        int notifications, clears, changes;
        BlockState before, after, requested;
    }

    public static final class Window {
        private final long first;
        private long last;
        private final BlockPos origin;
        final Map<BlockPos, Site> sites = new HashMap<>();
        int hits, builds, expired, resized, notices, blockClears, changes, overflow;
        int added, removed, chunkClears;

        Window(long tick, BoundingBox3ic box) {
            first = last = tick;
            origin = new BlockPos(box.minX(), box.minY(), box.minZ());
        }

        private Site site(BlockPos pos) {
            var site = sites.get(pos);
            if (site != null) return site;
            if (sites.size() >= 1024) {
                overflow++;
                return null;
            }
            site = new Site();
            sites.put(pos.immutable(), site);
            return site;
        }

        public void notifyBlock(BlockPos pos, BlockState state) {
            notices++;
            var site = site(pos);
            if (site == null) return;
            site.notifications++;
            site.requested = state;
        }

        void change(BlockPos pos, BlockState before, BlockState after, boolean cleared) {
            changes++;
            if (cleared) blockClears++;
            var site = site(pos);
            if (site == null) return;
            site.changes++;
            if (cleared) site.clears++;
            site.before = before;
            site.after = after;
        }

        public void chunk(boolean add, boolean cleared) {
            if (add) added++;
            else removed++;
            if (cleared) chunkClears++;
        }

        void scan(FluidHull hull, BoundingBox3ic box, boolean hit) {
            if (hit) hits++;
            else {
                builds++;
                if (hull != null) {
                    if (hull.bounds.equals(box)) expired++;
                    else resized++;
                }
            }
        }

        private String describe(BlockPos pos, Site s) {
            var state = s.requested != null ? s.requested : s.after;
            return "block=" + BuiltInRegistries.BLOCK.getKey(state.getBlock())
                    + " local=(" + pos.subtract(origin).toShortString() + ") clears=" + s.clears
                    + " notices=" + s.notifications + " changes=" + s.changes
                    + (s.before == null ? " requested=" + state : " last=" + s.before + " -> " + s.after);
        }

        String summary() {
            var top = sites.entrySet().stream()
                    .sorted(Comparator.<Map.Entry<BlockPos, Site>>comparingInt(e -> e.getValue().clears)
                            .thenComparingInt(e -> e.getValue().notifications)
                            .thenComparingInt(e -> e.getValue().changes).reversed())
                    .limit(5).map(e -> describe(e.getKey(), e.getValue())).toList();
            return "hits=" + hits + " builds=" + builds + " expired=" + expired + " resized=" + resized
                    + " notices=" + notices + " changes=" + changes + " blockClears=" + blockClears
                    + " chunkAdds=" + added + " chunkRemoves=" + removed + " chunkClears=" + chunkClears
                    + " origin=(" + origin.toShortString() + ") sites=" + sites.size()
                    + " overflow=" + overflow + " top=" + top;
        }
    }
}
