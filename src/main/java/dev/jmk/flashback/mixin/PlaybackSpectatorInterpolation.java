package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.jmk.flashback.playback.RecordedCamera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InterpolationHandler.class)
abstract class PlaybackSpectatorInterpolation {
    @Shadow @Final private Entity entity;

    @WrapOperation(method = "interpolateTo", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/InterpolationHandler;interpolationSteps:I"))
    private int jmk$discardExtraSpectatorEasing(InterpolationHandler handler, Operation<Integer> original) {
        int steps = original.call(handler);
        return steps > 1 && this.entity.level().isClientSide() && RecordedCamera.useRecordedAttachment(this.entity) ? 1 : steps;
    }
}
