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
import java.util.List;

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
            for (Network other : HoodNetworks.this.beside(this)) other.value = value;
            HoodNetworks.this.setDirty();
        }

        @Nullable
        public CompoundTag wishes() {
            return this.wishes;
        }

        public void setWishes(CompoundTag wishes) {
            this.wishes = wishes;
            for (Network other : HoodNetworks.this.beside(this)) other.wishes = wishes;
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

    /** A combinerator is a network of its own. Which kind that is depends on whoever is linked to it. */
    void host(UUID id) {
        if (this.all.computeIfAbsent(id, one -> new Network("")).hoods.add(id)) this.setDirty();
    }

    /** The last combinerator on its way, or itself if there is none. */
    private Network last(Network network) {
        for (int i = 0; i < Port.DEPTH && this.all.get(network.prism) instanceof Network next; i++) network = next;
        return network;
    }

    /** All others whose blazes become one with those of this one. */
    private List<Network> beside(Network network) {
        Network last = this.last(network);
        return this.all.values().stream().filter(other -> other != network && this.last(other) == last).toList();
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

    /** Every prism belongs to a single network, so any other one has to do without it from now on. Only those with the same kind of blaze can share a combinerator. Returns false if that is not possible. */
    public boolean link(UUID id, UUID prism) {
        Network network = this.all.get(id);
        if (network == null || prism.equals(id) || this.isCombined(id, prism)) return false;
        if (prism.equals(network.prism)) return true;
        this.claim(network, prism, 0);
        // Whoever comes later wants what the others want.
        this.beside(network).stream().filter(other -> other.value >= 0 || other.wishes != null).findFirst().ifPresent(other -> {
            if (other.value >= 0) network.value = other.value;
            if (other.wishes != null) network.wishes = other.wishes;
        });
        this.setDirty();
        return true;
    }

    /** Whether this one is a combinerator, and not a few hoods. */
    private boolean isHub(UUID id) {
        return this.all.get(id) instanceof Network network && network.hoods.contains(id);
    }

    /** Whether these are hoods, and the prism already belongs to a combinerator. Nobody gets a prism that is stronger and faster at once. */
    public boolean isCombined(UUID id, UUID prism) {
        return !this.isHub(id) && !this.isHub(prism) && this.all.entrySet().stream().anyMatch(one -> prism.equals(one.getValue().prism) && this.isHub(one.getKey()));
    }

    /** Another kind of blaze takes all of the way with it. */
    private void claim(Network network, UUID goal, int depth) {
        for (Network other : this.all.values()) if (other != network && goal.equals(other.prism) && !this.agree(network, other)) other.prism = null;
        network.prism = goal;
        Network hub = this.all.get(goal);
        if (hub == null || network.kind.isEmpty() || hub.kind.equals(network.kind)) return;
        hub.kind = network.kind;
        hub.value = -1;
        hub.wishes = null;
        if (hub.prism != null && depth < Port.DEPTH) this.claim(hub, hub.prism, depth + 1);
    }

    public void unlink(UUID id, UUID prism) {
        Network network = this.all.get(id);
        if (network == null || !prism.equals(network.prism)) return;
        network.prism = null;
        this.setDirty();
    }

    /** Whether both of them may be linked to the combinerator that one of them is linked to. */
    private boolean agree(Network network, Network other) {
        return this.all.containsKey(other.prism) && (network.kind.equals(other.kind) || network.kind.isEmpty() || other.kind.isEmpty());
    }

    /** Whether some other network has this one already, and does not share it. */
    public boolean isTaken(UUID id, UUID prism) {
        Network network = this.all.get(id);
        return this.all.values().stream().anyMatch(one -> one != network && prism.equals(one.prism) && (network == null || !this.agree(network, one)));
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
