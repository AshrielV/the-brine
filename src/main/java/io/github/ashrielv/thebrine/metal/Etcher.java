package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An invar blaze makes things out of what is in the chamber. Its rods fly to the first inventory in front of the nozzle, and while a white ray burns there, they etch the new thing into its wall, which then is in there.
 * This is all that one can see of that, and what players choose. How things are made is something that only Create knows.
 */
public abstract class Etcher extends PrismPower {
    private static final String FILTER = "Filter", CHOICES = "Choices", NOTES = "Notes";
    /** In ticks: when the rods are at the inventory, when the thing is done, and when they are back. */
    public static final int THERE = 12, DONE = 46, END = 58;
    /** How far away the inventory may be, and how many it makes at once. */
    public static final int RANGE = 7, BATCH = 64;

    /**
     * One way to make something.
     *
     * @param fueled  whether that takes molten metal
     * @param picture what EMI and JEI call it, which is nearly always its own name
     */
    public record Option(RecipeHolder<?> recipe, boolean fueled, ResourceLocation picture) {
        public ResourceLocation id() {
            return this.recipe.id();
        }
    }

    private ItemStack filter = ItemStack.EMPTY;
    /** For each kind of item the recipe that somebody has chosen for it. */
    private final Map<ResourceLocation, ResourceLocation> choices = new HashMap<>();
    /** What goggles say about it. The first line is the title. */
    private List<Component> notes = List.of();
    // What it makes at the moment, and where: on this side of this block, at a place that is seen as its neighbors see it.
    protected ItemStack product = ItemStack.EMPTY;
    protected BlockPos block = BlockPos.ZERO;
    protected Vec3 spot = Vec3.ZERO;
    protected Direction face = Direction.UP;
    /** The tanks that it drinks from. */
    protected List<BlockPos> wells = List.of();
    protected int sign;

    protected Etcher(Pylon pylon) {
        super(pylon);
    }

    // What players choose, on both sides

    /** What it shall make, or a list of that. It is only a picture of the item, as with other filters that do not take anything away. */
    public ItemStack filter() {
        return this.filter;
    }

    public void setFilter(ItemStack stack) {
        if (ItemStack.matches(this.filter, stack)) return;
        this.filter = stack.copyWithCount(stack.isEmpty() ? 0 : 1);
        this.rethink();
        this.spread();
        this.pylon().setChanged();
    }

    /** All that the filter asks for. */
    public abstract List<ItemStack> targets();

    /** All ways to make this. */
    public abstract List<Option> options(ItemStack target);

    /** The one that somebody has chosen, or the only one there is. */
    @Nullable
    public Option choice(ItemStack target) {
        List<Option> options = this.options(target);
        if (options.size() == 1) return options.getFirst();
        ResourceLocation chosen = this.choices.get(key(target));
        return options.stream().filter(option -> option.id().equals(chosen)).findFirst().orElse(null);
    }

    public void choose(ItemStack target, ResourceLocation recipe) {
        if (this.options(target).stream().noneMatch(option -> option.id().equals(recipe)) || recipe.equals(this.choices.put(key(target), recipe))) return;
        this.reconsider();
        this.spread();
        this.pylon().setChanged();
    }

    private static ResourceLocation key(ItemStack target) {
        return BuiltInRegistries.ITEM.getKey(target.getItem());
    }

    /** Wants the same as this other one from now on. Returns whether that is news. */
    public boolean adopt(Etcher other) {
        if (ItemStack.matches(this.filter, other.filter) && this.choices.equals(other.choices)) return false;
        this.take(other.filter.copy(), Map.copyOf(other.choices));
        this.spread();
        this.pylon().setChanged();
        return true;
    }

    /** What players have chosen. */
    public CompoundTag wishes(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put(FILTER, this.filter.saveOptional(registries));
        CompoundTag choices = new CompoundTag();
        this.choices.forEach((item, recipe) -> choices.putString(item.toString(), recipe.toString()));
        tag.put(CHOICES, choices);
        return tag;
    }

    public void setWishes(CompoundTag tag, HolderLookup.Provider registries) {
        this.take(ItemStack.parseOptional(registries, tag.getCompound(FILTER)), choices(tag));
        this.spread();
        this.pylon().setChanged();
    }

    private static Map<ResourceLocation, ResourceLocation> choices(CompoundTag tag) {
        CompoundTag saved = tag.getCompound(CHOICES);
        Map<ResourceLocation, ResourceLocation> choices = new HashMap<>();
        for (String item : saved.getAllKeys()) {
            ResourceLocation key = ResourceLocation.tryParse(item), recipe = ResourceLocation.tryParse(saved.getString(item));
            if (key != null && recipe != null) choices.put(key, recipe);
        }
        return choices;
    }

    /** Somebody wants something else now. */
    protected abstract void rethink();

    /** Somebody wants the same made in another way. */
    protected abstract void reconsider();

    public void open(ServerPlayer player) {
        BlockPos pos = this.pylon().address();
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new PatternMenu(id, inventory, pos), Component.translatable("the_brine.prism.invar")), buffer -> buffer.writeBlockPos(pos));
    }

    // What there is to say

    /** Only on servers: whether it is making something right now. */
    public boolean isCrafting() {
        return this.ticks >= 0 && !this.product.isEmpty();
    }

    public List<Component> notes() {
        return this.notes;
    }

    protected void setNotes(List<Component> notes) {
        if (notes.equals(this.notes)) return;
        this.notes = List.copyOf(notes);
        this.spread();
    }

    // Looks

    public ItemStack product() {
        return this.product;
    }

    /** On clients: where it etches, and which way is out of the wall there, seen from the corner of the pylon. */
    public Vec3 spot(Level level, float partialTick) {
        return this.shown(level, this.block, this.spot, partialTick);
    }

    public Vec3 out(Level level, float partialTick) {
        return this.shown(level, this.block, this.spot.add(Vec3.atLowerCornerOf(this.face.getNormal())), partialTick).subtract(this.spot(level, partialTick)).normalize();
    }

    /** Which way the pattern is upright on that wall. */
    public Vec3 up(Level level, float partialTick) {
        Direction up = this.face.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
        return this.shown(level, this.block, this.spot.add(Vec3.atLowerCornerOf(up.getNormal())), partialTick).subtract(this.spot(level, partialTick)).normalize();
    }

    private Vec3 shown(Level level, BlockPos block, Vec3 at, float partialTick) {
        return SubLevels.insideShown(level, this.pos(), SubLevels.outsideShown(level, block, at, partialTick), partialTick).subtract(Vec3.atLowerCornerOf(this.pos()));
    }

    /** The middles of the tanks that it drinks from. */
    public List<Vec3> wells(Level level, float partialTick) {
        return this.wells.stream().map(well -> this.shown(level, well, Vec3.atCenterOf(well), partialTick)).toList();
    }

    /** Which of the runes it writes there. */
    public int sign() {
        return this.sign;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.filter);
        buffer.writeMap(this.choices, (to, item) -> to.writeResourceLocation(item), (to, recipe) -> to.writeResourceLocation(recipe));
        buffer.writeCollection(this.notes, (to, note) -> ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buffer, note));
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.product);
        buffer.writeBlockPos(this.block);
        buffer.writeVec3(this.spot);
        buffer.writeEnum(this.face);
        buffer.writeCollection(this.wells, (to, well) -> to.writeBlockPos(well));
        buffer.writeVarInt(this.sign);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        ItemStack filter = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        Map<ResourceLocation, ResourceLocation> choices = buffer.readMap(from -> from.readResourceLocation(), from -> from.readResourceLocation());
        this.take(filter, choices);
        this.notes = buffer.readList(from -> ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buffer));
        this.product = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        this.block = buffer.readBlockPos();
        this.spot = buffer.readVec3();
        this.face = buffer.readEnum(Direction.class);
        this.wells = buffer.readList(from -> from.readBlockPos());
        this.sign = buffer.readVarInt();
    }

    private void take(ItemStack filter, Map<ResourceLocation, ResourceLocation> choices) {
        this.choices.clear();
        this.choices.putAll(choices);
        this.reconsider();
        if (ItemStack.matches(this.filter, filter)) return;
        this.filter = filter;
        this.rethink();
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks += this.pace();
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-3, -3, -3, 4, 4 + RANGE * this.might(), 4));
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        tag.merge(this.wishes(registries));
    }

    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveShown(tag, registries);
        ListTag notes = new ListTag();
        for (Component note : this.notes) notes.add(StringTag.valueOf(Component.Serializer.toJson(note, registries)));
        tag.put(NOTES, notes);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.take(ItemStack.parseOptional(registries, tag.getCompound(FILTER)), choices(tag));
        if (!tag.contains(NOTES)) return;
        List<Component> notes = new ArrayList<>();
        for (Tag note : tag.getList(NOTES, Tag.TAG_STRING)) notes.add(Component.Serializer.fromJson(note.getAsString(), registries));
        this.notes = notes;
    }
}
