package dev.sableforcebridge.mixin;

import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.sableforcebridge.BatchTarget;
import dev.sableforcebridge.Step;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForceTotal.class, remap = false)
abstract class ForceTotalMixin {
    // Both the ServerSubLevel and Vec3 overloads delegate here.
    @Inject(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/api/physics/mass/MassData;Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V",
            at = @At("RETURN"), allow = 1)
    private void sfb$point(MassData mass, Vector3dc point, Vector3dc impulse, CallbackInfo ci) {
        Step.accumulate((ForceTotal) (Object) this, mass, point, impulse);
    }

    @Inject(method = "reset()V", at = @At("RETURN"), allow = 1)
    private void sfb$discard(CallbackInfo ci) {
        Step.discard((ForceTotal) (Object) this);
    }

    @Inject(method = "applyForceTotal(Ldev/ryanhcode/sable/api/physics/force/ForceTotal;)V",
            at = @At("RETURN"), allow = 1)
    private void sfb$merge(ForceTotal source, CallbackInfo ci) {
        Step.merge((ForceTotal) (Object) this, source);
    }

    @Inject(method = "applyForces(Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;)V",
            at = @At("RETURN"), allow = 1)
    private void sfb$submit(RigidBodyHandle handle, CallbackInfo ci) {
        ((BatchTarget) handle).sfb$submitted((ForceTotal) (Object) this);
    }
}
