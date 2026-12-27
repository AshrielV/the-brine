package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.Holder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A mote of light that floats up, picks out a friend and swoops down on them with a gift. */
public class Mote extends Projectile {
    public enum Gift {
        STRENGTH(MobEffects.DAMAGE_BOOST, 200, 0, 0xFF7A2A, 0xFFE28A),
        REGENERATION(MobEffects.REGENERATION, 120, 1, 0xFF9FB4, 0xFFF1C4),
        RESISTANCE(MobEffects.DAMAGE_RESISTANCE, 200, 0, 0xF2CE4A, 0xFFFFF0),
        /** Heals the undead. */
        HARM(MobEffects.HARM, 1, 0, 0x9A5BD0, 0xFFE28A);

        private final Holder<MobEffect> effect;
        private final int duration, amplifier;
        public final int color, core;

        Gift(Holder<MobEffect> effect, int duration, int amplifier, int color, int core) {
            this.effect = effect;
            this.duration = duration;
            this.amplifier = amplifier;
            this.color = color;
            this.core = core;
        }
    }

    private static final EntityDataAccessor<Integer> GIFT = SynchedEntityData.defineId(Mote.class, EntityDataSerializers.INT);
    /** Ticks for which it only rises. */
    private static final int RISE = 8;
    private static final int LIFE = 100;

    @Nullable
    private LivingEntity friend;

    public Mote(EntityType<? extends Mote> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Its gift lasts only for this part of the time. */
    private float strength = 1;

    Mote(Mob owner, Vec3 from, LivingEntity friend, Gift gift, float strength) {
        this(owner, from, friend, gift);
        this.strength = strength;
    }

    Mote(Entity owner, Vec3 from, LivingEntity friend, Gift gift) {
        this(Content.MOTE.get(), owner.level());
        this.setOwner(owner);
        this.setPos(from);
        this.friend = friend;
        this.entityData.set(GIFT, gift.ordinal());
        Vec3 side = friend.position().subtract(from).multiply(1, 0, 1).normalize().yRot(owner.getRandom().nextBoolean() ? 1.2F : -1.2F);
        this.setDeltaMovement(side.x * 0.16, 0.24, side.z * 0.16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(GIFT, 0);
    }

    public Gift gift() {
        return Gift.values()[this.entityData.get(GIFT)];
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.friend == null || !this.friend.isAlive() || this.friend.level() != level || this.tickCount > LIFE) {
                this.discard();
                return;
            }
            Vec3 way = Combat.center(this.friend).subtract(this.position());
            double speed = 0.2 + Math.min(this.tickCount * 0.02, 0.6);
            if (this.tickCount > RISE && way.length() < speed + 0.5) {
                this.arrive(level, this.friend);
                return;
            }
            Vec3 movement = this.getDeltaMovement();
            this.setDeltaMovement(this.tickCount <= RISE ? movement.scale(0.9)
                    : movement.lerp(way.normalize().scale(speed), Math.min(0.08 + (this.tickCount - RISE) * 0.02, 0.8)));
            this.hasImpulse = true;
        } else {
            Gift gift = this.gift();
            this.level().addParticle(Glint.glow(gift.color, gift.core, 0.7F), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.005, 0);
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    private void arrive(ServerLevel level, LivingEntity friend) {
        Gift gift = this.gift();
        if (gift.effect.value().isInstantenous()) gift.effect.value().applyInstantenousEffect(this, this.getOwner(), friend, gift.amplifier, this.strength);
        else friend.addEffect(new MobEffectInstance(gift.effect, (int) (gift.duration * this.strength), gift.amplifier), this.getOwner());
        Surge.give(friend, Surge.BLESSED);
        // A ring of light that runs up the body.
        int count = 24;
        double radius = friend.getBbWidth() * 0.8 + 0.1;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 4 / count;
            level.sendParticles(Glint.glow(gift.color, gift.core, 0.9F), friend.getX() + Math.cos(angle) * radius, friend.getY(i / (double) count),
                    friend.getZ() + Math.sin(angle) * radius, 0, 0, 1, 0, 0.05);
        }
        friend.playSound(Content.GOLD_BLESS.get(), 0.9F, 1);
        this.discard();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
