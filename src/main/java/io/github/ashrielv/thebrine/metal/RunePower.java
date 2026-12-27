package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What a sign of an invar Flicker does to somebody who touches it, after one of another metal has put some of its power into it. It never does
 * anything to the friends of the one that has carved it, and it does not change any blocks.
 */
final class RunePower {
    /** What a spike of silver takes away, as a part of all that somebody has. */
    static final float SPIKED = 0.2F;
    /** How long somebody is blind from the flash, as heavy as lead, and in a cage. */
    static final int DAZZLED = 110, HEAVY = 100, CAGED = 110;
    /** How fast copper sends somebody up. That is about nine blocks. */
    private static final double LAUNCH = 1.35;
    private static final float CAGE = 14;
    private static final double BLAST = 3.2, FLASH = 10, SHRIEK = 11, SHRILL = 9, BELL = 28, GIFTS = 12, LEAP = 6, PULL = 7;
    private static final int WHIRL = 38, MAGNET = 70, RAY = 26, NOTES = 9, STRIKES = 5, ANSWERS = 8;
    private static final ResourceLocation WEIGHT = TheBrine.id("rune_of_lead");

    private final RuneBurst rune;
    private final ServerLevel level;
    private final Metal metal;
    @Nullable
    private final LivingEntity victim;
    private final RandomSource random;
    /** Where it breaks loose, and the ground under the victim. */
    private final Vec3 at, ground;
    /** Those whom something happens to for a while. */
    private final List<LivingEntity> others = new ArrayList<>();
    private int ticks;

    RunePower(RuneBurst rune, ServerLevel level, Metal metal, @Nullable LivingEntity victim) {
        this.rune = rune;
        this.level = level;
        this.metal = metal;
        this.victim = victim != null && victim.isAlive() && victim.level() == level && victim.distanceToSqr(rune) < 16 * 16 ? victim : null;
        this.random = level.random;
        this.at = rune.position().add(Vec3.atLowerCornerOf(rune.face().getNormal()).scale(0.3));
        this.ground = this.victim == null ? rune.position() : below(this.victim);
    }

    /** Things that come out of the ground do that right under somebody, if they are not too high up for it. */
    private static Vec3 below(LivingEntity victim) {
        Vec3 feet = victim.position();
        HitResult hit = victim.level().clip(new ClipContext(feet.add(0, 0.2, 0), feet.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, victim));
        return hit.getType() == HitResult.Type.MISS ? feet : hit.getLocation();
    }

    // What they have in common

    @Nullable
    private Player owner() {
        Bond bond = Bond.of(this.rune);
        return bond == null ? null : this.level.getPlayerByUUID(bond.owner());
    }

    private DamageSource source(ResourceKey<DamageType> type) {
        return this.rune.damageSources().source(type, this.rune, this.owner());
    }

    private List<LivingEntity> enemies(Vec3 around, double range) {
        return this.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(around, range * 2, range * 2, range * 2), other ->
                other.isAlive() && Combat.center(other).distanceTo(around) < range + other.getBbWidth() / 2 && (other == this.victim || this.rune.isEnemy(other)));
    }

    private void sound(Supplier<SoundEvent> sound, float volume, float pitch) {
        this.level.playSound(null, this.at.x, this.at.y, this.at.z, sound.get(), SoundSource.NEUTRAL, volume, pitch * (0.97F + this.random.nextFloat() * 0.06F));
    }

    private void particles(ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        this.level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    private static void push(LivingEntity entity, Vec3 movement) {
        entity.setDeltaMovement(movement);
        entity.hasImpulse = true;
        entity.hurtMarked = true;
    }

    private static double weight(LivingEntity entity) {
        return Math.max(0, 1 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    private Vec3 middle() {
        return this.victim == null ? this.at : Combat.center(this.victim);
    }

    // What happens

    /** Lets it all out at once. */
    void release() {
        this.particles(Glint.glow(this.metal, 1), this.at, 16, 0.08, 0.13);
        this.particles(Glint.flame(this.metal, 0.6F), this.at, 8, 0.1, 0.05);
        LivingEntity victim = this.victim;
        switch (this.metal) {
            case IRON -> {
                Vec3 middle = this.middle();
                this.sound(Content.FLICKER_ERUPT, 1.2F, 0.9F);
                this.particles(Glint.flame(Metal.IRON, 1.6F), middle, 60, 0.3, 0.22);
                this.particles(Glint.spark(Metal.IRON, 1), middle, 24, 0.2, 0.35);
                for (LivingEntity other : this.enemies(middle, 2.8)) Combat.scorch(other, this.rune, this.owner(), other == victim ? 5 : 3, 6);
            }
            case COPPER -> {
                if (victim == null) return;
                victim.stopRiding();
                Vec3 movement = victim.getDeltaMovement();
                push(victim, new Vec3(movement.x * 0.2, LAUNCH * weight(victim), movement.z * 0.2));
                this.sound(Content.COPPER_BONK, 1.2F, 0.9F);
                this.particles(Glint.glow(Metal.COPPER, 1.1F), this.ground, 14, 0.25, 0.1);
                this.level.sendParticles(ParticleTypes.CLOUD, this.ground.x, this.ground.y + 0.1, this.ground.z, 14, 0.3, 0.05, 0.3, 0.06);
            }
            case SILVER -> {
                this.rune.show(this.ground);
                this.sound(Content.SILVER_FORM, 1.2F, 1.2F);
                if (victim == null) return;
                float damage = victim.getType().is(Tags.EntityTypes.BOSSES) ? SilverFlicker.BOSS_DAMAGE : victim.getMaxHealth() * SPIKED;
                victim.hurt(this.source(Content.SILVER), damage);
                this.sound(Content.SILVER_HIT, 1.2F, 0.9F);
                this.particles(Glint.glow(Metal.SILVER, 0.8F), this.ground.add(0, 0.3, 0), 24, 0.15, 0.16);
            }
            case URANIUM -> this.flash();
            case MITHRIL -> this.cleanse();
            case CONSTANTAN -> {
                if (victim != null) Cage.trap(this.level, victim, CAGE, CAGED);
            }
            case BRONZE -> this.toll();
            case BRASS -> {
                this.sound(Content.BRASS_WHISTLE, 1.6F, 1);
                this.others.addAll(this.enemies(this.at, SHRILL));
                for (LivingEntity other : this.others) this.send(new Tune(other.getId(), NOTES, false));
            }
            case LEAD -> {
                if (victim == null) return;
                weigh(victim, Attributes.GRAVITY, 1.6);
                weigh(victim, Attributes.JUMP_STRENGTH, -0.8);
                weigh(victim, Attributes.MOVEMENT_SPEED, -0.65);
                push(victim, new Vec3(0, Math.min(victim.getDeltaMovement().y, -0.6), 0));
                this.sound(Content.LEAD_IMPACT, 1.2F, 0.8F);
            }
            case PLATINUM -> {
                this.rune.show(this.ground);
                this.sound(Content.PLATINUM_FLASH, 1.3F, 0.9F);
            }
            case GOLD -> this.bless();
            case DAWNSTONE -> this.explode();
            case TIN -> {
                this.sound(Content.TIN_SHRIEK, 1.6F, 1.1F);
                for (LivingEntity other : this.enemies(this.at, SHRIEK)) {
                    other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200), this.rune);
                    this.particles(Glint.glow(Metal.TIN, 0.7F), Combat.center(other), 8, 0.25, 0.04);
                }
            }
            case ZINC -> {
                if (victim == null) return;
                Vec3 way = victim.position().subtract(this.rune.position()).multiply(1, 0, 1);
                // Whoever stands right on it flies backwards.
                if (way.length() < 0.25) way = Vec3.directionFromRotation(0, victim.getYRot()).scale(-1);
                way = way.normalize().scale(1.7 * weight(victim));
                push(victim, new Vec3(way.x, 0.45, way.z));
                Vec3 middle = this.middle();
                this.level.sendParticles(ParticleTypes.SWEEP_ATTACK, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
                this.particles(Glint.spark(Metal.ZINC, 1), middle, 16, 0.1, 0.3);
                this.sound(Content.ZINC_SWING, 1.1F, 1);
                this.sound(Content.ZINC_BAT, 1.1F, 0.95F);
            }
            case ALUMINUM -> this.sound(Content.ALUMINUM_ROTOR, 1.3F, 1.1F);
            case ELECTRUM -> this.strike();
            case NICKEL -> this.sound(Content.NICKEL_RING, 1.2F, 0.9F);
            case INVAR -> {
                if (victim == null) return;
                // Two of its own at once.
                this.rune.curse(victim);
                this.rune.curse(victim);
                this.sound(Content.INVAR_GLOW, 0.8F, 1.3F);
            }
        }
    }

    /** What goes on after that. @return whether it is over */
    boolean tick() {
        this.ticks++;
        LivingEntity victim = this.victim != null && this.victim.isAlive() && this.victim.level() == this.level ? this.victim : null;
        switch (this.metal) {
            case SILVER -> {
                return this.ticks > RuneBurst.SPIKE;
            }
            case URANIUM -> {
                // They do not know where anybody is.
                for (LivingEntity other : this.others) if (other instanceof Mob mob && mob.isAlive()) {
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                }
                return this.ticks > DAZZLED;
            }
            case BRASS -> {
                if (this.ticks < NOTES) return false;
                for (LivingEntity other : this.others) if (other.isAlive()) other.addEffect(new MobEffectInstance(MobEffects.WITHER, 140), this.rune);
                return true;
            }
            case LEAD -> {
                if (victim == null || this.ticks > HEAVY) {
                    this.end();
                    return true;
                }
                if (this.ticks % 4 == 0) this.level.sendParticles(Glint.flame(Metal.LEAD, 0.7F), victim.getX(), victim.getY() + 0.1, victim.getZ(), 2, 0.25, 0.05, 0.25, 0);
                return false;
            }
            case PLATINUM -> {
                if (this.ticks == 2 || this.ticks == 14) for (LivingEntity other : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(this.ground, this.ground).inflate(0.7, 0, 0.7).expandTowards(0, RuneBurst.PILLAR, 0),
                        other -> other == this.victim || this.rune.isEnemy(other))) {
                    // It must not push them out of the light.
                    Vec3 movement = other.getDeltaMovement();
                    if (other.hurt(this.source(Content.LIGHT), 4)) push(other, movement);
                }
                return this.ticks > RAY;
            }
            case ALUMINUM -> {
                if (victim == null) return true;
                this.whirl(victim);
                return this.ticks > WHIRL;
            }
            case NICKEL -> {
                this.pull();
                return this.ticks > MAGNET;
            }
            default -> {
                return true;
            }
        }
    }

    /** Takes back what must not last. */
    void end() {
        if (this.metal != Metal.LEAD || this.victim == null) return;
        for (Holder<Attribute> attribute : List.of(Attributes.GRAVITY, Attributes.JUMP_STRENGTH, Attributes.MOVEMENT_SPEED)) {
            AttributeInstance instance = this.victim.getAttribute(attribute);
            if (instance != null) instance.removeModifier(WEIGHT);
        }
    }

    private static void weigh(LivingEntity victim, Holder<Attribute> attribute, double share) {
        AttributeInstance instance = victim.getAttribute(attribute);
        if (instance != null) instance.addOrUpdateTransientModifier(new AttributeModifier(WEIGHT, share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // One by one

    /** Uranium: whoever looks at it sees nothing but white for a while, and whoever does not gets away with less. */
    private void flash() {
        this.sound(Content.PLATINUM_FLASH, 2, 0.7F);
        this.sound(Content.MITHRIL_FLASH, 1.4F, 0.8F);
        this.particles(ParticleTypes.FLASH, this.at, 1, 0, 0);
        this.particles(Glint.glow(Metal.URANIUM, 2.4F), this.at, 30, 0.2, 0.3);
        for (LivingEntity other : this.enemies(this.at, FLASH)) {
            Vec3 eyes = other.getEyePosition(), way = this.at.subtract(eyes);
            if (other != this.victim && this.level.clip(new ClipContext(eyes, this.at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, other)).getType() != HitResult.Type.MISS) continue;
            if (other instanceof ServerPlayer player) {
                boolean looks = other == this.victim || way.normalize().dot(player.getLookAngle()) > 0.1;
                Dazzled.dazzle(player, looks ? DAZZLED : DAZZLED / 3);
                player.connection.send(new ClientboundSoundEntityPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BELL_RESONATE), SoundSource.PLAYERS, player, 0.35F, 2, this.random.nextLong()));
            } else if (!other.getType().is(Content.CANNOT_BE_COMMANDED)) {
                other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, DAZZLED), this.rune);
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZZLED, 1), this.rune);
                this.others.add(other);
            }
        }
    }

    /** Mithril: everything good that somebody has going for them is gone. */
    private void cleanse() {
        if (this.victim == null) return;
        List<Holder<MobEffect>> good = this.victim.getActiveEffects().stream().map(MobEffectInstance::getEffect).filter(effect -> effect.value().isBeneficial()).toList();
        good.forEach(this.victim::removeEffect);
        this.sound(Content.MITHRIL_CLEANSE, 1.2F, good.isEmpty() ? 1.3F : 0.9F);
        this.particles(Glint.glow(Metal.MITHRIL, 0.9F), this.middle(), good.isEmpty() ? 10 : 34, 0.35, 0.09);
    }

    /** Bronze: everybody who has something against the victim, and nothing better to do, hears where they are. */
    private void toll() {
        this.sound(Content.BRONZE_CALL, 3, 1);
        if (this.victim == null) return;
        this.victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120), this.rune);
        this.level.getEntitiesOfClass(Mob.class, AABB.ofSize(this.at, BELL * 2, BELL, BELL * 2), this::answers).stream().sorted(Comparator.comparingDouble(mob -> mob.distanceToSqr(this.at))).limit(ANSWERS).forEach(mob -> {
            this.send(new Chime(mob.getId(), Mth.clamp((int) mob.position().distanceTo(this.at), 6, 24)));
            mob.setTarget(this.victim);
        });
    }

    private boolean answers(Mob mob) {
        if (mob == this.victim || !mob.isAlive() || mob.isNoAi() || mob.getTarget() != null && mob.getTarget().isAlive() || !mob.canAttack(this.victim) || mob.getType().is(Content.CANNOT_BE_COMMANDED)) return false;
        Bond bond = Bond.of(this.rune);
        if (bond == null) return mob instanceof Enemy && !(mob instanceof NeutralMob) && Bond.of(mob) == null && !(this.victim instanceof Enemy);
        Bond theirs = Bond.of(mob);
        if (theirs != null) return theirs.owner().equals(bond.owner()) && theirs.order() != Bond.Order.STAY && !(mob instanceof MetalMob metal && metal.isTooBusyToFight());
        return mob instanceof TamableAnimal pet && bond.owner().equals(pet.getOwnerUUID()) && !pet.isOrderedToSit() && this.owner() instanceof Player owner && pet.wantsToAttack(this.victim, owner);
    }

    private void send(ParticleOptions note) {
        this.level.getServer().getPlayerList().broadcast(null, this.at.x, this.at.y, this.at.z, 64, this.level.dimension(), new ClientboundLevelParticlesPacket(note, true, this.at.x, this.at.y, this.at.z, 0, 0, 0, 0, 1));
    }

    /** Gold: whoever touches it does their enemies a favor. */
    private void bless() {
        this.sound(Content.GOLD_SEND, 1.2F, 1);
        Bond bond = Bond.of(this.rune);
        this.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(this.at, GIFTS * 2, GIFTS, GIFTS * 2), other -> other.isAlive() && other != this.victim && !other.isSpectator() && (bond != null ? Bond.befriends(this.rune, other)
                        : other instanceof Enemy && Bond.of(other) == null && !(other instanceof Mob mob && mob.isNoAi())))
                .stream().sorted(Comparator.comparingDouble(other -> other.distanceToSqr(this.at))).limit(5).forEach(friend -> this.level.addFreshEntity(new Mote(this.rune, this.at, friend, Allies.gift(friend, this.victim))));
    }

    /** Dawnstone: a ball of ember goes off. */
    private void explode() {
        Vec3 middle = this.at.add(0, 0.3, 0);
        this.particles(ParticleTypes.EXPLOSION, middle, 1, 0, 0);
        this.particles(Glint.glow(Metal.DAWNSTONE, 1.6F), middle, 40, 0.2, 0.34);
        this.particles(Glint.spark(Metal.DAWNSTONE, 1), middle, 40, 0.2, 0.45);
        this.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1, 1.25F);
        for (LivingEntity other : this.enemies(middle, BLAST)) {
            Vec3 way = Combat.center(other).subtract(middle);
            double near = 1 - Mth.clamp(way.length() / (BLAST + 1), 0, 0.8);
            if (!other.hurt(this.source(Content.SCORCH), (float) (10 * near))) continue;
            Vec3 flat = way.multiply(1, 0, 1).normalize().scale(0.9 * near * weight(other));
            push(other, other.getDeltaMovement().add(flat.x, 0.4 * near, flat.z));
        }
    }

    /** Electrum: lightning that leaps from one to the next. */
    private void strike() {
        Vec3 from = this.at;
        LivingEntity next = this.victim;
        Set<LivingEntity> struck = new HashSet<>();
        float damage = 6;
        this.sound(Content.ELECTRUM_ZAP, 1.4F, 0.9F);
        while (next != null && struck.size() < STRIKES) {
            Vec3 to = Combat.center(next);
            Arc.strike(this.level, from, to, 1, 5, 5);
            this.particles(ParticleTypes.ELECTRIC_SPARK, to, 12, 0.1, 0.3);
            next.hurt(this.source(Content.SHOCK), damage);
            struck.add(next);
            damage *= 0.75F;
            from = to;
            next = this.enemies(from, LEAP).stream().filter(other -> !struck.contains(other)).min(Comparator.comparingDouble(other -> other.distanceToSqr(to))).orElse(null);
        }
    }

    /** Aluminum: a whirlwind takes somebody around and around, and lets go of them. */
    private void whirl(LivingEntity victim) {
        double around = this.ticks * 0.5, high = victim.getY() - this.ground.y, strength = weight(victim);
        Vec3 out = victim.position().subtract(this.ground).multiply(1, 0, 1), ahead = new Vec3(-Math.sin(around), 0, Math.cos(around));
        if (this.ticks <= WHIRL) push(victim, ahead.scale(0.55).subtract(out.scale(0.18)).scale(strength).add(0, Mth.clamp((2.2 - high) * 0.15, -0.1, 0.22) * strength, 0));
        else push(victim, ahead.scale(1.1 * strength).add(0, 0.35 * strength, 0));
        victim.resetFallDistance();
        for (int i = 0; i < 4; i++) {
            double turn = around * 1.6 + i * Mth.HALF_PI, y = this.random.nextDouble() * 3, far = 0.5 + y * 0.35;
            this.level.sendParticles(i % 2 == 0 ? Glint.glow(Metal.ALUMINUM, 0.7F) : ParticleTypes.CLOUD, this.ground.x + Math.cos(turn) * far, this.ground.y + y, this.ground.z + Math.sin(turn) * far, 0, -Math.sin(turn), 0.15, Math.cos(turn), 0.22);
        }
    }

    /** Nickel: everybody around it is drawn to it, and does not get away. */
    private void pull() {
        for (LivingEntity other : this.enemies(this.at, PULL)) {
            Vec3 way = this.rune.position().subtract(other.position());
            double far = way.horizontalDistance(), strength = weight(other) * (other == this.victim ? 1 : 0.7);
            Vec3 movement = other.getDeltaMovement(), flat = way.multiply(1, 0, 1).normalize().scale(Math.min(far * 0.35, 0.34) * strength);
            push(other, new Vec3(Mth.lerp(0.6 * strength, movement.x, flat.x), movement.y, Mth.lerp(0.6 * strength, movement.z, flat.z)));
            if (this.ticks % 3 != 0) continue;
            Vec3 from = Combat.center(other), to = this.at.subtract(from);
            for (int i = 0; i < 3; i++) {
                Vec3 on = from.add(to.scale(this.random.nextDouble()));
                this.level.sendParticles(Glint.glow(Metal.NICKEL, 0.45F), on.x, on.y, on.z, 0, to.x, to.y, to.z, 0.08);
            }
        }
        if (this.ticks % 20 == 0) this.sound(Content.NICKEL_PING, 0.7F, 0.8F);
    }
}
