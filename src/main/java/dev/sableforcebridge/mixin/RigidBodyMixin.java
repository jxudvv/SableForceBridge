package dev.sableforcebridge.mixin;

import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.sableforcebridge.Step;
import dev.sableforcebridge.BatchTarget;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RigidBodyHandle.class, remap = false)
abstract class RigidBodyMixin implements BatchTarget {
    @Shadow @Final private PhysicsPipelineBody body;
    @Shadow @Final private SubLevelPhysicsSystem physicsSystem;

    @Override
    public void sfb$submitted(ForceTotal total) {
        if (body instanceof ServerSubLevel level) Step.submit(total, physicsSystem, level);
        else Step.discard(total);
    }

    @Inject(method = "applyImpulseAtPoint(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V", at = @At("RETURN"), allow = 1)
    private void sfb$joml(Vector3dc point, Vector3dc impulse, CallbackInfo ci) {
        if (body instanceof ServerSubLevel level) Step.capture(physicsSystem, level, point, impulse);
    }

    @Inject(method = "applyImpulseAtPoint(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("RETURN"), allow = 1)
    private void sfb$vec(Vec3 point, Vec3 impulse, CallbackInfo ci) {
        if (body instanceof ServerSubLevel level && level.isTrackingIndividualQueuedForces()) {
            Step.capture(physicsSystem, level, new Vector3d(point.x, point.y, point.z),
                    new Vector3d(impulse.x, impulse.y, impulse.z));
        }
    }
}
