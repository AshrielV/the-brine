package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;

/**
 * Whoever comes to a prism through a caged pipe. For everybody who deals with the prism there is a pylon at the end of that pipe, and all that somebody needs in there comes from the real ones, which are below their hoods.
 * One of these leads: it is the one that everybody sees. The others make it faster, or larger if they have come through a combinerator.
 */
public final class Guest implements Pylon.Holder {
    private static final String POWER = "Power", SHOWN = "Shown", BEFORE = "Before", CROWD = "Crowd";
    /** For how many ticks it waits for somebody before it is gone. Their part of the world may only not be loaded yet. */
    private static final int PATIENCE = 40, PACE = 5;

    /**
     * What one of the hoods says, again and again.
     *
     * @param value  what the panel for the prism says
     * @param signal the redstone signal into the pylon
     * @param active whether its blaze is in the pipe
     * @param combined whether that one has come through a combinerator
     * @param at     when that was
     */
    private record Support(Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined, long at) {
    }

    /** All that the hoods have said, put together. */
    private record Job(int value, int signal, boolean wanted, boolean fueled, int helpers, int magnitude) {
        private static final Job NONE = new Job(0, 0, false, false, 1, 1);

        /** Whether this is as much as there has been before. */
        boolean isLike(Job before) {
            return this.wanted && (this.fueled || !before.fueled) && this.helpers >= before.helpers && this.magnitude >= before.magnitude;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Value", this.value);
            tag.putInt("Signal", this.signal);
            tag.putBoolean("Fueled", this.fueled);
            tag.putInt("Helpers", this.helpers);
            tag.putInt("Magnitude", this.magnitude);
            return tag;
        }

        static Job load(CompoundTag tag) {
            return new Job(tag.getInt("Value"), tag.getInt("Signal"), true, tag.getBoolean("Fueled"), Math.max(tag.getInt("Helpers"), 1), Math.max(tag.getInt("Magnitude"), 1));
        }
    }

    private final PrismEntity prism;
    private final Pylon pylon;
    private final Map<Pylon, Support> supports = new LinkedHashMap<>();
    @Nullable
    private Pylon lead;
    private int alone;
    /** How many pylons there are behind it. On both sides. */
    private int crowd;
    private Job job = Job.NONE;
    /** For how many ticks it goes on with what it has been doing when the world was saved. Its pylons may come back later than the prism, and nothing that hangs on it should fall down until then. */
    private int waiting;

    Guest(PrismEntity prism) {
        this.prism = prism;
        this.pylon = new Pylon(prism, this);
    }

    @Override
    public Pylon pylon() {
        return this.pylon;
    }

    public boolean isThere() {
        return this.pylon.soul() != null;
    }

    /** How many pylons have a way here, no matter what they are doing. On both sides. */
    public int crowd() {
        return this.crowd;
    }

    /** Whether there is a reason for anybody to come. */
    public boolean isReady() {
        return this.isThere() && (!(this.pylon.power() instanceof PrismPower power) || power.isReady());
    }

    /** Every tick, from all pylons that have a way here. */
    public void support(Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined) {
        if (pylon.level() != null) this.supports.put(pylon, new Support(pylon, value, signal, active, fueled, combined, pylon.level().getGameTime()));
    }

    /** There is somebody else, so there is something else to do. */
    @Override
    public void changed() {
        if (this.pylon.level() instanceof ServerLevel server && this.pylon.power() != null) this.pylon.power().end(server);
        this.pylon.setPower(this.pylon.soul() == null || !CreateMod.isLoaded() ? null : CreateMod.newPower(this.pylon));
    }

    @Override
    public void tick() {
        this.pylon.plug(this.prism.sink() != null);
        if (this.pylon.level() instanceof ServerLevel server) this.work(server);
        else if (this.isThere()) this.pylon.watch();
    }

    private void work(ServerLevel level) {
        long now = level.getGameTime();
        // Some of them have had their turn in this tick, and others have not.
        this.supports.values().removeIf(one -> one.at < now - 1 || one.at > now || one.pylon.soul() == null);
        this.alone = this.supports.isEmpty() ? this.alone + 1 : 0;
        if (this.lead == null || !this.supports.containsKey(this.lead)) this.lead = this.supports.values().stream().filter(Support::active).findFirst().or(() -> this.supports.values().stream().findFirst()).map(Support::pylon).orElse(null);
        if (this.lead != null && this.lead.soul() != this.pylon.soul()) {
            this.pylon.relieve(this.lead.soul());
            this.prism.tell();
        }
        if (this.lead != null && this.lead.placer() != null && !Objects.equals(this.lead.placer(), this.pylon.placer())) this.pylon.setPlacer(this.lead.placer());
        if (this.crowd != this.supports.size()) {
            this.crowd = this.supports.size();
            this.prism.tell();
        }
        if (!this.isThere()) return;
        Ascent ascent = this.pylon.ascent();
        if (this.alone > PATIENCE && !ascent.isAway()) {
            this.pylon.take(null);
            this.pylon.setHelpers(1);
            this.pylon.setMagnitude(1);
            this.prism.tell();
            BlazePrism.light(level, this.prism.getBlockPos(), false);
            return;
        }
        List<Support> active = this.supports.values().stream().filter(Support::active).toList();
        this.job = this.agree(active);
        boolean wanted = this.job.wanted, fueled = this.job.fueled;
        this.pylon.setHelpers(this.job.helpers);
        this.pylon.setMagnitude(this.job.magnitude);
        PylonJob power = this.pylon.power();
        if (this.lead != null || this.waiting > 0) CreateMod.instruct(power, this.job.value, this.job.signal, fueled);
        if (this.lead != null && now % PACE == 0 && power instanceof Etcher own && this.lead.power() instanceof Etcher other) own.adopt(other);
        CombineratorEntity sink = this.prism.sink();
        if (power instanceof PrismPower one) one.look(level, sink != null ? null : this.prism.getBlockPos());
        boolean acts = power != null && (sink == null && wanted && ascent.isThere() ? power.work(level, fueled) : power.pause(level, true));
        ascent.go(wanted || acts);
        BlazePrism.light(level, this.prism.getBlockPos(), ascent.isLit());
        this.pylon.announce(fueled);
        // Two of them may point at each other.
        if (sink != null && sink.isOpen(level, 0) && this.best() instanceof Support one) sink.support(level, one.pylon, one.value, one.signal, one.active && ascent.isThere(), one.fueled, true, 0);
    }

    /** No side of a combinerator takes more than one of them, so that had better be one with a signal, and with fuel. */
    @Nullable
    private Support best() {
        Support best = this.lead == null ? null : this.supports.get(this.lead);
        for (Support one : this.supports.values()) if (best == null || worth(one) > worth(best)) best = one;
        return best;
    }

    private static int worth(Support one) {
        return one.signal <= 0 ? 0 : 1 + (one.active ? 1 : 0) + (one.fueled || one.pylon.hasFire() ? 2 : 0);
    }

    /** With fuel, only those that burn some of it count, so that one of them cannot do that for all others. */
    private Job agree(List<Support> active) {
        boolean fueled = active.stream().anyMatch(Support::fueled);
        // Those that a combinerator has made into one count as one. Whoever has a signal is a part of that, as some only come once there is something to do.
        int alone = (int) active.stream().filter(one -> !one.combined && (!fueled || one.fueled)).count(), combined = active.stream().anyMatch(Support::combined) ? 1 : 0;
        int magnitude = (int) this.supports.values().stream().filter(one -> one.combined && one.signal > 0 && (!fueled || one.fueled || one.pylon.hasFire())).count();
        Job now = new Job(this.lead == null ? this.job.value : this.supports.get(this.lead).value, active.stream().mapToInt(Support::signal).max().orElse(0), !active.isEmpty(), fueled,
                Math.max(alone + combined, 1), Math.clamp(magnitude, 1, Config.COMBINERATOR.get()));
        if (this.waiting > 0 && (now.isLike(this.job) || --this.waiting == 0)) this.waiting = 0;
        return this.waiting > 0 ? this.job : now;
    }

    /** Everybody who could give something. */
    @Override
    public List<Pylon> suppliers(Pylon own) {
        return List.copyOf(this.supports.keySet());
    }

    @Override
    public int drink(int amount) {
        int drunk = 0;
        for (Pylon one : this.suppliers(this.pylon)) if (drunk < amount) drunk += one.drink(amount - drunk);
        // Nobody has had a chance to give anything yet.
        return this.waiting > 0 ? amount : drunk;
    }

    @Override
    public boolean hasFuel() {
        return this.waiting > 0 && this.job.fueled || this.supports.keySet().stream().anyMatch(Pylon::hasFuel);
    }

    @Override
    public void destroyed() {
        if (this.pylon.level() instanceof ServerLevel server && this.pylon.power() != null) this.pylon.power().end(server);
    }

    void forgetLoads() {
        if (this.pylon.power() != null) this.pylon.power().forgetLoads();
    }

    // Saving

    /** @param shown whether that is for clients */
    CompoundTag save(HolderLookup.Provider registries, boolean shown) {
        CompoundTag tag = new CompoundTag();
        this.pylon.save(tag);
        tag.putBoolean(SHOWN, shown);
        if (shown) tag.putInt(CROWD, this.crowd);
        if (shown) this.pylon.saveLook(tag);
        else if (this.job.wanted) tag.put(BEFORE, this.job.save());
        if (this.pylon.power() == null) return tag;
        CompoundTag power = new CompoundTag();
        if (shown) this.pylon.power().saveShown(power, registries);
        else this.pylon.power().save(power, registries);
        tag.put(POWER, power);
        return tag;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.pylon.load(tag);
        if (this.pylon.power() != null) this.pylon.power().load(tag.getCompound(POWER), registries);
        if (tag.getBoolean(SHOWN)) this.pylon.loadLook(tag);
        this.crowd = tag.getInt(CROWD);
        this.job = tag.contains(BEFORE) ? Job.load(tag.getCompound(BEFORE)) : Job.NONE;
        this.waiting = this.job.wanted ? PATIENCE : 0;
    }
}
