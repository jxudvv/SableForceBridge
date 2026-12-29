package dev.sableforcebridge;

import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import dev.ryanhcode.sable.api.block.BlockSubLevelDynamicCollider;
import dev.ryanhcode.sable.api.physics.collider.SableCollisionContext;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.IdentityHashMap;

/** Read-only counterpart of Rapier's collider bakery. Never allocate native collider IDs. */
final class FluidColliders implements BlockGetter {
    private final LevelHeightAccessor level;
    private final IdentityHashMap<BlockState, Boolean> shapes = new IdentityHashMap<>();
    private BlockState origin;

    FluidColliders(LevelHeightAccessor level) {
        this.level = level;
    }

    static FluidForces.Cell fluid(BlockState state) {
        // Rapier treats every liquid voxel as a unit cell, including flowing levels.
        return VoxelNeighborhoodState.isLiquid(state) ? FluidForces.Cell.FLUID : FluidForces.Cell.DRY;
    }

    boolean accepts(BlockState state, VoxelNeighborhoodState voxel) {
        if (voxel == VoxelNeighborhoodState.EMPTY || voxel == VoxelNeighborhoodState.INTERIOR
                || state.isAir() || VoxelNeighborhoodState.isLiquid(state)
                || state.getBlock() instanceof BlockSubLevelDynamicCollider) return false;
        // Only existence matters. Several boxes (e.g. stairs) still contribute one voxel.
        Boolean cached = shapes.get(state);
        if (cached != null) return cached;
        origin = state;
        var shape = state.getBlock() instanceof BlockSubLevelCollisionShape custom
                ? custom.getSubLevelCollisionShape(this, state)
                : state.getCollisionShape(this, BlockPos.ZERO, SableCollisionContext.get());
        boolean collides = shape != null && !shape.isEmpty();
        shapes.put(state, collides);
        return collides;
    }

    // As in PhysicsColliderBlockGetter, expose only the state at the origin.
    @Override public BlockState getBlockState(BlockPos pos) {
        return BlockPos.ZERO.equals(pos) ? origin : Blocks.AIR.defaultBlockState();
    }

    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public int getHeight() { return level.getHeight(); }
    @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
}
