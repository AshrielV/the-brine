package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * From which containers a copper blaze draws, and into which ones it pours that. The first click makes an input, and all further ones are its outputs.
 * Whoever clicks on one of those once more turns it into the next input, and what comes after that belongs to it.
 */
public final class Pipework {
    public static final int INPUTS = 3;
    private static final String INPUT = "Input", OUTPUTS = "Outputs";

    /** An input and where its fluid goes, in the order of the clicks. */
    public record Route(BlockPos input, List<BlockPos> outputs) {
        private Route copy() {
            return new Route(this.input, new ArrayList<>(this.outputs));
        }
    }

    /** What has come of a click. */
    public enum Click {
        INPUT, OUTPUT,
        /** It is the output of several inputs now. */
        SHARED,
        /** There are as many inputs as there can be, so it stays an output. */
        FULL
    }

    private List<Route> routes = new ArrayList<>();
    /** The input that the next outputs belong to. */
    private int current;
    /** How it was before the last output has become an input, as long as that has no outputs itself. */
    @Nullable
    private List<Route> before;
    private int currentBefore;

    public List<Route> routes() {
        return this.routes;
    }

    public boolean isEmpty() {
        return this.routes.isEmpty();
    }

    public void clear() {
        this.routes = new ArrayList<>();
        this.current = 0;
        this.before = null;
    }

    // Choosing

    public Click click(BlockPos pos) {
        pos = pos.immutable();
        if (this.routes.isEmpty()) {
            this.routes.add(new Route(pos, new ArrayList<>()));
            this.current = 0;
            return Click.INPUT;
        }
        Route now = this.routes.get(this.current);
        int input = this.input(pos);
        if (input == this.current) {
            if (this.before == null) return Click.INPUT;
            this.routes = this.before;
            this.current = this.currentBefore;
            this.before = null;
            return this.isShared(pos) ? Click.SHARED : Click.OUTPUT;
        }
        if (input >= 0) {
            this.current = input;
            this.before = null;
            return Click.INPUT;
        }
        if (now.outputs.contains(pos)) return this.convert(pos);
        now.outputs.add(pos);
        this.before = null;
        return this.isShared(pos) ? Click.SHARED : Click.OUTPUT;
    }

    /** From an output to an input. Inputs that have nowhere to go now, since this was all they had, are forgotten. */
    private Click convert(BlockPos pos) {
        List<Route> next = new ArrayList<>();
        for (Route route : this.routes) {
            Route rest = route.copy();
            rest.outputs.remove(pos);
            if (!rest.outputs.isEmpty()) next.add(rest);
        }
        if (next.size() >= INPUTS) return Click.FULL;
        next.add(new Route(pos, new ArrayList<>()));
        this.before = this.routes;
        this.currentBefore = this.current;
        this.routes = next;
        this.current = next.size() - 1;
        return Click.INPUT;
    }

    /** Returns whether there was anything to remove. */
    public boolean remove(BlockPos pos) {
        return this.removeIf(pos::equals);
    }

    /** An input takes all of its outputs along that no other one has. */
    public boolean removeIf(Predicate<BlockPos> gone) {
        Route now = this.routes.isEmpty() ? null : this.routes.get(this.current);
        boolean any = this.routes.removeIf(route -> gone.test(route.input));
        for (Route route : this.routes) any |= route.outputs.removeIf(gone);
        if (!any) return false;
        this.before = null;
        this.current = this.routes.contains(now) ? this.routes.indexOf(now) : Math.max(0, this.routes.size() - 1);
        return true;
    }

    /**
     * The last input may have none, but the others need somewhere to go.
     *
     * @param common whether an output gets something from all the inputs. If there is one like that, none of them is useless.
     */
    public void tidy(Predicate<BlockPos> common) {
        if (this.routes.stream().anyMatch(route -> !route.outputs.isEmpty()) && this.routes.stream().flatMap(route -> route.outputs.stream()).noneMatch(common)) this.routes.removeIf(route -> route.outputs.isEmpty());
        this.current = Math.max(0, this.routes.size() - 1);
        this.before = null;
    }

    private int input(BlockPos pos) {
        for (int i = 0; i < this.routes.size(); i++) if (this.routes.get(i).input.equals(pos)) return i;
        return -1;
    }

    private boolean isShared(BlockPos output) {
        return this.routes.stream().filter(route -> route.outputs.contains(output)).count() > 1;
    }

    public boolean isInput(BlockPos pos) {
        return this.input(pos) >= 0;
    }

    /** Whether it is the input that gets the next outputs, or one of its outputs. */
    public boolean isCurrent(BlockPos pos) {
        if (this.routes.isEmpty()) return false;
        Route now = this.routes.get(this.current);
        return now.input.equals(pos) || now.outputs.contains(pos);
    }

    /** All the places, each of them once. */
    public Set<BlockPos> places() {
        Set<BlockPos> all = new LinkedHashSet<>();
        for (Route route : this.routes) {
            all.add(route.input);
            all.addAll(route.outputs);
        }
        return all;
    }

    // Keeping

    /** The same with all the places somewhere else. */
    public Pipework map(UnaryOperator<BlockPos> to) {
        Pipework next = new Pipework();
        for (Route route : this.routes) next.routes.add(new Route(to.apply(route.input), new ArrayList<>(route.outputs.stream().map(to).toList())));
        next.current = this.current;
        return next;
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (Route route : this.routes) {
            CompoundTag tag = new CompoundTag();
            tag.put(INPUT, save(route.input));
            ListTag outputs = new ListTag();
            for (BlockPos output : route.outputs) outputs.add(save(output));
            tag.put(OUTPUTS, outputs);
            list.add(tag);
        }
        return list;
    }

    public static IntArrayTag save(BlockPos pos) {
        return new IntArrayTag(new int[]{pos.getX(), pos.getY(), pos.getZ()});
    }

    /** Does not trust it: it may come from the game of a player. */
    public static Pipework load(ListTag list) {
        Pipework pipes = new Pipework();
        for (int i = 0; i < Math.min(list.size(), INPUTS); i++) {
            CompoundTag tag = list.getCompound(i);
            BlockPos input = load(tag.getIntArray(INPUT));
            if (input == null || pipes.isInput(input)) continue;
            Set<BlockPos> outputs = new LinkedHashSet<>();
            ListTag places = tag.getList(OUTPUTS, Tag.TAG_INT_ARRAY);
            for (int o = 0; o < places.size(); o++) {
                BlockPos output = load(places.getIntArray(o));
                if (output != null && !output.equals(input)) outputs.add(output);
            }
            pipes.routes.add(new Route(input, new ArrayList<>(outputs)));
        }
        pipes.current = Math.max(0, pipes.routes.size() - 1);
        return pipes;
    }

    @Nullable
    public static BlockPos load(int[] at) {
        return at.length == 3 ? new BlockPos(at[0], at[1], at[2]) : null;
    }
}
