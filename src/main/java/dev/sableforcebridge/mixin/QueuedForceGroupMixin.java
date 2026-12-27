package dev.sableforcebridge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.sableforcebridge.Step;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QueuedForceGroup.class, remap = false)
abstract class QueuedForceGroupMixin {
    @Shadow @Final private ServerSubLevel subLevel;

    @WrapMethod(method = "applyAndRecordPointForce(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V",
            require = 1, allow = 1)
    private void sfb$native(Vector3dc point, Vector3dc impulse, Operation<Void> original) {
        var previous = Step.swapNative((QueuedForceGroup) (Object) this);
        try {
            original.call(point, impulse);
        } finally {
            Step.swapNative(previous);
        }
    }

    // Sable returns early for disabled tracking and tiny impulses. Observe only the actual append.
    @Inject(method = "recordPointForce(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", shift = At.Shift.AFTER),
            require = 1, allow = 1)
    private void sfb$recorded(Vector3dc point, Vector3dc impulse, CallbackInfo ci) {
        Step.recorded(subLevel, (QueuedForceGroup) (Object) this);
    }
}
