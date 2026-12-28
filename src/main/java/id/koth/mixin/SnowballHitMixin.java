package id.koth.mixin;

import id.koth.KothGame;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Di Minecraft biasa bola salju tidak mendorong pemain, jadi kita tambahkan. */
@Mixin(Projectile.class)
public class SnowballHitMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void koth$dorong(EntityHitResult hit, CallbackInfo ci) {
        Projectile self = (Projectile) (Object) this;
        if (self.level().isClientSide() || self.getType() != EntityTypes.SNOWBALL) return;
        if (!(hit.getEntity() instanceof ServerPlayer target) || !KothGame.isPlaying(target)) return;
        Vec3 v = self.getDeltaMovement();
        Vec3 dorong = new Vec3(v.x, 0, v.z).normalize().scale(id.koth.Settings.snowPower);
        target.setDeltaMovement(dorong.x, 0.36, dorong.z);
        target.connection.send(new ClientboundSetEntityMotionPacket(target));
    }
}
