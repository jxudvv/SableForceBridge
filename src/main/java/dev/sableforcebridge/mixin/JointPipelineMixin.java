package dev.sableforcebridge.mixin;

import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.physics.config.PhysicsConfigData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.sableforcebridge.JointTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
abstract class JointPipelineMixin {
    @Unique private final JointTracker sfb$joints = new JointTracker();

    @Inject(method = "addConstraint", at = @At("RETURN"))
    private void sfb$add(PhysicsPipelineBody a, PhysicsPipelineBody b, PhysicsConstraintConfiguration<?> config,
                         CallbackInfoReturnable<PhysicsConstraintHandle> cir) {
        sfb$joints.add(a, b, config, cir.getReturnValue());
    }

    @Inject(method = "updateConfigFrom", at = @At("RETURN"))
    private void sfb$config(PhysicsConfigData config, CallbackInfo ci) {
        sfb$joints.iterations(config.solverIterations);
    }

    @Inject(method = "physicsTick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;step(JD)V"), allow = 1)
    private void sfb$read(double dt, CallbackInfo ci) {
        sfb$joints.afterSolve();
    }

    @Inject(method = "remove(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;)V", at = @At("HEAD"))
    private void sfb$remove(ServerSubLevel body, CallbackInfo ci) {
        sfb$joints.remove(body);
    }

    @Inject(method = "dispose", at = @At("HEAD"))
    private void sfb$dispose(CallbackInfo ci) {
        sfb$joints.clear();
    }
}
