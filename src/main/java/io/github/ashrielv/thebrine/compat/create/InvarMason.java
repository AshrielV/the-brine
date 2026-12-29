package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Mason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** An invar blaze in a pylon, with a schematic: it builds that somewhere, or if it is fueled, keeps the place that it is in as it was. */
public final class InvarMason extends Mason {
    private static final String SCHEMATIC = "Schematic", SKIPS = "SkipMissing", SPARES = "SpareBlockEntities", CANNON = "Cannon", SAVE_POINT = "SavePoint";
    /** The buttons after those for how to replace blocks. */
    static final int SKIP = ReplaceMode.ALL.length, SPARE = SKIP + 1;

    private final WorkingPylon pylon;
    private final Supplies supplies = new Supplies();
    private final Cannon cannon = new Cannon(this);
    private final SavePoint savePoint = new SavePoint(this);
    private ItemStack schematic = ItemStack.EMPTY;
    /** Whether there was one when somebody has put it in or taken it out the last time. What is in a slot may have become less since then. */
    private boolean loaded;
    /** Whether it goes on without what is missing, and whether it leaves chests and the like alone. */
    private boolean skips = true, spares = true;

    InvarMason(WorkingPylon pylon) {
        super(pylon.pylon());
        this.pylon = pylon;
    }

    /** Every item that is about to be in the world. While it takes a block away, it wants to see what drops out of it first. */
    public static void catchDrops(EntityJoinLevelEvent event) {
        SavePoint.catchDrops(event);
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!fueled) this.eject(level);
        this.supplies.look(level, this.pos());
        this.land(level);
        this.hold(level);
        if (this.schematic.isEmpty()) {
            this.guard(false);
            this.showRunes(List.of());
            this.say(Status.EMPTY);
        } else if (fueled) {
            this.cannon.rest();
            this.savePoint.work(level, this.supplies);
        } else {
            this.savePoint.rest();
            this.cannon.work(level, this.supplies);
        }
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.eject(level);
        // Most of them do nothing at all for most of the time.
        if (this.flights().isEmpty() && this.captive() == null && this.runes().isEmpty() && this.ticks < 0) {
            this.guard(false);
            // To build something it has to know where. To keep something as it is, it does not.
            this.say(this.schematic.isEmpty() ? Status.EMPTY : this.pylon.fuel().isEmpty() && !Cannon.isPlaced(this.schematic) ? Status.NOT_PLACED : Status.IDLE);
            return false;
        }
        this.supplies.look(level, this.pos());
        this.land(level);
        boolean busy = this.hold(level);
        busy |= this.savePoint.rest();
        return this.cannon.rest() | busy;
    }

    /**
     * As soon as it cannot watch over its place any more, it forgets all about it, and the schematic pops out. Otherwise somebody could take the place apart in the meantime,
     * and it would know nothing of that. While it only builds, it keeps the schematic.
     */
    private void eject(ServerLevel level) {
        if (!this.savePoint.hasPlan()) return;
        ItemStack stack = this.schematic;
        this.setSchematic(ItemStack.EMPTY);
        this.giveBack(level, null, stack);
        this.sound(level, this.heart(level), SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1, 1);
    }

    private void land(ServerLevel level) {
        List<Flight> landed = this.fly();
        if (landed.isEmpty()) return;
        this.savePoint.land(level, landed);
        this.cannon.land(level, landed);
    }

    @Override
    public void end(ServerLevel level) {
        this.supplies.look(level, this.pos());
        this.cannon.finish(level);
        this.savePoint.refundAll(level, this.supplies);
        this.giveBack(level, null, this.schematic);
        this.forgetLoads();
    }

    @Override
    public void forgetLoads() {
        this.guard(false);
        this.letGo();
        this.stopPouring();
        this.forgetFlights();
        this.showRunes(List.of());
        this.cannon.forget();
        this.savePoint.forget();
        this.schematic = ItemStack.EMPTY;
        this.loaded = false;
    }

    /** Into a container next to it, or if there is no room, out of its cage. */
    void giveBack(ServerLevel level, @Nullable Supplies supplies, ItemStack stack) {
        ItemStack left = supplies == null ? stack : supplies.put(stack);
        if (left.isEmpty()) return;
        Vec3 at = this.outside(level, this.place(new Vec3(0.5, 0.6, 0.5)));
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, left);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // For those who do the work

    BlockPos home() {
        return this.pos();
    }

    @Nullable
    Level level() {
        return this.pylonLevel();
    }

    @Nullable
    UUID owner() {
        return this.placer();
    }

    Supplies supplies() {
        return this.supplies;
    }

    /** Where the blaze needs some room, or it would have to stop at once. */
    boolean isOwnPlace(BlockPos pos) {
        return pos.equals(this.pos()) || pos.equals(this.pos().relative(this.mount().top())) || this.supplies.contains(pos);
    }

    ReplaceMode mode() {
        return this.pylon.setting(ReplaceMode.class);
    }

    boolean skips() {
        return this.skips;
    }

    boolean spares() {
        return this.spares;
    }

    void changed() {
        this.pylon.setChanged();
    }

    void guard(boolean guarding) {
        this.setGuarding(guarding);
    }

    Flight send(ServerLevel level, BlockPos from, BlockPos to, BlockState state, ItemStack stack, int length) {
        return this.launch(level, from, to, state, stack, length);
    }

    void showRunes(List<Rune> runes) {
        this.setRunes(runes);
    }

    void lose(BlockPos pos) {
        this.mourn(pos);
    }

    void pour(BlockPos well, List<BlockPos> pools, int sign) {
        this.beginPouring(well, pools, sign);
    }

    /** Ticks since it has begun to pour, or -1. */
    int poured() {
        return this.ticks;
    }

    void countPouring() {
        this.ticks++;
    }

    void endPouring() {
        this.stopPouring();
    }

    void tell(Status status) {
        this.say(status);
    }

    void tell(Status status, ItemStack wanted, int count) {
        this.say(status, wanted, FluidStack.EMPTY, count);
    }

    void tell(Status status, FluidStack thirst) {
        this.say(status, ItemStack.EMPTY, thirst, 0);
    }

    Vec3 middle(ServerLevel level, BlockPos pos) {
        return SubLevels.outside(level, pos, Vec3.atCenterOf(pos));
    }

    Vec3 heart(ServerLevel level) {
        return this.outside(level, this.place(new Vec3(0.5, 0.8, 0.5)));
    }

    double away(ServerLevel level, BlockPos pos) {
        return distance(level, this.pos(), pos);
    }

    void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        play(level, at, sound, volume, pitch);
    }

    // Breakage

    @Override
    protected boolean absorb(ServerLevel level, BlockPos pos, BlockState state) {
        return this.savePoint.absorb(level, pos, state);
    }

    @Override
    protected boolean recover(ServerLevel level, BlockPos pos, BlockState state) {
        return this.savePoint.recover(level, pos, state);
    }

    @Override
    protected boolean claims(ServerLevel level, BlockPos pos) {
        return this.savePoint.claims(level, pos);
    }

    // The panel

    @Override
    public boolean isSchematic(ItemStack stack) {
        return stack.getItem() instanceof SchematicItem;
    }

    @Override
    public ItemStack schematic() {
        return this.schematic;
    }

    @Override
    public void setSchematic(ItemStack stack) {
        if (!(this.level() instanceof ServerLevel level) || (stack.isEmpty() ? !this.loaded : ItemStack.matches(stack, this.schematic))) return;
        this.loaded = !stack.isEmpty();
        this.supplies.look(level, this.pos());
        this.cannon.finish(level);
        this.savePoint.refundAll(level, this.supplies);
        this.stopPouring();
        this.forgetFlights();
        this.schematic = stack;
        this.spread();
        this.changed();
    }

    @Override
    public void choose(int button) {
        if (button == SKIP) this.skips = !this.skips;
        else if (button == SPARE) this.spares = !this.spares;
        else if (button >= 0 && button < ReplaceMode.ALL.length && this.pylon.getBehaviour(ScrollValueBehaviour.TYPE) instanceof ScrollValueBehaviour panel) panel.setValue(button);
        this.cannon.reconsider();
        this.spread();
        this.changed();
    }

    @Override
    public boolean isChosen(int button) {
        return button == SKIP ? this.skips : button == SPARE ? this.spares : button == this.mode().ordinal();
    }

    // Saving

    /** Create turns and moves it, and with it the place that it watches over. */
    void transform(StructureTransform transform) {
        this.savePoint.transform(transform);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(SCHEMATIC, this.schematic.saveOptional(registries));
        tag.putBoolean(SKIPS, this.skips);
        tag.putBoolean(SPARES, this.spares);
        CompoundTag cannon = new CompoundTag(), savePoint = new CompoundTag();
        this.cannon.save(cannon, registries);
        this.savePoint.save(savePoint, registries);
        tag.put(CANNON, cannon);
        tag.put(SAVE_POINT, savePoint);
    }

    /** That would be far too much for clients, which hear about all that matters anyway. */
    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(SCHEMATIC)) return;
        this.schematic = ItemStack.parseOptional(registries, tag.getCompound(SCHEMATIC));
        this.loaded = !this.schematic.isEmpty();
        this.skips = tag.getBoolean(SKIPS);
        this.spares = tag.getBoolean(SPARES);
        this.cannon.load(tag.getCompound(CANNON), registries);
        this.savePoint.load(tag.getCompound(SAVE_POINT), registries);
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        super.write(buffer);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.schematic);
        buffer.writeBoolean(this.skips);
        buffer.writeBoolean(this.spares);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        super.read(buffer);
        this.schematic = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        this.skips = buffer.readBoolean();
        this.spares = buffer.readBoolean();
    }
}
