package dev.sableforcebridge;

import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.function.ToDoubleFunction;

/** Geometry only. Keep scan order and refresh data-driven coefficients once per state per scan. */
public final class FluidHull {
    public interface Owner {
        FluidHull sfb$hull();
        void sfb$hull(FluidHull hull);
    }

    // Sable forwards the canonical states returned by the section write.
    public static void change(Owner owner, int x, int y, int z, BlockState before, BlockState after) {
        if (before == after) return;
        boolean cleared = owner.sfb$hull() != null;
        if (cleared) owner.sfb$hull(null);
        if (owner instanceof FluidCacheLog.Owner diagnostics) {
            var log = diagnostics.sfb$cacheLog();
            if (log != null) log.change(new BlockPos(x, y, z), before, after, cleared);
        }
    }

    record Voxel(int x, int y, int z, int material) {}
    final ArrayList<Voxel> voxels = new ArrayList<>();
    final BoundingBox3i bounds;
    final long built;
    private final IdentityHashMap<BlockState, Integer> materials = new IdentityHashMap<>();

    FluidHull(BoundingBox3i bounds, long tick) {
        this.bounds = bounds;
        built = tick;
    }

    boolean valid(BoundingBox3i box, long tick) {
        // Periodically rebuild even if another mod bypassed normal Sable plot notifications.
        return tick >= built && tick - built < 100 && bounds.equals(box);
    }

    interface Lookup<T> { T chunk(int cx, int cz); }
    interface Column<T> { void visit(T chunk, int x, int z); }

    // A long or irregular hull may have unallocated chunks inside its rectangular bounds.
    <T> boolean visitColumns(Lookup<T> lookup, Column<T> visitor) {
        boolean found = false;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                T chunk = lookup.chunk(x >> 4, z >> 4);
                if (chunk == null) continue;
                found = true;
                visitor.visit(chunk, x, z);
            }
        }
        return found;
    }

    void add(int x, int y, int z, BlockState state) {
        int index = materials.computeIfAbsent(state, key -> materials.size());
        voxels.add(new Voxel(x, y, z, index));
    }

    double[] coefficients(ToDoubleFunction<BlockState> volume) {
        double[] values = new double[materials.size()];
        for (var entry : materials.entrySet()) {
            double value = volume.applyAsDouble(entry.getKey());
            if (!Double.isFinite(value) || value < 0) return null;
            values[entry.getValue()] = value;
        }
        return values;
    }
}
