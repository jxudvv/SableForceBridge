package dev.sableforcebridge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.sableforcebridge.DisplayForces;
import dev.sableforcebridge.Category;
import dev.sableforcebridge.SableForceBridge;
import dev.sableforcebridge.Step;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Map;

@Mixin(value = ServerSubLevel.class, remap = false)
abstract class ServerSubLevelMixin implements DisplayForces {
    @Unique private Map<Category, QueuedForceGroup> sfb$display;

    @Override
    public void sfb$show(Map<Category, QueuedForceGroup> groups) {
        sfb$display = groups;
    }

    @WrapOperation(method = "prePhysicsTick", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/block/BlockEntitySubLevelActor;sable$physicsTick(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;D)V"))
    private void sfb$actor(BlockEntitySubLevelActor actor, ServerSubLevel body, RigidBodyHandle handle,
                           double dt, Operation<Void> original) {
        try (var scope = Step.enterActor(Category.forActor(actor.getClass().getName()))) {
            original.call(actor, body, handle, dt);
        }
    }

    @Inject(method = "prePhysicsTickBegin", at = @At("RETURN"), allow = 1)
    private void sfb$reset(CallbackInfo ci) {
        sfb$display = null;
        Step.begin((ServerSubLevel) (Object) this);
    }

    @Inject(method = "getQueuedForceGroups", at = @At("RETURN"), cancellable = true, allow = 1)
    private void sfb$includeDisplay(CallbackInfoReturnable<Object2ObjectMap<ForceGroup, QueuedForceGroup>> cir) {
        if (sfb$display == null || !((ServerSubLevel) (Object) this).isTrackingIndividualQueuedForces()) return;
        var view = new Object2ObjectOpenHashMap<ForceGroup, QueuedForceGroup>();
        if (cir.getReturnValue() != null) view.putAll(cir.getReturnValue());
        for (var entry : sfb$display.entrySet()) {
            var key = SableForceBridge.group(entry.getKey());
            view.put(key, DisplayForces.combine((ServerSubLevel) (Object) this, view.get(key), entry.getValue()));
        }
        cir.setReturnValue(view);
    }
}
