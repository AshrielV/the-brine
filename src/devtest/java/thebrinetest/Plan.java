package thebrinetest;

import java.util.ArrayList;
import java.util.List;

/** What happens at which tick, one after the other. */
final class Plan {
    private final List<Integer> times = new ArrayList<>();
    private final List<Runnable> steps = new ArrayList<>();
    private int last;

    void then(int later, Runnable step) {
        this.last += later;
        this.times.add(this.last);
        this.steps.add(step);
    }

    boolean run(int tick) {
        for (int i = 0; i < this.times.size(); i++) if (this.times.get(i) == tick) this.steps.get(i).run();
        return tick > this.last;
    }
}
