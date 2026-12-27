package dev.sableforcebridge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Step;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
abstract class PhysicsSystemMixin {
    @Unique private double sfb$linearDamping;

    // Use the same per-dimension coefficient that Sable passes to the physics scene.
    @Inject(method = "initialize", allow = 1, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/PhysicsPipeline;init(Lorg/joml/Vector3dc;D)V"))
    private void sfb$rememberDamping(CallbackInfo ci, @Local(ordinal = 0) double drag) {
        sfb$linearDamping = drag;
    }

    @WrapMethod(method = "tickPipelinePhysics", require = 1, allow = 1)
    private void sfb$scope(ServerSubLevelContainer container, Operation<Void> original) {
        try (var ignored = new Step((SubLevelPhysicsSystem) (Object) this)) {
            original.call(container);
        }
    }

    @Inject(method = "tickPipelinePhysics", allow = 1, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/platform/SableEventPublishPlatform;postPhysicsTick(Ldev/ryanhcode/sable/sublevel/system/SubLevelPhysicsSystem;D)V"))
    private void sfb$publish(ServerSubLevelContainer container, CallbackInfo ci, @Local(ordinal = 0) double dt) {
        Step.finish(sfb$linearDamping, dt);
    }
}
