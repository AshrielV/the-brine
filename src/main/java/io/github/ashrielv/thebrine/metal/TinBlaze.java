package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/**
 * Whirls its rods around its head and lets go of them one by one. Its shriek weakens those who hear it and sends its rods running.
 * As a pet it has them bring things to its owner.
 */
public class TinBlaze extends MetalBlaze implements TinMob {
    private static final EntityDataAccessor<Integer> RODS_LEFT = SynchedEntityData.defineId(TinBlaze.class, EntityDataSerializers.INT);
    /** How many rods it throws in one go, ticks until the first one leaves, ticks between them, and ticks until the next go. */
    public static final int VOLLEY = 4, RELEASE = 11, INTERVAL = 3, END = RELEASE + INTERVAL * (VOLLEY - 1) + 7;
    private static final int REST = 6;
    /** How far from its head the rods whirl, in blocks. */
    public static final double WHEEL = 0.78;
    /** Ticks until it shrieks, until it stops, and until it is itself again. */
    public static final int SHRIEK = 12, HUSH = 36, SHRIEK_END = 44;
    private static final int SHRIEK_REST = 280, HASTE = 120, WEAKNESS = 160;
    private static final double RANGE = 16, EARSHOT = 13, KNOCKBACK = 1.6, FLOAT = 0.07;
    /** How far it sends its rods for something, how many of them, and how close to its owner things may lie. */
    private static final double ERRAND = 12, AT_HAND = 2;
    private static final int RUNNERS = 4;
    /** Ticks for which it is left alone until it grows a new rod by itself. */
    private static final int REGROW = 600;

    private final Rods rods = new Rods(this, RODS_LEFT, RODS);
    private int side = 1, shriekRest = 60, peace;

    public TinBlaze(EntityType<? extends TinBlaze> type, Level level) {
        super(type, level, Metal.TIN);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RODS_LEFT, (1 << RODS) - 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (RODS_LEFT.equals(data)) this.rods.check();
    }

    @Override
    public Rods rods() {
        return this.rods;
    }

    // Fighting

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.isReady() && sees && this.shriekRest <= 0 && distance < EARSHOT - 2 && this.rods.outside() >= 4) {
            this.moves.start(Move.SHRIEK);
            this.shriekRest = SHRIEK_REST;
        }
        if (this.rods.isFrantic() && !this.moves.is(Move.SHRIEK)) {
            TinMob.escape(this, target, 1.3);
            return;
        }
        if (this.isReady() && sees && distance < RANGE && this.rods.next(-1) >= 0) this.sling();
        Footwork.hold(this, target, distance, sees, 7.5, 13, this.moves.is(Move.SHRIEK) ? 0.2 : 1, this.side * 0.4);
    }

    /** Marks the rods that it is about to throw. */
    private void sling() {
        int rod = -1;
        for (int i = 0; i < VOLLEY && (rod = this.rods.next(rod)) >= 0; i++) this.mark(rod, 0);
        this.moves.start(Move.SLING);
        if (this.random.nextInt(3) == 0) this.side = -this.side;
    }

    /** Which place in the whirl this rod has, or -1 if it has none. */
    public int rank(int rod) {
        if (!this.isSpecial(rod)) return -1;
        int rank = 0;
        for (int i = 0; i < rod; i++) if (this.isSpecial(i)) rank++;
        return rank;
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case SCATTER -> {
                if (this.rods.gather(level)) this.rest(this.rods.left() > 1 ? 8 : 0);
            }
            case SLING -> {
                if (ticks == 3) this.playSound(Content.TIN_WHIRL.get(), 0.8F, 1);
                int shot = (ticks - RELEASE) / INTERVAL;
                if (ticks >= RELEASE && (ticks - RELEASE) % INTERVAL == 0 && shot < VOLLEY) this.letGo(level, shot);
                if (ticks >= END) this.rest(REST);
            }
            case SHRIEK -> {
                if (ticks == 2) this.playSound(Content.TIN_INHALE.get(), 1, 1);
                if (ticks == SHRIEK) {
                    this.playSound(Content.TIN_SHRIEK.get(), 2, 1);
                    this.rods.hasten(level, HASTE);
                }
                if (ticks >= SHRIEK && ticks < HUSH && (ticks - SHRIEK) % 6 == 0) this.weaken(level);
                if (ticks >= SHRIEK_END) this.rest(REST);
            }
            default -> {
            }
        }
    }

    private void letGo(ServerLevel level, int shot) {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        for (int rod = 0; rod < RODS; rod++) {
            if (this.rank(rod) != shot || !this.rods.has(rod) || this.rods.left() <= 1) continue;
            Vec3 from = this.position().add(0, 1.5 + WHEEL, 0);
            this.rods.launch(level, rod, from, Rods.lob(from, target, 0.2 + 0.6 * this.rods.loss(), this.random), this.rods.damage(), 5 + this.random.nextInt(9));
            this.playSound(Content.TIN_THROW.get(), 0.9F, 0.9F + 0.1F * shot);
            return;
        }
    }

    /** Everyone within earshot who is not a friend. */
    private void weaken(ServerLevel level) {
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(EARSHOT))) {
            if (entity instanceof TinRod || entity.distanceToSqr(this) > EARSHOT * EARSHOT || Combat.spares(this, entity)) continue;
            // Players, and whomever it fights. It does not bother the cows.
            if (!(entity instanceof Player) && entity != this.getTarget() && !(entity instanceof Mob mob && mob.getTarget() == this)) continue;
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS), this);
        }
    }

    @Override
    protected void rest(int ticks) {
        super.rest(ticks);
        for (int rod = 0; rod < RODS; rod++) if (this.isSpecial(rod)) this.unmark(rod);
    }

    @Override
    public void standDown() {
        if (this.isApart()) return;
        this.rest(REST);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.shriekRest--;
        this.rods.tick(level);
        this.peace = this.getTarget() != null || this.isApart() ? 0 : this.peace + 1;
        if (this.peace > 0 && this.peace % REGROW == 0) this.rods.grow();
        if (this.peace > 10 && this.tickCount % 12 == 0) this.sendRunner(level);
    }

    // Fetching

    /** Sends a rod for something that lies around, if its owner could use it. */
    private void sendRunner(ServerLevel level) {
        Player owner = Bond.owner(this);
        if (owner == null || !owner.isAlive() || owner.isSpectator() || this.distanceToSqr(owner) > 24 * 24 || !this.moves.idle()) return;
        int rod = this.rods.next(-1);
        if (rod < 0 || this.rods.left() <= RODS / 2) return;
        Set<ItemEntity> taken = new HashSet<>();
        int[] runners = new int[1];
        this.rods.forEach(level, loose -> {
            if (loose.prey() != null) taken.add(loose.prey());
            if (loose.prey() != null || !loose.load().isEmpty()) runners[0]++;
        });
        if (runners[0] >= RUNNERS) return;
        level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(ERRAND, 5, ERRAND), item -> !taken.contains(item) && isWanted(item, owner))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(item -> {
                    Vec3 way = item.position().subtract(this.position()).multiply(1, 0, 1), hop = way.normalize().scale(Math.min(0.24, way.length() * 0.05));
                    this.rods.launch(level, rod, this.position().add(way.normalize().scale(0.45)).add(0, 0.9, 0), new Vec3(hop.x, 0.24, hop.z), 0, 1).fetch(item);
                    this.playSound(Content.TIN_REJOIN.get(), 0.5F, 1.5F);
                });
    }

    /** Nothing that they threw away themselves, nothing at their feet, and nothing they have no room for. */
    private static boolean isWanted(ItemEntity item, Player owner) {
        return item.isAlive() && !item.hasPickUpDelay() && item.getOwner() != owner && item.distanceToSqr(owner) > AT_HAND * AT_HAND
                // What mods set on things that are not to be moved, like those on a conveyor belt.
                && !item.getPersistentData().getBoolean("PreventRemoteMovement")
                && (owner.getInventory().getFreeSlot() >= 0 || owner.getInventory().getSlotWithRemainingSpace(item.getItem()) >= 0);
    }

    // Being struck, and coming back from it

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        this.rods.shatter(source);
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (!this.isApart() || this.moves.ticks() > 0) super.knockback(strength * KNOCKBACK, x, z);
    }

    @Override
    public void heal(float amount) {
        super.heal(amount);
        this.rods.mend(amount);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isApart() && this.moves.phase() < 2;
    }

    /** Without its rods it does not float. */
    @Override
    public void travel(Vec3 input) {
        if (!this.isApart() || this.moves.phase() >= 2 || !this.isControlledByLocalInstance()) {
            super.travel(input);
            return;
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 movement = this.getDeltaMovement();
        double grip = this.onGround() ? 0.55 : 0.9;
        this.setDeltaMovement(movement.x * grip, this.isInWater() ? movement.y * 0.8 + 0.01 : movement.y - FLOAT, movement.z * grip);
        this.calculateEntityAnimation(true);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) this.rods.dismiss();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.rods.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.rods.load(tag);
    }
}
