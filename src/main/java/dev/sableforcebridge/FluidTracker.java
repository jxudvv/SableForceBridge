package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3d;
import org.slf4j.LoggerFactory;

import static dev.sableforcebridge.FluidForces.Cell;
import static dev.sableforcebridge.FluidStats.Outcome;

final class FluidTracker implements FluidForces.FluidGrid {
    private final ServerLevel level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private LevelChunk chunk;
    private final LevelChunk[] chunks = new LevelChunk[64];
    private FluidForces.Sum sum;
    private Outcome outcome = Outcome.INVALID;

    private FluidTracker(ServerLevel level) {
        this.level = level;
    }

    private LevelChunk column(int x, int z) {
        int cx = x >> 4, cz = z >> 4;
        if (chunk == null || chunk.getPos().x != cx || chunk.getPos().z != cz) {
            int index = (cx & 7) | ((cz & 7) << 3);
            chunk = chunks[index];
            if (chunk == null || chunk.getPos().x != cx || chunk.getPos().z != cz)
                chunks[index] = chunk = level.getChunkSource().getChunkNow(cx, cz);
        }
        return chunk;
    }

    @Override
    public int top(int x, int z) {
        // Highest non-air cell is a conservative bound even for waterfalls and lava.
        var current = column(x, z);
        return current == null ? Integer.MAX_VALUE : current.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
    }

    @Override
    public Cell at(int x, int y, int z) {
        if (column(x, z) == null) return Cell.UNKNOWN;
        var state = chunk.getBlockState(cursor.set(x, y, z));
        return FluidColliders.fluid(state);
    }

    static FluidForces sample(PhysicsPipeline pipeline, ServerSubLevel body, boolean lift, boolean drag,
                              int volumeLimit, FluidStats stats) {
        var window = stats == null ? null : stats.window(body, volumeLimit);
        boolean trace = Step.trace;
        long start = window != null || trace ? System.nanoTime() : 0;
        var scan = new FluidTracker(body.getLevel());
        var result = scan.run(pipeline, body, lift, drag, volumeLimit, window);
        if (window != null || trace) {
            long elapsed = System.nanoTime() - start;
            var sum = scan.sum;
            int checks = sum == null ? 0 : sum.candidates;
            if (window != null) {
                window.add(scan.outcome, elapsed, sum == null ? 0 : sum.voxels, checks);
                if (sum != null) window.pruned += sum.pruned;
            }
            if (trace) LoggerFactory.getLogger(SableForceBridge.ID).info(
                    "fluid body={} tick={} candidates={} outcome={} volume={} displaced={} forces={} ns={}",
                    body, scan.level.getGameTime(), checks, scan.outcome, sum == null ? 0 : sum.volume,
                    sum == null ? 0 : sum.displaced, result, elapsed);
        }
        return result;
    }

    private FluidForces skip(Outcome reason) {
        outcome = reason;
        return null;
    }

    private FluidForces run(PhysicsPipeline pipeline, ServerSubLevel body, boolean lift, boolean drag,
                            int volumeLimit, FluidStats.Window window) {
        var mass = body.getMassTracker();
        if (mass == null || mass.isInvalid() || mass.getCenterOfMass() == null || !mass.getCenterOfMass().isFinite())
            return null;
        var plot = body.getPlot();
        var box = plot.getBoundingBox();
        if (box == null) return null;
        long width = (long) box.maxX() - box.minX() + 1;
        long height = (long) box.maxY() - box.minY() + 1;
        long depth = (long) box.maxZ() - box.minZ() + 1;
        if (window != null) {
            window.x = width;
            window.y = height;
            window.z = depth;
        }
        long cells = FluidForces.boxVolume(width, height, depth);
        if (cells == 0) return null;
        if (cells > volumeLimit) return skip(Outcome.BOX_LIMIT);

        var pose = pipeline.readPose(body, new Pose3d());
        var linear = pipeline.getLinearVelocity(body, new Vector3d());
        var angular = pipeline.getAngularVelocity(body, new Vector3d());
        if (!linear.isFinite() || !angular.isFinite() || !pose.orientation().isFinite()) return null;
        sum = new FluidForces.Sum(mass.getCenterOfMass(), pose.position(), pose.orientation(),
                linear, angular, width + height + depth - 3, volumeLimit);
        var owner = (FluidHull.Owner) (Object) plot;
        var hull = owner.sfb$hull();
        var bounds = new BoundingBox3i(box);
        long tick = level.getGameTime();
        boolean hit = hull != null && hull.valid(bounds, tick);
        var log = ((FluidCacheLog.Owner) (Object) plot).sfb$cacheLog();
        if (log != null) log.scan(hull, bounds, hit);
        if (!hit) {
            owner.sfb$hull(null);
            hull = new FluidHull(bounds, tick);
            if (!build(body, hull)) {
                if (window != null) window.missingPlot++;
                return skip(Outcome.MISSING_CHUNK);
            }
            owner.sfb$hull(hull);
        } else if (window != null) {
            window.cacheHits++;
        }
        double[] coefficients = hull.coefficients(PhysicsBlockPropertyHelper::getVolume);
        if (coefficients == null) return null;
        for (var v : hull.voxels) {
            if (!sum.block(v.x(), v.y(), v.z(), coefficients[v.material()], this)) {
                if (sum.overBudget) return skip(Outcome.CHECK_LIMIT);
                if (sum.missingChunk) return skip(Outcome.MISSING_CHUNK);
                return null;
            }
        }
        outcome = sum.volume > 0 ? Outcome.WET : Outcome.DRY;
        return sum.result(lift, drag);
    }

    private boolean build(ServerSubLevel body, FluidHull hull) {
        var plot = body.getPlot();
        var box = hull.bounds;
        if (!plot.contains(box.minX(), box.minZ()) || !plot.contains(box.maxX(), box.maxZ())) return false;
        // Avoid Level.getChunk. Cache empty plot slots as well as populated chunks.
        var local = new LevelAccelerator(body.getLevel()) {
            private LevelChunk cached;
            private int cx = Integer.MIN_VALUE, cz;
            boolean missing;

            @Override
            public LevelChunk getChunk(int x, int z) {
                if (cx != x || cz != z) {
                    cx = x;
                    cz = z;
                    var holder = plot.getChunkHolder(plot.toLocal(new ChunkPos(x, z)));
                    cached = holder == null ? null : holder.getChunk();
                    if (holder != null && cached == null) missing = true;
                }
                return cached;
            }

            @Override
            public BlockState getBlockState(BlockPos p) {
                if (p.getX() < box.minX() || p.getX() > box.maxX() || p.getY() < box.minY()
                        || p.getY() > box.maxY() || p.getZ() < box.minZ() || p.getZ() > box.maxZ())
                    return Blocks.AIR.defaultBlockState();
                var neighbor = getChunk(p);
                if (neighbor != null) return neighbor.getBlockState(p);
                return Blocks.AIR.defaultBlockState();
            }
        };
        var colliders = new FluidColliders(body.getLevel());
        var pos = new BlockPos.MutableBlockPos();
        boolean found = hull.visitColumns(local::getChunk, (plotChunk, x, z) -> {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                var state = plotChunk.getBlockState(pos.set(x, y, z));
                if (state.isAir()) continue;
                var voxel = VoxelNeighborhoodState.getState(local, pos, plotChunk);
                if (!colliders.accepts(state, voxel)) continue;
                hull.add(x, y, z, state);
            }
        });
        return found && !local.missing;
    }
}
