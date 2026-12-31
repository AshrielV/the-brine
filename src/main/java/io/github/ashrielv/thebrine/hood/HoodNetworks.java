package io.github.ashrielv.thebrine.hood;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** All networks of blaze hoods in this world: which kind of blaze is in there, which prism they are for, and what their panels say. Whatever is not loaded still belongs to its network. */
public final class HoodNetworks extends SavedData {
    private static final String NAME = "the_brine_hoods", ALL = "Networks", ID = "Id", KIND = "Kind", HOODS = "Hoods", PRISM = "Prism", VALUE = "Value", WISHES = "Wishes";
    private static final Factory<HoodNetworks> FACTORY = new Factory<>(HoodNetworks::new, HoodNetworks::load);

    /** One of them. */
    public final class Network {
        /** There is only one kind of blaze in it, see {@link HoodEntity#kind}. */
        private String kind;
        private final Set<UUID> hoods = new HashSet<>();
        @Nullable
        private UUID prism;
        /** What all of the panels say, or less than 0 if nobody has said so yet. */
        private int value = -1;
        /** The same for the window of invar blazes. */
        @Nullable
        private CompoundTag wishes;

        private Network(String kind) {
            this.kind = kind;
        }

        public String kind() {
            return this.kind;
        }

        /** How many hoods there are, also those that are not loaded. */
        public int size() {
            return this.hoods.size();
        }

        /** The prism that all of them are linked to, or null. */
        @Nullable
        public UUID prism() {
            return this.prism;
        }

        public int value() {
            return this.value;
        }

        public void setValue(int value) {
            if (this.value == value) return;
            this.value = value;
            HoodNetworks.this.setDirty();
        }

        @Nullable
        public CompoundTag wishes() {
            return this.wishes;
        }

        public void setWishes(CompoundTag wishes) {
            this.wishes = wishes;
            HoodNetworks.this.setDirty();
        }
    }

    private final Map<UUID, Network> all = new HashMap<>();

    private HoodNetworks() {
    }

    public static HoodNetworks of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    @Nullable
    public Network get(@Nullable UUID id) {
        return id == null ? null : this.all.get(id);
    }

    /** Whether a hood with this kind of blaze may be a part of that. Nobody minds one that is empty. */
    boolean accepts(UUID id, String kind) {
        Network network = this.all.get(id);
        return network == null || network.hoods.isEmpty() || network.kind.equals(kind);
    }

    /** Returns whether there was a place for it. */
    boolean join(UUID id, UUID hood, String kind) {
        if (!this.accepts(id, kind)) return false;
        Network network = this.all.computeIfAbsent(id, one -> new Network(kind));
        if (!network.kind.equals(kind)) {
            // None of that makes any sense for another kind.
            network.kind = kind;
            network.value = -1;
            network.wishes = null;
            this.setDirty();
        }
        if (network.hoods.add(hood)) this.setDirty();
        return true;
    }

    /** The last one takes the whole network with it. */
    void leave(UUID id, UUID hood) {
        Network network = this.all.get(id);
        if (network == null || !network.hoods.remove(hood)) return;
        if (network.hoods.isEmpty()) this.all.remove(id);
        this.setDirty();
    }

    /** Every prism belongs to a single network, so any other one has to do without it from now on. */
    public void link(UUID id, UUID prism) {
        Network network = this.all.get(id);
        if (network == null || prism.equals(network.prism)) return;
        for (Network other : this.all.values()) if (prism.equals(other.prism)) other.prism = null;
        network.prism = prism;
        this.setDirty();
    }

    public void unlink(UUID id, UUID prism) {
        Network network = this.all.get(id);
        if (network == null || !prism.equals(network.prism)) return;
        network.prism = null;
        this.setDirty();
    }

    /** Whether some network has this one already. */
    public boolean isTaken(UUID prism) {
        return this.all.values().stream().anyMatch(one -> prism.equals(one.prism));
    }

    // Saving

    private static HoodNetworks load(CompoundTag tag, HolderLookup.Provider registries) {
        HoodNetworks networks = new HoodNetworks();
        for (Tag one : tag.getList(ALL, Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) one;
            if (!saved.hasUUID(ID)) continue;
            Network network = networks.new Network(saved.getString(KIND));
            for (Tag hood : saved.getList(HOODS, Tag.TAG_INT_ARRAY)) network.hoods.add(NbtUtils.loadUUID(hood));
            network.prism = saved.hasUUID(PRISM) ? saved.getUUID(PRISM) : null;
            network.value = saved.getInt(VALUE);
            network.wishes = saved.contains(WISHES) ? saved.getCompound(WISHES) : null;
            networks.all.put(saved.getUUID(ID), network);
        }
        return networks;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        this.all.forEach((id, network) -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID(ID, id);
            saved.putString(KIND, network.kind);
            ListTag hoods = new ListTag();
            for (UUID hood : network.hoods) hoods.add(NbtUtils.createUUID(hood));
            saved.put(HOODS, hoods);
            if (network.prism != null) saved.putUUID(PRISM, network.prism);
            saved.putInt(VALUE, network.value);
            if (network.wishes != null) saved.put(WISHES, network.wishes);
            all.add(saved);
        });
        tag.put(ALL, all);
        return tag;
    }
}
