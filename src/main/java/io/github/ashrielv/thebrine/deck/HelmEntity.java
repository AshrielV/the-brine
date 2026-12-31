package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.kindle.Kindling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** What a helm does: it knows who steers, and all tethers that are linked to it ask for that. Without tethers it only looks nice, and rises for whoever comes close. */
public class HelmEntity extends CageEntity {
    /** How far away from it somebody can be who steers, and how close they have to come for one that does that by itself, in blocks. */
    public static final double ARM = 8, NEAR = 4;
    /** So long a click lasts at least, and so long it remembers a tether that has asked, in ticks. */
    private static final int CLICK = 2, CREW = 20;
    /** So long the cage takes to get up there, in ticks. */
    private static final float RISE = 9;
    private static final String ID = "Id", PILOT = "Pilot", SHY = "Shy";
    private static final Map<Level, Map<UUID, HelmEntity>> ALL = new WeakHashMap<>();
    /** Only for clients: what each of them has steered last. */
    private static final Map<UUID, WeakReference<HelmEntity>> PILOTS = new HashMap<>();

    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID pilot;
    /** Whether it does not rise by itself. */
    private boolean shy;
    private boolean trigger;
    private int pulse;
    private long asked = Long.MIN_VALUE / 2;
    // Only on clients.
    private float rise, riseO, yaw, yawO, pitch, pitchO;
    private boolean seen;

    public HelmEntity(BlockPos pos, BlockState state) {
        super(Content.HELM_ENTITY.get(), pos, state);
    }

    // Finding it

    public UUID id() {
        return this.id;
    }

    @Nullable
    public static HelmEntity find(ServerLevel level, UUID id) {
        HelmEntity helm = ALL.getOrDefault(level, Map.of()).get(id);
        return helm == null || helm.isRemoved() || helm.level != level ? null : helm;
    }

    private void register(ServerLevel level) {
        Map<UUID, HelmEntity> all = ALL.computeIfAbsent(level, one -> new HashMap<>());
        HelmEntity other = all.get(this.id);
        if (other == this) return;
        // Somebody has made a copy of it, and the links belong to the other one.
        if (other != null && !other.isRemoved() && level.getBlockEntity(other.worldPosition) == other) {
            this.id = UUID.randomUUID();
            this.setChanged();
        }
        all.put(this.id, this);
    }

    /** On clients: the one that this player steers, or null. */
    @Nullable
    public static HelmEntity steeredBy(Player player) {
        WeakReference<HelmEntity> last = PILOTS.get(player.getUUID());
        HelmEntity helm = last == null ? null : last.get();
        return helm == null || helm.isRemoved() || helm.level != player.level() || !player.getUUID().equals(helm.pilot) ? null : helm;
    }

    // Steering

    void click(ServerPlayer player) {
        if (this.captive.isEmpty()) {
            player.displayClientMessage(Component.translatable("the_brine.helm.empty").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!Tethers.isLoaded()) {
            this.shy = !this.shy;
            this.play(level, SoundEvents.LEVER_CLICK, 0.6F, this.shy ? 0.9F : 1.2F);
            player.displayClientMessage(Component.translatable(this.shy ? "the_brine.helm.stays" : "the_brine.helm.rises"), true);
            this.setChanged();
            return;
        }
        if (player.getUUID().equals(this.pilot)) {
            this.dismiss();
            return;
        }
        String why = FlickeringHelm.isCovered(level, this.worldPosition, this.getBlockState()) ? "the_brine.helm.covered" : this.pilot(level) != null ? "the_brine.helm.taken" : null;
        if (why != null) {
            player.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        this.pilot = player.getUUID();
        this.trigger = false;
        this.pulse = 0;
        boolean alone = level.getGameTime() - this.asked > CREW;
        player.displayClientMessage(alone ? Component.translatable("the_brine.helm.alone").withStyle(ChatFormatting.GOLD) : Component.translatable("the_brine.tether.steering"), true);
        this.sync();
    }

    private void dismiss() {
        if (this.pilot == null) return;
        this.pilot = null;
        this.trigger = false;
        this.pulse = 0;
        this.sync();
    }

    /** Whoever steers, or null as soon as they are gone, or too far away, or sneak. */
    @Nullable
    public ServerPlayer pilot(ServerLevel level) {
        if (this.pilot == null || this.captive.isEmpty() || !(level.getPlayerByUUID(this.pilot) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || player.isShiftKeyDown()) return null;
        return player.getEyePosition().distanceTo(this.middle(level)) > ARM ? null : player;
    }

    /** A tether that is linked to it wants to know who steers. */
    @Nullable
    public ServerPlayer ask(ServerLevel level) {
        this.asked = level.getGameTime();
        return this.pilot(level);
    }

    /** Whether they want to set off whatever they aim with. */
    public boolean fires() {
        return this.trigger || this.pulse > 0;
    }

    public void setTrigger(Player player, boolean down) {
        if (!player.getUUID().equals(this.pilot)) return;
        if (down && !this.trigger) this.pulse = CLICK;
        this.trigger = down;
    }

    private Vec3 middle(Level level) {
        return SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
    }

    // Every tick

    @Override
    public void tick() {
        if (this.level instanceof ServerLevel server) this.work(server);
        else if (this.level != null) this.watch(this.level);
    }

    private void work(ServerLevel level) {
        this.register(level);
        boolean free = !this.captive.isEmpty() && !FlickeringHelm.isCovered(level, this.worldPosition, this.getBlockState());
        if (this.pilot != null && (!free || this.pilot(level) == null)) this.dismiss();
        if (this.pulse > 0) this.pulse--;
        Vec3 middle = this.middle(level);
        boolean up = free && (this.pilot != null || !Tethers.isLoaded() && !this.shy && level.hasNearbyAlivePlayer(middle.x, middle.y, middle.z, NEAR));
        BlockState state = this.getBlockState();
        if (state.getValue(FlickeringHelm.RAISED) == up) return;
        level.setBlockAndUpdate(this.worldPosition, state.setValue(FlickeringHelm.RAISED, up));
        this.play(level, Content.HELM_RISE.get(), 0.9F, up ? 1 : 0.8F);
    }

    private void play(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // Looks

    private void watch(Level level) {
        if (this.pilot != null) PILOTS.put(this.pilot, new WeakReference<>(this));
        boolean up = this.getBlockState().getValue(FlickeringHelm.RAISED);
        this.riseO = this.rise;
        this.rise = this.seen ? Mth.approach(this.rise, up ? 1 : 0, 1 / RISE) : up ? 1 : 0;
        this.yawO = this.yaw;
        this.pitchO = this.pitch;
        this.seen = true;
        if (this.captive.isEmpty()) return;
        Vec3 middle = this.middle(level);
        Player eyes = this.pilot != null ? level.getPlayerByUUID(this.pilot) : up ? level.getNearestPlayer(middle.x, middle.y, middle.z, ARM, false) : null;
        if (eyes != null) {
            // Where they look, as the helm sees that.
            Vec3 way = CageBlock.mount(this.getBlockState()).wayBack(SubLevels.turnInside(level, this.worldPosition, eyes.getLookAngle()));
            if (way.horizontalDistance() > 0.05) this.yaw += Mth.wrapDegrees((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG) - this.yaw) * 0.5F;
            this.pitch += ((float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG) - this.pitch) * 0.5F;
        } else this.pitch *= 0.8F;
        RandomSource random = level.random;
        if (random.nextInt(up ? 4 : 9) != 0) return;
        Vec3 top = CageBlock.mount(this.getBlockState()).place(new Vec3(0.3 + random.nextDouble() * 0.4, (14 + 16 * this.rise(1)) / 16, 0.3 + random.nextDouble() * 0.4)).add(Vec3.atLowerCornerOf(this.worldPosition));
        level.addParticle(Kindling.spark(), top.x, top.y, top.z, 0, 0.02 + random.nextFloat() * 0.015, 0);
    }

    /** For pictures, where there is nobody who could steer: as if somebody looked there. */
    public void look(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /** How far up the cage is, from 0 to 1. */
    public float rise(float partialTick) {
        return Mth.lerp(partialTick, this.riseO, this.rise);
    }

    public float yaw(float partialTick) {
        return this.yawO + Mth.wrapDegrees(this.yaw - this.yawO) * partialTick;
    }

    public float pitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(ID, this.id);
        tag.putBoolean(SHY, this.shy);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
        this.shy = tag.getBoolean(SHY);
        if (this.level != null && this.level.isClientSide) this.pilot = tag.hasUUID(PILOT) ? tag.getUUID(PILOT) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (this.pilot != null) tag.putUUID(PILOT, this.pilot);
        return tag;
    }
}
