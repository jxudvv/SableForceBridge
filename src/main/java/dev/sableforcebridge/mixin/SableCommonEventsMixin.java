package dev.sableforcebridge.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.SableCommonEvents;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.sableforcebridge.FluidHull;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SableCommonEvents.class, remap = false)
abstract class SableCommonEventsMixin {
    @Inject(method = "handleBlockChange", allow = 1, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/sublevel/plot/PlotChunkHolder;handleBlockChange(IIILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private static void sfb$change(ServerLevel level, LevelChunk chunk, int x, int y, int z,
                                   BlockState before, BlockState after, CallbackInfo ci, @Local LevelPlot plot) {
        if (plot instanceof FluidHull.Owner owner) FluidHull.change(owner, x, y, z, before, after);
    }
}
