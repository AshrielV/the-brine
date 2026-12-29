package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Looks after whoever has put its pylon there and their pets, or after everyone, but never after their enemies. It sends out a mote of light like a Flicker
 * to whoever needs it the most. If it is fueled, it ties itself to up to three of them instead, and does them good for as long as they stay close.
 */
public final class GoldTender extends CagedBlaze {
    public static final int TETHERS = 3;
    private static final double RANGE = 15;
    /** Where the mote gathers, if the pylon stands on the ground. */
    public static final Vec3 CROWN = new Vec3(0.5, 1.5, 0.5);
    /** Ticks between two looks around, and for how many looks somebody may be out of sight before their tether breaks. */
    private static final int LOOK = 10, PATIENCE = 3;
    /** How long its effects last, and in which steps they are made longer: regeneration counts down its ticks, and would get faster if somebody disturbed that. */
    private static final int LASTING = 100, ROUND = 50;
    /** For how long a blow makes a fight, and makes somebody an enemy. */
    private static final int FIGHT = 100, GRUDGE = 1200;

    // Only on servers.
    private boolean everyone = true;
    /** Who has fought with its owner or their pets lately, and until when that counts. */
    private final Map<UUID, Long> foes = new HashMap<>();
    private final LivingEntity[] tied = new LivingEntity[TETHERS];
    private final int[] unseen = new int[TETHERS];
    @Nullable
    private LivingEntity friend, enemy;
    private int rest;
    // Only on clients. The one at the other end is still known while the tether fades.
    private final int[] others = {-1, -1, -1};
    private final boolean[] holds = new boolean[TETHERS];
    private final Fade[] shown = {new Fade(0.1F, 0), new Fade(0.1F, 0), new Fade(0.1F, 0)};

    public GoldTender(Pylon pylon) {
        super(pylon);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 crown = this.outside(level, this.place(CROWN));
        GoldBlaze self = this.self(level, GoldBlaze.class, crown);
        // Without an owner it is nobody's friend.
        if (self == null || Bond.of(self) == null) return false;
        boolean looks = (level.getGameTime() + this.pos().hashCode()) % LOOK == 0;
        if (looks) this.learn(level, self, crown);
        if (!fueled) this.cut();
        else if (looks) this.tie(level, self, crown);
        boolean busy = this.nourish(level, self);
        if (this.rest > 0) this.rest--;
        if (this.ticks >= 0) this.bless(level, self, crown);
        else if (!fueled && looks && this.rest <= 0) {
            this.enemy = this.enemy(level, self, crown);
            this.friend = Allies.neediest(self, RANGE, this.enemy, one -> this.helps(self, one));
            if (this.friend != null) {
                this.ticks = 0;
                this.spread();
            }
        }
        return busy || this.ticks >= 0;
    }

    // Whom it helps

    /** @param everyone whether it also helps those who are neither its owner nor a pet of theirs */
    public void setEveryone(boolean everyone) {
        this.everyone = everyone;
    }

    private static boolean isOwn(GoldBlaze self, LivingEntity one) {
        UUID owner = Bond.of(self).owner();
        return one.getUUID().equals(owner) || owner.equals(Bond.master(one));
    }

    /** Everyone are all players and villagers, golems and the like, and the pets of anybody, but not the animals that just happen to be there. */
    private boolean helps(GoldBlaze self, LivingEntity one) {
        if (one == self || !one.isAlive() || one.isSpectator() || !(one instanceof Player || one instanceof Mob)) return false;
        if (isOwn(self, one)) return true;
        boolean stray = (one instanceof Animal || one instanceof WaterAnimal || one instanceof AmbientCreature) && Bond.master(one) == null;
        return this.everyone && !stray && !this.isFoe(self, one);
    }

    private boolean isFoe(GoldBlaze self, LivingEntity one) {
        UUID master = Bond.master(one);
        if (Turret.isHostile(one) || this.foes.containsKey(one.getUUID()) || master != null && this.foes.containsKey(master) || Bond.opposes(self, one)) return true;
        return one instanceof Mob mob && mob.getTarget() != null && isOwn(self, mob.getTarget());
    }

    /** Remembers with whom its owner and their pets fight. */
    private void learn(ServerLevel level, GoldBlaze self, Vec3 crown) {
        long now = level.getGameTime();
        this.foes.values().removeIf(until -> until <= now || until > now + GRUDGE);
        List<LivingEntity> own = level.getEntitiesOfClass(LivingEntity.class, new AABB(crown, crown).inflate(RANGE), one -> isOwn(self, one));
        LivingEntity owner = Bond.owner(self);
        if (owner != null && !own.contains(owner)) own.add(owner);
        for (LivingEntity one : own) {
            LivingEntity foe = foe(one);
            if (foe != null && !isOwn(self, foe)) this.foes.put(foe.getUUID(), now + GRUDGE);
        }
    }

    /** With whom this one fights, or null. */
    @Nullable
    private static LivingEntity foe(LivingEntity one) {
        LivingEntity foe = one instanceof Mob mob ? mob.getTarget() : null;
        if (foe == null && one.tickCount - one.getLastHurtByMobTimestamp() < FIGHT) foe = one.getLastHurtByMob();
        if (foe == null && one.tickCount - one.getLastHurtMobTimestamp() < FIGHT) foe = one.getLastHurtMob();
        return foe != null && foe.isAlive() ? foe : null;
    }

    // Motes

    /** What a Flicker does. */
    private void bless(ServerLevel level, GoldBlaze self, Vec3 crown) {
        this.ticks++;
        if (this.ticks == 2) play(level, crown, Content.GOLD_GATHER.get(), 1, 1);
        if (this.ticks == GoldFlicker.RELEASE && this.friend != null && this.friend.isAlive() && this.friend.level() == level) {
            level.addFreshEntity(new Mote(self, crown, this.friend, Allies.gift(this.friend, this.enemy)));
            play(level, crown, Content.GOLD_SEND.get(), 1, 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (this.ticks >= GoldFlicker.END) this.stop();
    }

    private void stop() {
        this.ticks = -1;
        this.rest = GoldFlicker.REST;
        this.friend = this.enemy = null;
        this.spread();
    }

    /** Somebody who fights with one of its friends. A Flicker would find that out by following its owner. */
    @Nullable
    private LivingEntity enemy(ServerLevel level, GoldBlaze self, Vec3 crown) {
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(crown, crown).inflate(RANGE), one -> this.helps(self, one))) {
            LivingEntity foe = foe(one);
            // Friends who fight with each other do not get any help with that.
            if (foe != null && !this.helps(self, foe)) return foe;
        }
        return null;
    }

    // Tethers

    private void tie(ServerLevel level, GoldBlaze self, Vec3 crown) {
        for (int i = 0; i < TETHERS; i++) {
            LivingEntity one = this.tied[i];
            if (one == null) continue;
            this.unseen[i] = this.sees(level, crown, Combat.center(one)) ? 0 : this.unseen[i] + 1;
            if (one.level() != level || !this.helps(self, one) || Combat.center(one).distanceToSqr(crown) > (RANGE + 1) * (RANGE + 1) || this.unseen[i] >= PATIENCE) this.set(i, null);
        }
        List<LivingEntity> best = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(crown, crown).inflate(RANGE + 1), one -> this.slot(one) >= 0
                // Effects do nothing to those of nickel.
                || this.helps(self, one) && !(one instanceof NickelMob) && Combat.center(one).distanceToSqr(crown) <= RANGE * RANGE));
        best.sort(Comparator.comparingDouble(one -> -this.worth(self, one, crown)));
        List<LivingEntity> chosen = new ArrayList<>(TETHERS);
        for (LivingEntity one : best) {
            if (chosen.size() == TETHERS) break;
            if (this.slot(one) >= 0 || this.sees(level, crown, Combat.center(one))) chosen.add(one);
        }
        for (int i = 0; i < TETHERS; i++) if (this.tied[i] != null && !chosen.contains(this.tied[i])) this.set(i, null);
        for (LivingEntity one : chosen) {
            if (this.slot(one) >= 0) continue;
            this.set(this.slot(null), one);
            play(level, crown, Content.GOLD_TETHER.get(), 1, 1);
        }
    }

    /** Its owner comes first, then other players, and then whoever is hurt, their own pets before others. It does not change its mind for little. */
    private double worth(GoldBlaze self, LivingEntity one, Vec3 crown) {
        return (one == Bond.owner(self) ? 4 : 0) + (one instanceof Player ? 2 : isOwn(self, one) ? 0.6 : 0) + (this.slot(one) >= 0 ? 0.4 : 0) + 1.5 * (1 - one.getHealth() / one.getMaxHealth()) - 0.02 * Math.sqrt(one.distanceToSqr(crown));
    }

    /** Which of its tethers goes to this one, or -1. */
    private int slot(@Nullable LivingEntity one) {
        for (int i = 0; i < TETHERS; i++) if (this.tied[i] == one) return i;
        return -1;
    }

    /** Only on servers. */
    public boolean isTied(LivingEntity one) {
        return this.slot(one) >= 0;
    }

    private void set(int slot, @Nullable LivingEntity one) {
        if (this.tied[slot] == one) return;
        this.tied[slot] = one;
        this.unseen[slot] = 0;
        this.spread();
    }

    private void cut() {
        for (int i = 0; i < TETHERS; i++) this.set(i, null);
    }

    private boolean nourish(ServerLevel level, GoldBlaze self) {
        boolean any = false;
        for (LivingEntity one : this.tied) {
            if (one == null) continue;
            any = true;
            Surge.give(one, Surge.TIED);
            if (level.getGameTime() % 20 != 0 || !one.isAlive()) continue;
            for (Holder<MobEffect> effect : List.of(MobEffects.REGENERATION, MobEffects.FIRE_RESISTANCE, MobEffects.DAMAGE_RESISTANCE)) lengthen(one, effect, self);
        }
        return any;
    }

    private static void lengthen(LivingEntity one, Holder<MobEffect> effect, Entity source) {
        MobEffectInstance now = one.getEffect(effect);
        if (now != null && (now.getAmplifier() > 0 || now.isInfiniteDuration() || now.getDuration() > LASTING / 2)) return;
        one.addEffect(new MobEffectInstance(effect, now == null ? LASTING : now.getDuration() + ROUND, 0, true, false, true), source);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.cut();
        if (this.ticks >= 0) this.stop();
        return false;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        for (LivingEntity one : this.tied) buffer.writeVarInt(one == null ? 0 : one.getId() + 1);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        for (int i = 0; i < TETHERS; i++) {
            int other = buffer.readVarInt() - 1;
            this.holds[i] = other >= 0;
            if (other < 0 || other == this.others[i]) continue;
            this.others[i] = other;
            // To somebody else, so it finds its way anew.
            this.shown[i].set(0);
        }
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks++;
        for (int i = 0; i < TETHERS; i++) this.shown[i].tick(this.holds[i] && this.other(i) != null ? 1 : 0);
    }

    @Nullable
    private Entity other(int tether) {
        Level level = this.pylonLevel();
        return level == null || this.others[tether] < 0 ? null : level.getEntity(this.others[tether]);
    }

    /** How far this tether has found its way, from 0 to 1. */
    public float tied(int tether, float partialTick) {
        return this.shown[tether].get(partialTick);
    }

    /** Where this tether ends, seen from the corner of the block, or null if there is nobody. */
    @Nullable
    public Vec3 end(int tether, float partialTick) {
        Entity other = this.other(tether);
        return other == null ? null : SubLevels.insideShown(other.level(), this.pos(), other.getPosition(partialTick).add(0, other.getBbHeight() * 0.55, 0), partialTick).subtract(Vec3.atLowerCornerOf(this.pos()));
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        for (int i = 0; i < TETHERS; i++) {
            Vec3 end = this.tied(i, 1) > 0 ? this.end(i, 1) : null;
            if (end != null) box = box.minmax(new AABB(end, end).inflate(1));
        }
        return box;
    }
}
