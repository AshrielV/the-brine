package io.github.ashrielv.thebrine.mixin.compat;

import com.rekindled.embers.api.power.IEmberPacketReceiver;
import com.rekindled.embers.entity.EmberPacketEntity;
import io.github.ashrielv.thebrine.compat.EmberLinks;
import io.github.ashrielv.thebrine.compat.create.WorkingPylon;
import org.spongepowered.asm.mixin.Mixin;

/** Emitters can throw ember at a dawnstone pylon, and beam cannons can shoot it. Embers looks for that at the block itself. The other pylons have no use for it. */
@Mixin(value = WorkingPylon.class, remap = false)
abstract class EmberPylonMixin implements IEmberPacketReceiver {
    @Override
    public boolean hasRoomFor(double amount) {
        return EmberLinks.hasRoom(((WorkingPylon) (Object) this).pylon(), amount);
    }

    @Override
    public boolean onReceive(EmberPacketEntity packet) {
        return EmberLinks.receive(((WorkingPylon) (Object) this).pylon(), packet, packet.value);
    }
}
