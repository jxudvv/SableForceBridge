package dev.sableforcebridge.mixin;

import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import dev.sableforcebridge.FluidHull;
import dev.sableforcebridge.FluidCacheLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerLevelPlot.class, remap = false)
abstract class ServerLevelPlotMixin implements FluidHull.Owner, FluidCacheLog.Owner {
    @Unique private FluidHull sfb$geometry;
    @Unique private FluidCacheLog.Window sfb$log;
    @Override public FluidCacheLog.Window sfb$cacheLog() { return sfb$log; }
    @Override public void sfb$cacheLog(FluidCacheLog.Window window) { sfb$log = window; }

    @Override public FluidHull sfb$hull() { return sfb$geometry; }
    @Override public void sfb$hull(FluidHull hull) { sfb$geometry = hull; }

    @Inject(method = "onBlockChange", at = @At("HEAD"), allow = 1)
    private void sfb$notice(BlockPos pos, BlockState state, CallbackInfo ci) {
        // This callback also fires for writes of the same state.
        if (sfb$log != null) sfb$log.notifyBlock(pos, state);
    }

    @Inject(method = "addChunkHolder", at = @At("HEAD"), allow = 1)
    private void sfb$addChunk(CallbackInfo ci) {
        if (sfb$log != null) sfb$log.chunk(true, sfb$geometry != null);
        sfb$geometry = null;
    }

    @Inject(method = "onRemoveChunkHolder", at = @At("HEAD"), allow = 1)
    private void sfb$removeChunk(CallbackInfo ci) {
        if (sfb$log != null) sfb$log.chunk(false, sfb$geometry != null);
        sfb$geometry = null;
    }
}
