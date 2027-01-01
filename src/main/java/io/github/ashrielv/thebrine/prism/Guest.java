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

/**
 * Whoever comes to a prism through a caged pipe. For everybody who deals with the prism there is a pylon at the end of that pipe, and all that somebody needs in there comes from the real ones, which are below their hoods.
 * One of these leads: it is the one that everybody sees. The others make it faster, or larger if they have come through a combinerator.
 */
public final class Guest implements Pylon.Holder {
    private static final String POWER = "Power", SHOWN = "Shown";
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

    private final PrismEntity prism;
    private final Pylon pylon;
    private final Map<Pylon, Support> supports = new LinkedHashMap<>();
    @Nullable
    private Pylon lead;
    private int alone;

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
        boolean wanted = !active.isEmpty(), fueled = active.stream().anyMatch(Support::fueled);
        // Those that a combinerator has made into one count as one. Whoever has a signal is a part of that, as some only come once there is something to do.
        this.pylon.setHelpers((int) active.stream().filter(one -> !one.combined).count() + (active.stream().anyMatch(Support::combined) ? 1 : 0));
        this.pylon.setMagnitude(Math.min((int) this.supports.values().stream().filter(one -> one.combined && one.signal > 0).count(), Config.COMBINERATOR.get()));
        PylonJob power = this.pylon.power();
        if (this.lead != null) {
            CreateMod.instruct(power, this.supports.get(this.lead).value, active.stream().mapToInt(Support::signal).max().orElse(0), fueled);
            if (now % PACE == 0 && power instanceof Etcher own && this.lead.power() instanceof Etcher other) own.adopt(other);
        }
        if (power instanceof PrismPower one) one.look(level, this.prism.getBlockPos());
        boolean acts = power != null && (wanted && ascent.isThere() ? power.work(level, fueled) : power.pause(level, true));
        ascent.go(wanted || acts);
        BlazePrism.light(level, this.prism.getBlockPos(), ascent.isLit());
        this.pylon.announce(fueled);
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
        return drunk;
    }

    @Override
    public boolean hasFuel() {
        return this.supports.keySet().stream().anyMatch(Pylon::hasFuel);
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
        if (shown) this.pylon.saveLook(tag);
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
    }
}
