package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What one can choose on the plaque of a pylon. Whoever comes with fuel, above all a deployer, wants to feed the blaze and not to change that. */
class Options<E extends Enum<E> & INamedIconOptions> extends ScrollOptionBehaviour<E> {
    private final WorkingPylon pylon;

    Options(Class<E> options, Component label, WorkingPylon pylon) {
        super(options, label, pylon, new Plaque());
        this.pylon = pylon;
    }

    @Override
    public boolean bypassesInput(ItemStack held) {
        return super.bypassesInput(held) || this.pylon.isFuel(held);
    }
}
