package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.AlexsCaves;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Outfit;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Vector3f;

/**
 * Flies at whomever it does not like, and a green glow grows inside of it. When it is bright enough a white beam comes out, too fast to get out
 * of its way. That throws all of its rods off, and it takes a lot of trouble to get them back. If it is badly hurt it goes up into the air
 * and blows up, and so does everything around it.
 */
public class UraniumBlaze extends MetalBlaze {
    /** What a client does when a beam has hit somebody, and when one begins to glow or to melt. */
    public static Consumer<Entity> watcher = victim -> {
    };
    public static Consumer<UraniumBlaze> listener = blaze -> {
    };
    /** Where the beam ends, seen from its feet, whom it has hit, and how wide it is there. */
    private static final EntityDataAccessor<Vector3f> END = SynchedEntityData.defineId(UraniumBlaze.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(UraniumBlaze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDE = SynchedEntityData.defineId(UraniumBlaze.class, EntityDataSerializers.FLOAT);
    /** Ticks until the glow is as bright as it gets, and until all of its rods are back. */
    public static final int CHARGED = 50, DRAWN = 100;
    /** Ticks until it is up there, and from then on until it blows up. */
    public static final int RISEN = 40, FUSE = 130;
    /** How high its core is, and how long the beam can be seen. */
    public static final double CORE = 0.9;
    public static final int BEAM = 8;
    /** From how far away it shoots, how high it flies then, how high up it goes in the end, and how high above the ground the middle of the explosion is. */
    private static final double RANGE = 13, HEIGHT = 2, CEILING = 6.5, BURST = 2.5;
    private static final float DAMAGE = 30, CRITICAL = 0.3F;
    /** How often a rod gets stuck on its way back. */
    private static final int JERKS = 4;
    private static final int REST = 20, SHIELD_COOLDOWN = 100;

    /** How high it wants to be in the end. */
    private double top;

    public UraniumBlaze(EntityType<? extends UraniumBlaze> type, Level level) {
        super(type, level, Metal.URANIUM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(END, new Vector3f());
        builder.define(VICTIM, -1);
        builder.define(WIDE, 0.5F);
    }

    /** Where the beam ends, seen from its feet. */
    public Vec3 end() {
        return new Vec3(this.entityData.get(END));
    }

    /** How wide the beam is at its end, in blocks: it covers nearly all of whom it hits. */
    public float wide() {
        return this.entityData.get(WIDE);
    }

    public int victim() {
        return this.entityData.get(VICTIM);
    }

    /** How bright it is inside, from 0 to 1. */
    public float charge(float partialTick) {
        return this.moves.is(Move.LOOM) ? Math.min(this.moves.ticks(partialTick) / CHARGED, 1) : 0;
    }

    @Override
    protected double hoverHeight() {
        return switch (this.moves.current()) {
            case LOOM -> HEIGHT;
            case NOVA -> 1.3;
            default -> super.hoverHeight();
        };
    }

    // The way back of its rods, which both sides work out for themselves

    /** When a rod comes loose for the so-manyth time, in ticks since the beam. */
    public static float jerk(int rod, int count) {
        int stray = Math.floorMod((rod * 37 + count * 101) * 0x9E3779B1 >>> 9, 9);
        return 9 + (rod * 5 % 12) * 0.9F + (count + 1) * 17 + stray;
    }

    /** How far a rod has got on its way back, from 0 to 1: it hardly moves, and then a lot at once. */
    public static float drawn(int rod, float ticks) {
        float from = 6;
        for (int count = 0; count < JERKS; count++) {
            float loose = jerk(rod, count), slide = Mth.clamp((ticks - from) / (loose - from), 0, 1), jerked = Mth.clamp((ticks - loose) / 2.5F, 0, 1);
            if (jerked < 1) return (count + slide * 0.22F + 0.78F * jerked * jerked) / JERKS;
            from = loose + 2.5F;
        }
        return 1;
    }

    /** How much of the last jerk of any rod can still be felt, from 0 to 1. */
    public static float wince(float ticks) {
        float most = 0;
        for (int rod = 0; rod < RODS; rod++) for (int count = 0; count < JERKS; count++) {
            float since = ticks - jerk(rod, count);
            if (since >= 0 && since < 7) most = Math.max(most, (1 - since / 7) * (rod % 3 == 0 ? 1 : 0.45F));
        }
        return most;
    }

    // Fighting

    public boolean isMelting() {
        return this.moves.is(Move.MELTDOWN);
    }

    @Override
    public boolean isTooBusyToFight() {
        return this.isMelting();
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.LOOM)) super.standDown();
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.moves.is(Move.NOVA)) {
            this.getNavigation().stop();
            return;
        }
        if (this.isReady() && sees) this.moves.start(Move.LOOM);
        double gap = Kick.gap(this, target);
        if (this.moves.is(Move.LOOM) && this.moves.ticks() >= CHARGED && sees && gap < RANGE) {
            this.fire(target);
            return;
        }
        if (this.moves.is(Move.LOOM)) this.hover().setAltitude(this.hover().ground() + HEIGHT);
        Footwork.hold(this, target, gap, sees, 2.5, 4.5, this.moves.is(Move.LOOM) ? 1.7 : 1, 0.25);
    }

    private Vec3 core() {
        return this.position().add(0, CORE, 0);
    }

    private void fire(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level)) return;
        Vec3 from = this.core(), to = Combat.center(target);
        this.entityData.set(END, to.subtract(this.position()).toVector3f());
        this.entityData.set(VICTIM, target.getId());
        this.entityData.set(WIDE, Math.clamp(Math.min(target.getBbWidth(), target.getBbHeight()) * 0.9F, 0.3F, 4));
        this.moves.start(Move.NOVA);
        this.getNavigation().stop();
        this.playSound(Content.URANIUM_BEAM.get(), 3, 0.97F + this.random.nextFloat() * 0.06F);
        level.sendParticles(Glint.spark(Metal.URANIUM, 1), to.x, to.y, to.z, 16, 0.1, 0.1, 0.1, 0.25);
        // A shield does not only keep it off, it also breaks.
        if (target.isDamageSourceBlocked(this.damageSources().mobAttack(this))) {
            shatter(level, target);
            return;
        }
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(this.damageSources().source(Content.GAMMA, this), DAMAGE);
        if (hurt && target.isDeadOrDying()) Stain.vaporize(level, target);
        else if (hurt) Radiation.contaminate(level, target, 2, 1200, 0.5F);
        this.setDeltaMovement(this.getDeltaMovement().scale(0.3).add(from.subtract(to).normalize().scale(0.25)));
    }

    /** A shield can take that, but only once. */
    private static void shatter(ServerLevel level, LivingEntity target) {
        InteractionHand hand = target.getUsedItemHand();
        ItemStack shield = target.getUseItem(), before = shield.copy();
        if (target instanceof Player player) player.getCooldowns().addCooldown(shield.getItem(), SHIELD_COOLDOWN);
        if (!shield.isDamageableItem() || shield.has(DataComponents.UNBREAKABLE)) {
            target.stopUsingItem();
            level.broadcastEntityEvent(target, (byte) 30);
            return;
        }
        shield.shrink(1);
        target.onEquippedItemBroken(before.getItem(), LivingEntity.getSlotForHand(hand));
        target.stopUsingItem();
        if (target instanceof Player player) EventHooks.onPlayerDestroyItem(player, before, hand);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case NOVA -> {
                for (int rod = 0; rod < RODS; rod += 3) for (int count = 0; count < JERKS; count++)
                    if (ticks == (int) jerk(rod, count)) this.playSound(Content.URANIUM_DRAG.get(), 0.8F, 0.85F + this.random.nextFloat() * 0.35F);
                if (ticks >= DRAWN) this.rest(REST);
            }
            case MELTDOWN -> this.meltDown(level, ticks);
            default -> {
            }
        }
    }

    // The end

    @Override
    protected void serverTick(ServerLevel level) {
        Dread.spread(this);
        if (!this.isMelting() && this.getHealth() <= this.getMaxHealth() * CRITICAL && !this.isNoAi()) {
            Vec3 middle = this.position().add(0, this.getBbHeight(), 0);
            double ceiling = SubLevels.clip(level, new ClipContext(middle, middle.add(0, CEILING + 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().y;
            this.top = Math.min(this.hover().ground() + CEILING, ceiling - this.getBbHeight() - 0.3);
            this.moves.start(Move.MELTDOWN);
            this.setTarget(null);
        }
    }

    private void meltDown(ServerLevel level, int ticks) {
        double way = this.top - this.getY();
        this.hover().drive(new Vec3(0, Mth.clamp(way * 0.12, -0.2, 0.42), 0), 0.25);
        if (ticks % 10 == 0) AlexsCaves.alarm(level, this);
        if (this.moves.phase() == 0) {
            if (ticks >= RISEN) this.moves.nextPhase();
            return;
        }
        if (ticks < FUSE) return;
        // Up there most of it would go to waste.
        double ground = this.hover().ground();
        Vec3 at = this.getY() - ground > CEILING + 2 ? this.position().add(0, 1.5, 0) : new Vec3(this.getX(), Math.min(ground + BURST, this.getY() + 1.5), this.getZ());
        boolean griefing = EventHooks.canEntityGrief(level, this);
        Outfit.perish(level, this);
        this.discard();
        if (!AlexsCaves.explode(level, at, griefing)) level.addFreshEntity(new NuclearBlast(this, at, griefing));
    }

    /** Nothing gets it out of the sky any more, except for its death. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (!this.isMelting()) super.knockback(strength, x, z);
    }

    @Override
    public boolean isPushable() {
        return !this.isMelting() && super.isPushable();
    }

    @Override
    protected float spinSpeed() {
        return 1 + this.charge(1) * 1.6F;
    }

    @Override
    protected void show() {
        // Clients play these themselves, so that they can end them.
        if (this.moves.ticks() == 0 && (this.moves.is(Move.LOOM) || this.moves.is(Move.MELTDOWN) && this.moves.phase() == 0)) listener.accept(this);
        if (this.moves.is(Move.NOVA) && this.moves.ticks() == 0) {
            // Whoever it has killed may be gone already, but nobody sees themselves go.
            Entity victim = this.level().getEntity(this.victim());
            if (victim != null) watcher.accept(victim);
        }
        float charge = this.charge(1);
        if (charge > 0.2F && this.random.nextFloat() < charge * 0.6F) this.level().addParticle(Glint.glow(Metal.URANIUM, 0.5F), this.getRandomX(0.9), this.getY() + 0.4 + this.random.nextFloat(), this.getRandomZ(0.9), 0, 0.02, 0);
        if (!this.moves.is(Move.NOVA)) return;
        // Sparks where something comes loose.
        if (wince(this.moves.ticks()) > 0.9F) for (int i = 0; i < 3; i++) this.level().addParticle(Glint.spark(Metal.URANIUM, 0.7F), this.getX(), this.getY() + CORE, this.getZ(), this.random.nextGaussian() * 0.12, 0.1, this.random.nextGaussian() * 0.12);
    }
}
