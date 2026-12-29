package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.DoubleConsumer;

/**
 * What iron blazes do for everything that makes heat: its fuel lasts twice as long. This does not know what the machines are.
 * While one of them has its turn, solid fuel burns for twice the time, and there is a book about the lava and the ember that comes out of any tank and goes into another one.
 * Whatever is missing after that has been burned, and half of it goes back. So nothing that a machine only passes on becomes more.
 */
public final class Thrift {
    /** Something that has its own clock for its fuel, and looks at {@link #rests} itself. There is no book about it. */
    public interface Own {
    }

    /** Until when each of them has help. Only servers have any. */
    private static final Map<Level, Long2LongOpenHashMap> HELPED = new WeakHashMap<>();
    /** One mB cannot be halved, so it counts the next time. */
    private static final Map<Level, Long2IntOpenHashMap> LEFT = new WeakHashMap<>();
    /** Machines that make lava themselves, or get it from somewhere that is not in the book. What leaves them may have gone anywhere, so nothing goes back. */
    private static final Set<BlockEntity> SPRINGS = Collections.newSetFromMap(new WeakHashMap<>());
    /** Whose turn it is. A game with a client in it has two threads, and only that of the server has any business here. */
    @Nullable
    private static volatile Thrift open;

    private final Thread thread = Thread.currentThread();
    private final BlockEntity machine;
    private final Map<Fluid, Burned> fluids = new HashMap<>(2);
    private double ember;
    @Nullable
    private DoubleConsumer cell;

    private static final class Burned {
        private int amount;
        private FluidTank tank;
    }

    private Thrift(BlockEntity machine) {
        this.machine = machine;
    }

    public static void listen(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, (FurnaceFuelBurnTimeEvent event) -> {
            if (current() != null) event.setBurnTime(event.getBurnTime() * 2);
        });
    }

    // Who has help

    /** For this tick and the next one, so that nobody has to say when it is over. */
    static void help(Level level, BlockPos pos) {
        long now = level.getGameTime();
        Long2LongOpenHashMap here = HELPED.computeIfAbsent(level, one -> new Long2LongOpenHashMap());
        here.put(pos.asLong(), now + 1);
        if (now % 1200 == 0) here.values().removeIf(until -> until < now);
    }

    public static boolean isHelped(BlockEntity machine) {
        Level level = machine.getLevel();
        if (level == null || level.isClientSide) return false;
        Long2LongOpenHashMap here = HELPED.get(level);
        // Nobody has set back the clock.
        long until = here == null || here.isEmpty() ? 0 : here.get(machine.getBlockPos().asLong()), now = level.getGameTime();
        return until >= now && until <= now + 1 && until > 0;
    }

    /** Whether the clock of something with help stands still in this tick, which is every other one. */
    public static boolean rests(BlockEntity machine) {
        return isHelped(machine) && (machine.getLevel().getGameTime() & 1) == 0;
    }

    // The book

    /** The game comes to this one now. */
    public static void open(BlockEntity machine) {
        if (machine.getLevel() == null || machine.getLevel().isClientSide) return;
        open = !(machine instanceof Own) && isHelped(machine) ? new Thrift(machine) : null;
    }

    public static void close(BlockEntity machine) {
        Thrift book = current();
        if (book == null || book.machine != machine) return;
        open = null;
        book.settle();
    }

    @Nullable
    private static Thrift current() {
        Thrift book = open;
        return book != null && book.thread == Thread.currentThread() ? book : null;
    }

    /** Something has come out of this tank. */
    public static void drained(FluidTank tank, FluidStack fluid) {
        Thrift book = current();
        if (book == null || fluid.isEmpty() || !fluid.is(Content.HEATING_FUELS)) return;
        Burned burned = book.fluids.computeIfAbsent(fluid.getFluid(), one -> new Burned());
        burned.amount += fluid.getAmount();
        burned.tank = tank;
    }

    /** Something has gone into any tank. */
    public static void filled(FluidStack fluid, int amount) {
        Thrift book = current();
        if (book != null && amount > 0 && fluid.is(Content.HEATING_FUELS)) book.fluids.computeIfAbsent(fluid.getFluid(), one -> new Burned()).amount -= amount;
    }

    public static boolean isOpen() {
        return current() != null;
    }

    /** @param back puts some of it back to where it has come from */
    public static void emberTaken(double amount, DoubleConsumer back) {
        Thrift book = current();
        if (book == null || amount <= 0) return;
        book.ember += amount;
        book.cell = back;
    }

    public static void emberGiven(double amount) {
        Thrift book = current();
        if (book != null) book.ember -= amount;
    }

    private void settle() {
        if (this.ember > 0 && this.cell != null) this.cell.accept(this.ember / 2);
        this.fluids.forEach((fluid, burned) -> {
            if (burned.amount < 0) SPRINGS.add(this.machine);
            if (burned.amount <= 0 || burned.tank == null || SPRINGS.contains(this.machine)) return;
            Long2IntOpenHashMap left = LEFT.computeIfAbsent(this.machine.getLevel(), one -> new Long2IntOpenHashMap());
            int all = burned.amount + left.remove(this.machine.getBlockPos().asLong());
            if ((all & 1) != 0) left.put(this.machine.getBlockPos().asLong(), 1);
            if (all > 1) burned.tank.fill(new FluidStack(fluid, all / 2), IFluidHandler.FluidAction.EXECUTE);
        });
    }
}
