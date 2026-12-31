package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** A brass blaze in a pylon plays music discs like a jukebox, and whoever listens gets an effect that depends on the disc, see {@link DiscGifts}. */
public final class DiscPlayer extends CagedBlaze implements IItemHandler {
    private static final String DISC = "Disc", DONE = "Done";
    private static final double NEAR = 16, FAR = 32;
    /** For how long each round of its effects lasts, and how much of that has to be over before there is another. Regeneration counts on that being a multiple of 50. */
    private static final int LASTING = 160, LONG_LASTING = 1800, ROUND = 100;
    /** Ticks between two instant effects. */
    private static final int INSTANT = 160;
    /** Ticks between two looks at who is listening. */
    private static final int LOOK = 10;
    /** How far the disc turns in a tick: 33 and a third times in a minute. */
    private static final float TURN = Mth.TWO_PI / 36;
    /** Where the disc lies while it plays, if the pylon stands on the ground, in pixels, and while the cage is shut. */
    public static final float HIGH = 21, LOW = 16.6F;

    private ItemStack disc = ItemStack.EMPTY;
    /** Whether it keeps on playing after the disc has come to its end. */
    private boolean endless = true;
    /** Whether the disc has come to its end, and it does not play it again. */
    private boolean done;
    /** What it plays right now. */
    @Nullable
    private Holder<JukeboxSong> song;
    private int instant;
    // Only on clients.
    private int length;
    private final Fade raised = new Fade(0.09F, 0), held = new Fade(0.09F, 0), needle = new Fade(0.08F, 0);
    private float spin, spinO, pace;

    public DiscPlayer(Pylon pylon) {
        super(pylon);
    }

    /** For hoppers and the like. */
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Content.PYLON_ENTITY.get(), (entity, side) -> entity instanceof Pylon.Holder holder && holder.pylon().job() instanceof DiscPlayer player ? player : null);
    }

    public void setEndless(boolean endless) {
        this.endless = endless;
    }

    // The disc

    public ItemStack disc() {
        return this.disc;
    }

    private static boolean isDisc(ItemStack stack) {
        return stack.has(DataComponents.JUKEBOX_PLAYABLE);
    }

    private void put(ItemStack disc) {
        this.disc = disc;
        this.done = false;
        if (this.pylonLevel() instanceof ServerLevel level) {
            this.silence(level);
            level.gameEvent(GameEvent.BLOCK_CHANGE, this.pos(), GameEvent.Context.of(level.getBlockState(this.pos())));
        }
        this.pylon().setChanged();
        this.spread();
    }

    /** Discs go in and out by hand. */
    @Override
    public boolean use(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean takes = held.isEmpty() && hand == InteractionHand.MAIN_HAND && !player.isSecondaryUseActive() && !this.disc.isEmpty();
        if (!takes && !isDisc(held)) return false;
        if (!(player.level() instanceof ServerLevel level)) return true;
        ItemStack before = this.disc, next = takes ? ItemStack.EMPTY : held.consumeAndReturn(1, player);
        this.put(next);
        if (takes) player.setItemInHand(hand, before);
        else {
            if (!before.isEmpty()) player.getInventory().placeItemBackInInventory(before);
            player.awardStat(Stats.PLAY_RECORD);
            Component gift = this.gift(this.pylon().isFueled());
            if (gift != null) player.displayClientMessage(gift, true);
        }
        play(level, this.outside(level, this.place(new Vec3(0.5, 1.1, 0.5))), takes ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM, 0.8F, 0.8F);
        return true;
    }

    /** What the disc does for those who listen, or null. */
    @Nullable
    private Component gift(boolean fueled) {
        Holder<MobEffect> effect = DiscGifts.of(this.disc);
        if (effect == null) return null;
        Component name = effect.value().getDisplayName();
        return Component.translatable("the_brine.pylon.disc", this.disc.getHoverName(), fueled ? Component.translatable("potion.withAmplifier", name, Component.translatable("potion.potency.1")) : name);
    }

    // For machines

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return this.disc;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!this.disc.isEmpty() || !isDisc(stack)) return stack;
        if (!simulate) this.put(stack.copyWithCount(1));
        return stack.copyWithCount(stack.getCount() - 1);
    }

    /** As with a jukebox, they have to wait until it has come to its end. */
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount < 1 || this.song != null) return ItemStack.EMPTY;
        ItemStack disc = this.disc.copy();
        if (!simulate && !disc.isEmpty()) this.put(ItemStack.EMPTY);
        return disc;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return isDisc(stack);
    }

    // Playing

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (this.song == null) {
            if (this.disc.isEmpty() || this.done && !this.endless) return false;
            this.start(level);
            if (this.song == null) return false;
        } else if (this.song.value().hasFinished(this.ticks)) {
            this.silence(level);
            this.done = true;
            this.pylon().setChanged();
            return this.endless;
        }
        if (this.ticks % 20 == 0) level.gameEvent(GameEvent.JUKEBOX_PLAY, this.pos(), GameEvent.Context.of(level.getBlockState(this.pos())));
        this.ticks++;
        this.cheer(level, fueled);
        return true;
    }

    private void start(ServerLevel level) {
        this.song = JukeboxSong.fromStack(level.registryAccess(), this.disc).orElse(null);
        if (this.song == null) return;
        this.ticks = 0;
        level.levelEvent(null, LevelEvent.SOUND_PLAY_JUKEBOX_SONG, this.pos(), level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).getId(this.song.value()));
        this.spread();
    }

    private void silence(ServerLevel level) {
        if (this.song == null) return;
        this.song = null;
        this.ticks = -1;
        level.gameEvent(GameEvent.JUKEBOX_STOP_PLAY, this.pos(), GameEvent.Context.of(level.getBlockState(this.pos())));
        level.levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, this.pos(), 0);
        this.spread();
    }

    /** All players, and those skeleton blazes that some bronze one has raised for whoever has put this here. */
    private boolean isListener(LivingEntity one) {
        if (one instanceof Player) return !one.isSpectator();
        Bond bond = one instanceof BoneBlaze ? Bond.of(one) : null;
        return bond != null && bond.owner().equals(this.pylon().placer());
    }

    /** Everybody who listens gets what the disc has to give. */
    private void cheer(ServerLevel level, boolean fueled) {
        Holder<MobEffect> effect = DiscGifts.of(this.disc);
        if (this.instant > 0) this.instant--;
        if (effect == null) return;
        boolean now = effect.value().isInstantenous();
        if (now ? this.instant > 0 : this.ticks % LOOK != 0) return;
        double range = fueled ? FAR : NEAR;
        int strength = fueled ? 1 : 0, lasting = fueled ? LONG_LASTING : LASTING;
        Vec3 here = this.outside(level, this.place(new Vec3(0.5, 0.5, 0.5)));
        for (LivingEntity listener : level.getEntitiesOfClass(LivingEntity.class, new AABB(here, here).inflate(range), one -> one.isAlive() && this.isListener(one) && one.getBoundingBox().getCenter().closerThan(here, range))) {
            if (now) {
                effect.value().applyInstantenousEffect(null, null, listener, strength, 1);
                this.instant = INSTANT;
                continue;
            }
            MobEffectInstance has = listener.getEffect(effect);
            boolean same = has != null && has.getAmplifier() == strength;
            if (has != null && (has.getAmplifier() > strength || same && (has.isInfiniteDuration() || has.getDuration() > lasting - ROUND))) continue;
            listener.addEffect(new MobEffectInstance(effect, same ? has.getDuration() + (lasting - has.getDuration()) / ROUND * ROUND : lasting, strength, true, false, true));
        }
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.silence(level);
        // The next signal starts it again.
        this.done = false;
        return false;
    }

    @Override
    public void end(ServerLevel level) {
        this.silence(level);
        if (this.disc.isEmpty()) return;
        Vec3 at = this.outside(level, this.place(new Vec3(0.5, 1.1, 0.5)));
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, this.disc);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        this.disc = ItemStack.EMPTY;
    }

    @Override
    public void forgetLoads() {
        if (this.pylonLevel() instanceof ServerLevel level) this.silence(level);
        this.disc = ItemStack.EMPTY;
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.disc.isEmpty()) tag.put(DISC, this.disc.save(registries));
        if (this.done) tag.putBoolean(DONE, true);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.disc = ItemStack.parseOptional(registries, tag.getCompound(DISC));
        this.done = tag.getBoolean(DONE);
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.disc);
        buffer.writeVarInt(this.song == null ? 0 : this.song.value().lengthInTicks());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.disc = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        int length = buffer.readVarInt();
        if (length > 0) this.length = length;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        boolean plays = this.ticks >= 0;
        this.raised.tick(this.pylon().isOpen() ? 1 : 0);
        this.held.tick(plays && this.pylon().isOpen() ? 1 : 0);
        this.needle.tick(plays && this.held.get(1) >= 1 ? 1 : 0);
        this.pace = Mth.approach(this.pace, plays ? 1 : 0, 0.05F);
        this.spinO = this.spin;
        this.spin += this.pace * TURN;
        if (this.spin > Mth.TWO_PI) {
            this.spin -= Mth.TWO_PI;
            this.spinO -= Mth.TWO_PI;
        }
        if (!plays) return;
        this.ticks++;
        Level level = this.pylonLevel();
        if (level == null || level.random.nextInt(fueled ? 6 : 11) != 0) return;
        double around = level.random.nextDouble() * Mth.TWO_PI, out = 0.15 + level.random.nextDouble() * 0.4;
        Vec3 at = Vec3.atLowerCornerOf(this.pos()).add(this.place(new Vec3(0.5 + Math.cos(around) * out, HIGH / 16 + 0.2, 0.5 + Math.sin(around) * out)));
        level.addParticle(ParticleTypes.NOTE, at.x, at.y, at.z, level.random.nextInt(25) / 24.0, 0, 0);
    }

    /** How far up the disc is, from 0 to 1. */
    public float raised(float partialTick) {
        return this.raised.get(partialTick);
    }

    /** How far its rods are on their way to the disc, from 0 to 1. While nothing plays they have nothing to do with it. */
    public float held(float partialTick) {
        return this.held.get(partialTick);
    }

    /** How far the needle is on its way from its rest to the disc, from 0 to 1. */
    public float needle(float partialTick) {
        return this.needle.get(partialTick);
    }

    /** The angle of the disc. */
    public float spin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    /** How much of the song is over, from 0 to 1. */
    public float progress(float partialTick) {
        float at = this.ticks < 0 ? this.stopped() : this.ticks + partialTick;
        return this.length <= 0 ? 0 : Mth.clamp(at / this.length, 0, 1);
    }

    @Override
    public Component caption() {
        return this.disc.isEmpty() ? null : this.gift(this.pylon().isFueled());
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-0.4, 0, -0.4, 1.4, 2, 1.4));
    }
}
