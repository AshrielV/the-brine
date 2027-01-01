package io.github.ashrielv.thebrine.compat.create;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.IntSupplier;
import net.minecraft.util.Mth;

/** A number that one can choose on the plaque of a pylon. For some of them the last choice is that the redstone signal decides. */
class Slider extends ScrollValueBehaviour {
    /** What the value is then, no matter how far the numbers go. */
    static final int REDSTONE = 1000;
    private static final int LARGEST = 1 << 16;
    /** How many choices there is room for on the screen. */
    private static final int ROOM = 256;

    private final WorkingPylon pylon;
    private final IntSupplier most, worth;
    private final boolean redstone;
    private final int marks;
    private final String unit;

    /**
     * @param most     the largest number, which may change
     * @param worth    what each of them really is, which may change as well
     * @param redstone whether there is one more choice after that
     * @param marks    how many numbers there are from one mark to the next one
     * @param unit     what comes after the number
     */
    Slider(Component label, WorkingPylon pylon, IntSupplier most, IntSupplier worth, boolean redstone, int marks, String unit, int first) {
        super(label, pylon, new Plaque());
        this.pylon = pylon;
        this.most = most;
        this.worth = worth;
        this.redstone = redstone;
        this.marks = marks;
        this.unit = unit;
        this.value = first;
        this.between(0, redstone ? LARGEST : most.getAsInt());
        this.withFormatter(value -> value == REDSTONE ? Component.translatable("the_brine.prism.redstone.short").getString() : Integer.toString(Math.min(value, most.getAsInt()) * worth.getAsInt()));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        int step = this.step(), last = this.last() + (this.redstone ? 1 : 0);
        return new ValueSettingsBoard(this.label, last, this.marks, ImmutableList.of(Component.translatable("the_brine.prism.value")), new ValueSettingsFormatter(settings ->
                this.redstone && settings.value() >= last ? Component.translatable("the_brine.prism.redstone") : Component.literal(Math.min(settings.value() * step, this.most.getAsInt()) * this.worth.getAsInt() + this.unit)));
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
        int chosen = Math.min(settings.value() * this.step(), this.most.getAsInt());
        if (this.redstone && settings.value() > this.last()) chosen = REDSTONE;
        else if (this.redstone && chosen == REDSTONE) chosen++;
        if (chosen == this.getValue()) return;
        this.setValue(chosen);
        this.playFeedbackSound(this);
    }

    @Override
    public ValueSettings getValueSettings() {
        int most = this.most.getAsInt();
        return new ValueSettings(0, this.getValue() == REDSTONE ? this.last() + 1 : Math.min(this.getValue(), most) / this.step());
    }

    /** With a long way to choose from, not every block of it has a place of its own. */
    private int step() {
        return Math.max(Mth.positiveCeilDiv(this.most.getAsInt(), ROOM), 1);
    }

    private int last() {
        return Mth.positiveCeilDiv(this.most.getAsInt(), this.step());
    }

    /** A number for one of them makes no sense for another one. */
    @Override
    public String getClipboardKey() {
        return "the_brine" + this.unit;
    }

    @Override
    public boolean bypassesInput(ItemStack held) {
        return super.bypassesInput(held) || this.pylon.isForPylon(held);
    }
}
