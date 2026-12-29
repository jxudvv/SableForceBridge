package dev.sableforcebridge;

import com.electronwill.nightconfig.core.CommentedConfig;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;

import static dev.sableforcebridge.FluidForces.Cell.*;

public final class FluidBlockSmoke {
    private static void configDefaults() {
        var config = CommentedConfig.inMemory();
        BridgeConfig.SPEC.correct(config, (action, path, previous, value) -> {});
        assert BridgeConfig.SPEC.isCorrect(config);
        assert config.size() == 3 && config.getInt("fluidScanVolumeLimit") == 32768;
        assert Boolean.TRUE.equals(config.get("tracking.trackConstraintReactions"));
        assert Boolean.TRUE.equals(config.get("tracking.trackResidualForce"));
        for (String key : List.of("tracking.trackWaterBuoyancy", "tracking.trackWaterDrag")) {
            assert Boolean.FALSE.equals(config.get(key));
            assert config.getComment(key).startsWith("May affect performance");
        }
        assert Boolean.FALSE.equals(config.get("debug.logForceTracking"));
        assert Boolean.FALSE.equals(config.get("debug.logFluidScanStats"));
        assert Boolean.FALSE.equals(config.get("debug.logFluidCacheInvalidations"));
        config.set("tracking.trackResidualForce", false);
        config.set("tracking.trackWaterDrag", true);
        config.set("debug.logForceTracking", true);
        config.set("debug.logFluidScanStats", true);
        config.set("fluidScanVolumeLimit", 1048576);
        assert BridgeConfig.SPEC.isCorrect(config);
    }

    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        configDefaults();
        var sparse = new FluidHull(new BoundingBox3i(-1, 0, 15, 16, 0, 16), 0);
        assert sparse.visitColumns((cx, cz) -> cx == 0 ? null : Blocks.STONE.defaultBlockState(),
                (state, x, z) -> sparse.add(x, 0, z, state));
        assert sparse.voxels.size() == 4;
        assert sparse.voxels.getFirst().x() == -1 && sparse.voxels.getLast().x() == 16;
        assert !sparse.visitColumns((cx, cz) -> null, (chunk, x, z) -> { throw new AssertionError(); });
        var box = new BoundingBox3i(0, 0, 0, 2, 0, 0);
        var hull = new FluidHull(box, 10);
        var log = new FluidCacheLog.Window(0, box);
        var cursor = new BlockPos.MutableBlockPos(1, 0, 0);
        var stone = Blocks.STONE.defaultBlockState();
        var lamp = Blocks.REDSTONE_LAMP.defaultBlockState();
        class Plot implements FluidHull.Owner, FluidCacheLog.Owner {
            FluidHull cached = hull;
            FluidCacheLog.Window diagnostics = log;
            public FluidHull sfb$hull() { return cached; }
            public void sfb$hull(FluidHull value) { cached = value; }
            public FluidCacheLog.Window sfb$cacheLog() { return diagnostics; }
            public void sfb$cacheLog(FluidCacheLog.Window value) { diagnostics = value; }
        }
        var plot = new Plot();
        FluidHull.change(plot, 1, 0, 0, stone, lamp);
        assert plot.cached == null;
        log.notifyBlock(cursor, lamp);
        plot.cached = hull;
        log.notifyBlock(cursor, lamp);
        FluidHull.change(plot, 1, 0, 0, lamp, lamp);
        assert plot.cached == hull;
        cursor.set(2, 0, 0);
        log.notifyBlock(cursor, stone);
        log.chunk(true, false);
        log.chunk(false, true);
        log.scan(null, box, false);
        log.scan(hull, box, true);
        log.scan(hull, box, false);
        log.scan(hull, new BoundingBox3i(0, 0, 0, 5, 0, 0), false);
        assert log.changes == 1 && log.notices == 3 && log.blockClears == 1;
        assert log.chunkClears == 1 && log.added == 1 && log.removed == 1;
        assert log.hits == 1 && log.builds == 3 && log.expired == 1 && log.resized == 1;
        assert log.summary().contains("top=[block=minecraft:redstone_lamp local=(1, 0, 0) clears=1 notices=2 changes=1");
        for (int i = 3; i <= 1025; i++) log.notifyBlock(cursor.set(i, 0, 0), stone);
        assert log.sites.size() == 1024 && log.overflow == 1;
        // Replay the basket's repeated writes with a canonical state from Minecraft.
        var replay = new FluidCacheLog.Window(0, box);
        plot.sfb$cacheLog(replay);
        for (int i = 0; i < 314; i++) {
            replay.notifyBlock(BlockPos.ZERO, lamp);
            FluidHull.change(plot, 0, 0, 0, lamp, lamp);
            assert plot.cached == hull;
        }
        assert replay.notices == 314 && replay.changes == 0 && replay.blockClears == 0;
        var lit = lamp.cycle(BlockStateProperties.LIT);
        FluidHull.change(plot, 0, 0, 0, lamp, lit);
        assert plot.cached == null;
        FluidHull.change(plot, 0, 0, 0, lit, lamp);
        assert replay.changes == 2 && replay.blockClears == 1;
        plot.sfb$cacheLog(null);
        plot.cached = hull;
        FluidHull.change(plot, 0, 0, 0, lamp, lamp);
        assert plot.cached == hull;
        FluidHull.change(plot, 0, 0, 0, lamp, Blocks.AIR.defaultBlockState());
        assert plot.cached == null;
        plot.cached = hull;
        FluidHull.change(plot, 0, 0, 0, Blocks.AIR.defaultBlockState(), stone);
        assert plot.cached == null;
        assert hull.valid(new BoundingBox3i(box), 109);
        assert !hull.valid(box, 110) && !hull.valid(box, 9);
        assert !hull.valid(new BoundingBox3i(1, 0, 0, 3, 0, 0), 11);
        hull.add(0, 0, 0, Blocks.STONE.defaultBlockState());
        hull.add(1, 0, 0, Blocks.OAK_SLAB.defaultBlockState());
        hull.add(2, 0, 0, Blocks.STONE.defaultBlockState());
        int[] calls = {0};
        var values = hull.coefficients(state -> {
            calls[0]++;
            return state.is(Blocks.STONE) ? 1 : 0.5;
        });
        assert calls[0] == 2 && hull.voxels.size() == 3;
        assert values[hull.voxels.get(2).material()] == 1 && values[hull.voxels.get(1).material()] == 0.5;
        assert hull.coefficients(state -> 0.25)[0] == 0.25;
        assert hull.coefficients(state -> Double.NaN) == null;
        var colliders = new FluidColliders(EmptyBlockGetter.INSTANCE);
        for (var liquid : List.of(Blocks.WATER, Blocks.LAVA)) {
            for (int level : new int[]{0, 1, 7, 8, 15}) {
                var state = liquid.defaultBlockState().setValue(LiquidBlock.LEVEL, level);
                assert FluidColliders.fluid(state) == FLUID;
                assert !colliders.accepts(state, VoxelNeighborhoodState.CORNER);
            }
        }
        for (var block : List.of(
                Blocks.STONE, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.COBBLESTONE_WALL)) {
            var state = block.defaultBlockState();
            assert FluidColliders.fluid(state) == DRY;
            assert VoxelNeighborhoodState.isSolid(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state);
            assert VoxelNeighborhoodState.isFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state)
                    == (block == Blocks.STONE);
            assert colliders.accepts(state, VoxelNeighborhoodState.CORNER);
            assert !colliders.accepts(state, VoxelNeighborhoodState.INTERIOR);
            assert !colliders.accepts(state, VoxelNeighborhoodState.EMPTY);
            if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
                var wet = state.setValue(BlockStateProperties.WATERLOGGED, true);
                assert FluidColliders.fluid(wet) == DRY;
                assert colliders.accepts(wet, VoxelNeighborhoodState.CORNER);
            }
        }
        assert !colliders.accepts(Blocks.AIR.defaultBlockState(), VoxelNeighborhoodState.CORNER);
        assert !colliders.accepts(Blocks.TORCH.defaultBlockState(), VoxelNeighborhoodState.CORNER);
        System.out.println("Fluid block checks passed");
    }
}
