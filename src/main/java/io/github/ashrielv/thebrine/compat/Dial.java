package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.Tunable;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** How the blocks in here show their numbers to other mods. */
public record Dial(ResourceLocation id, int least, int most, IntSupplier chosen, @Nullable IntConsumer chooser, RedstoneInput input, DoubleSupplier now, String unit) implements Tunable {
    /** One that is nothing but a signal. */
    public static Dial signal(String name, RedstoneInput input) {
        return new Dial(TheBrine.id(name), 0, STRONGEST, () -> STRONGEST, null, input, input::get, "");
    }

    @Override
    public int setting() {
        return Math.clamp(this.chosen.getAsInt(), this.least, this.most);
    }

    @Override
    public boolean canSet() {
        return this.chooser != null;
    }

    @Override
    public void set(int setting) {
        if (this.chooser != null) this.chooser.accept(Math.clamp(setting, this.least, this.most));
    }

    @Override
    public int signal() {
        return this.input.get();
    }

    @Override
    public void force(int signal) {
        this.input.force(signal);
    }

    @Override
    public void release() {
        this.input.release();
    }

    @Override
    public boolean isForced() {
        return this.input.isForced();
    }

    @Override
    public double value() {
        return this.now.getAsDouble();
    }
}
