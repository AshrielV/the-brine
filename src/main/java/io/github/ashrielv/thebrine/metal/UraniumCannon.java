package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

/** Gathers strength for as long as there is no signal, and puts all of that into a single beam once there is one. If it is fueled, that is worth twice as much, and tears a hole into the ground. A signal that stays only makes it radiate. */
public final class UraniumCannon extends PrismPower {
    private static final String CHARGE = "Charge";
    /** Ticks until it cannot get any stronger, and how many it needs at least. */
    public static final int FULL = 200, LEAST = 10;
    public static final double RANGE = 64, FUELED_RANGE = 128;
    /** How much damage it does for each second that it had, while the radius of that is one block. */
    private static final float DAMAGE = 3;
    /** How strong the explosion is without any charge, and how much stronger with each block of the radius. */
    private static final float BLAST = 2, MORE = 0.4F;
    /** How far away one can be blinded, and what one has to see of it, as a cosine: half of a field of view. */
    private static final double SEEN = 144, VIEW = 0.6;
    /** How far it radiates, and how often. */
    private static final double RADIATES = 8;
    private static final int PULSE = 20;

    /** All of the light is drawn in for a moment before it goes off, in ticks. */
    private static final int BLINK = 3;

    /** How many of those who die at once can be heard. */
    private static final int LOUD = 4;

    /** Who is about to burn up in a beam, with everything they have. Only on the server. */
    private static LivingEntity ashes;

    private int charge, shots;
    /** Ticks until the shot, or 0 if there is none to come, and the charge that goes into it. */
    private int blink, spent;
    // Only on clients.
    private int sinceShot = 100;
    private boolean known;
    private final Fade glow = new Fade(0.2F, 0), leak = new Fade(0.05F, 0);

    public UraniumCannon(Pylon pylon) {
        super(pylon);
    }

    public static void listen(IEventBus bus) {
        // Before anybody else adds something to it.
        bus.addListener(EventPriority.HIGHEST, (LivingDropsEvent event) -> {
            if (burnsUp(event.getEntity())) event.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (LivingExperienceDropEvent event) -> {
            if (burnsUp(event.getEntity())) event.setCanceled(true);
        });
    }

    /** Players do not lose everything they carry. */
    private static boolean burnsUp(LivingEntity one) {
        return one == ashes && !(one instanceof Player);
    }

    /** It only gathers strength without a signal. */
    @Override
    public boolean isCharged(boolean boss) {
        return this.charge >= FULL;
    }

    /** Only one that is fueled explodes. */
    @Override
    public boolean digs(ServerLevel level) {
        return this.pylon().isFueled() && EventHooks.canEntityGrief(level, this.self());
    }

    @Override
    public boolean breaks(Level level, BlockPos pos, BlockState state) {
        return super.breaks(level, pos, state) && bursts(state, BLAST + FULL / 10F * MORE);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.2);
        UraniumBlaze self = this.self(level, UraniumBlaze.class, mouth);
        if (self == null) return false;
        if (this.blink > 0 && --this.blink == 0) this.shoot(level, self, mouth, fueled);
        if (this.isSignaled()) {
            if (this.isStruck() && this.charge >= LEAST) {
                this.blink = BLINK;
                this.spent = this.charge;
                Vec3 end = ray(level, mouth, this.aim(level), fueled ? FUELED_RANGE : RANGE, ClipContext.Block.COLLIDER).getLocation();
                playAlong(level, mouth, end, Content.PRISM_FLASH.get(), 2 + this.spent * 4F / FULL);
            }
            // Whatever has not become a shot is gone.
            if (this.charge > 0) this.spread();
            this.charge = 0;
            if (this.ticks < 0) this.spread();
            if (++this.ticks % PULSE == 0) this.radiate(level, fueled);
            return true;
        }
        if (this.ticks >= 0) {
            this.ticks = -1;
            this.spread();
        }
        if (this.charge >= FULL) return true;
        if (this.charge++ % 40 == 0 || this.charge == FULL) this.spread();
        return true;
    }

    private void shoot(ServerLevel level, UraniumBlaze self, Vec3 mouth, boolean fueled) {
        Vec3 aim = this.aim(level);
        double range = fueled ? FUELED_RANGE : RANGE;
        HitResult hit = ray(level, mouth, aim, range, ClipContext.Block.COLLIDER);
        Vec3 end = hit.getLocation();
        EntityHitResult first = ProjectileUtil.getEntityHitResult(level, self, mouth, end, new AABB(mouth, end).inflate(1), one -> one instanceof LivingEntity living && this.isVictim(self, living), 0.3F);
        if (first != null) end = first.getLocation();
        float seconds = this.spent / 20F * (fueled ? 2 : 1), share = this.spent / (float) FULL;
        // First the hole, so that the stains lie in it.
        if (fueled) this.explode(level, self, end.subtract(aim.scale(0.5)), BLAST + seconds * MORE);
        int dead = 0;
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(end, end).inflate(seconds + 0.5), one -> this.isVictim(self, one))) {
            // Whoever is hit by the beam itself is close enough, no matter how small that is.
            if (one.getBoundingBox().distanceToSqr(end) > seconds * seconds && (first == null || first.getEntity() != one)) continue;
            if (this.burn(level, self, one, seconds * DAMAGE)) Stain.vaporize(level, one, dead++ < LOUD);
            else Radiation.contaminate(level, one, fueled ? 2 : 1, 600, 1);
        }
        this.dazzle(level, end, seconds, share);
        Flourish.show(level, Metal.URANIUM, mouth, end, Math.max(seconds, 0.5F), 34);
        this.shots++;
        this.spread();
    }

    /** Returns whether they have died of it. */
    private boolean burn(ServerLevel level, UraniumBlaze self, LivingEntity one, float damage) {
        ashes = one;
        try {
            return one.hurt(level.damageSources().source(Content.GAMMA, self), damage) && one.isDeadOrDying();
        } finally {
            ashes = null;
        }
    }

    private boolean isVictim(UraniumBlaze self, LivingEntity one) {
        return one != self && !Radiation.isOutOfReach(one) && !Bond.protects(self, one);
    }

    /** Nothing drops, neither the blocks nor what is in them. */
    private void explode(ServerLevel level, UraniumBlaze self, Vec3 at, float power) {
        if (!EventHooks.canEntityGrief(level, self)) return;
        Explosion explosion = new Explosion(level, self, null, new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return false;
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return 0;
            }
        }, at.x, at.y, at.z, power, false, Explosion.BlockInteraction.DESTROY, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, Holder.direct(Content.URANIUM_BLAST.get()));
        // Whoever has something against it, such as a wall of force, has had a say in it then.
        explosion.explode();
        for (BlockPos pos : explosion.getToBlow()) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            Clearable.tryClear(level.getBlockEntity(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Whoever looks there sees nothing for a while, no matter whose friend they are. Only dark glasses help. */
    private void dazzle(ServerLevel level, Vec3 at, float radius, float share) {
        for (ServerPlayer player : level.players()) {
            Vec3 eyes = player.getEyePosition(), way = at.subtract(eyes);
            double far = way.length();
            if (player.isSpectator() || Dazzled.isShaded(player) || far > SEEN || far > radius && way.normalize().dot(player.getLookAngle()) < VIEW) continue;
            // The ball is as large as that, so what is in front of its middle need not hide it.
            Vec3 near = at.subtract(way.scale(Math.min(radius * 0.8 / Math.max(far, 0.01), 1)));
            if (level.clip(new ClipContext(eyes, near, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            float strength = (float) ((0.35 + 0.65 * share) * (1 - 0.6 * far / SEEN));
            Dazzled.dazzle(player, (int) (RunePower.DAZZLED * strength));
            player.connection.send(new ClientboundSoundEntityPacket(Content.URANIUM_WHINE, SoundSource.PLAYERS, player, strength, 1, level.random.nextLong()));
        }
    }

    private void radiate(ServerLevel level, boolean fueled) {
        Vec3 core = this.outside(level, this.place(CHAMBER));
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(core, core).inflate(RADIATES))) {
            if (victim.getBoundingBox().distanceToSqr(core) <= RADIATES * RADIATES) Radiation.contaminate(level, victim, fueled ? 3 : 2, 1200, 1, 1);
        }
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.charge > 0) this.spread();
        this.charge = this.blink = 0;
        return super.pause(level, free);
    }

    // Looks

    /** It takes as long as that until it is ready. */
    @Override
    protected Hum hum(Level level, boolean fueled) {
        if (this.ticks >= 0 || this.charge <= 0 || this.charge >= FULL) return null;
        Vec3 core = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(CHAMBER)));
        return new Hum(Content.PRISM_GEIGER.get(), 1, this.charge, core, core);
    }

    /** From 0 to 1. */
    public float glow(float partialTick) {
        return this.glow.get(partialTick);
    }

    /** From 0 to 1, how much it radiates. */
    public float leak(float partialTick) {
        return this.leak.get(partialTick);
    }

    public float sinceShot(float partialTick) {
        return this.sinceShot + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeVarInt(this.charge);
        buffer.writeVarInt(this.shots);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.charge = buffer.readVarInt();
        int shots = buffer.readVarInt();
        if (shots > this.shots && this.known) this.sinceShot = 0;
        this.shots = shots;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceShot < 100) this.sinceShot++;
        boolean leaks = this.ticks >= 0;
        if (this.charge > 0 && this.charge < FULL && !leaks) this.charge++;
        this.glow.tick(this.charge / (float) FULL);
        this.leak.tick(leaks ? 1 : 0);
        Level level = this.pylonLevel();
        if (!leaks || level == null || level.random.nextInt(2) == 0) return;
        Vec3 middle = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(CHAMBER)));
        level.addParticle(Glint.glow(Metal.URANIUM, 0.5F), middle.x + level.random.nextGaussian() * 1.6, middle.y + level.random.nextGaussian() * 1.6, middle.z + level.random.nextGaussian() * 1.6, 0, 0.01, 0);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(CHARGE, this.charge);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.charge = tag.getInt(CHARGE);
    }
}
