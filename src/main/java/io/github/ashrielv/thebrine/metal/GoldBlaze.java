package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Stays close to a friend and ties itself to them with a wave of golden fire, which heals and feeds them and keeps them from burning.
 * Without anybody to look after it rises above its target and lashes down at it with up to four such waves.
 */
public class GoldBlaze extends MetalBlaze {
    public static final int MAX_ARMS = 4;
    /** Ticks for an arm to reach down, and to be back up. */
    public static final int REACH_DOWN = 5, PULL_BACK = 14;
    /** The entity at the other end of its tether, or the one that its arms reach for. */
    private static final EntityDataAccessor<Integer> OTHER = SynchedEntityData.defineId(GoldBlaze.class, EntityDataSerializers.INT);
    /** How many arms it has, plus eight times the number of times it has struck. */
    private static final EntityDataAccessor<Integer> ARMS = SynchedEntityData.defineId(GoldBlaze.class, EntityDataSerializers.INT);
    private static final double SEARCH = 16, TETHER = 9, STRIKE = 6.5;
    private static final float DAMAGE = 3;
    private static final int GROW = 24, INTERVAL = 13;

    private final Fade tether = new Fade(0.1F, 0);
    private final Fade[] arms = new Fade[MAX_ARMS];
    /** Ticks since each arm struck. */
    private final int[] struck = {99, 99, 99, 99};
    private int seenStrikes;
    @Nullable
    private LivingEntity companion;
    private int fightTicks, nextStrike;

    public GoldBlaze(EntityType<? extends GoldBlaze> type, Level level) {
        super(type, level, Metal.GOLD);
        for (int i = 0; i < MAX_ARMS; i++) this.arms[i] = new Fade(0.08F, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OTHER, -1);
        builder.define(ARMS, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new TendGoal());
    }

    @Override
    protected double hoverHeight() {
        return 2;
    }

    // What clients draw

    @Nullable
    public Entity other() {
        int id = this.entityData.get(OTHER);
        return id < 0 ? null : this.level().getEntity(id);
    }

    public int armCount() {
        return this.entityData.get(ARMS) & 7;
    }

    /** From 0 to 1 as the tether finds its way. */
    public float tether(float partialTick) {
        return this.tether.get(partialTick);
    }

    /** How far this arm has grown. */
    public float arm(int arm, float partialTick) {
        return this.arms[arm].get(partialTick);
    }

    /** From 0 while this arm hangs down loosely to 1 when it touches its target. */
    public float reach(int arm, float partialTick) {
        float ticks = this.struck[arm] + partialTick;
        if (ticks < REACH_DOWN) return ticks * ticks / (REACH_DOWN * REACH_DOWN);
        return Mth.square(Mth.clamp(1 - (ticks - REACH_DOWN - 1) / (PULL_BACK - REACH_DOWN), 0, 1));
    }

    // What it does

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.tickCount % Allies.REGENERATION == 0) this.heal(1);
        // One that has to stay only cares for those who are close enough.
        if (this.tickCount % 10 == 0 || this.companion != null && !Allies.isFriend(this, this.companion)) this.companion = Allies.companion(this, Bond.stays(this) ? TETHER : SEARCH);
        LivingEntity friend = this.companion;
        if (friend != null) {
            boolean near = this.distanceTo(friend) < TETHER && this.hasLineOfSight(friend);
            if (near && this.entityData.get(OTHER) != friend.getId()) this.playSound(Content.GOLD_TETHER.get(), 1, 1);
            this.setArms(0);
            this.entityData.set(OTHER, near ? friend.getId() : -1);
            if (near) this.nourish(friend);
        } else if (this.armCount() == 0) this.entityData.set(OTHER, -1);
    }

    private void nourish(LivingEntity friend) {
        if (friend.isOnFire()) friend.clearFire();
        Surge.give(friend, Surge.TIED);
        if (this.tickCount % 20 == 0 && !(friend instanceof NickelMob)) friend.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true), this);
        if (this.tickCount % 8 != 0) return;
        if (friend.getHealth() < friend.getMaxHealth()) friend.heal(1);
        if (friend instanceof Player player) {
            FoodData food = player.getFoodData();
            if (food.needsFood()) food.setFoodLevel(food.getFoodLevel() + 1);
            if (food.getSaturationLevel() < food.getFoodLevel()) food.setSaturation(Math.min(food.getSaturationLevel() + 2, food.getFoodLevel()));
        }
    }

    /** Floats next to its friend, a little above and behind them. */
    private void tend(LivingEntity friend) {
        this.getLookControl().setLookAt(friend, 20, 60);
        double distance = this.distanceTo(friend);
        this.hover().setAltitude(friend.getY() + 1.6);
        if (distance > 7 || !this.hasLineOfSight(friend)) Footwork.approach(this, friend, 1.3);
        else {
            Vec3 place = friend.position().add(Vec3.directionFromRotation(0, friend.yBodyRot + 130).scale(2.2)), way = place.subtract(this.position()).multiply(1, 0, 1);
            this.glide(way.normalize(), Math.min(way.length() * 0.5, 1.4));
        }
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.companion != null) {
            this.fightTicks = 0;
            this.tend(this.companion);
            return;
        }
        this.watch(target);
        Vec3 way = target.position().subtract(this.position()).multiply(1, 0, 1);
        if (Bond.stays(this)) {
            Vec3 home = Bond.of(this).post().getBottomCenter().subtract(this.position()).multiply(1, 0, 1);
            this.glide(home.normalize(), Math.min(home.length() * 0.6, 1));
            if (way.length() > STRIKE || !sees) {
                this.setArms(Math.min(this.armCount(), 1));
                return;
            }
        } else {
            this.hover().setAltitude(target.getY() + target.getBbHeight() + 1.7);
            if (way.length() > 8 || !sees) {
                Footwork.approach(this, target, 1.2);
                this.setArms(Math.min(this.armCount(), 1));
                return;
            }
            // Wobbles about above the target instead of sitting still.
            double angle = this.tickCount * 0.07;
            way = way.add(Math.cos(angle) * 0.9, 0, Math.sin(angle * 1.3) * 0.9);
            this.glide(way.normalize(), Math.min(way.length() * 0.6, 1.3));
        }
        this.entityData.set(OTHER, target.getId());
        this.fightTicks++;
        if (this.fightTicks % GROW == 1 && this.armCount() < MAX_ARMS) {
            this.setArms(this.armCount() + 1);
            this.playSound(Content.GOLD_TETHER.get(), 0.8F, 1 + this.armCount() * 0.1F);
        }
        if (--this.nextStrike == -REACH_DOWN) this.land(target);
        if (this.nextStrike < -REACH_DOWN) this.nextStrike = INTERVAL - REACH_DOWN + this.random.nextInt(4) + (MAX_ARMS - this.armCount()) * 3;
        if (this.nextStrike != 0) return;
        if (this.canReach(target) && this.fightTicks > 12) {
            this.entityData.set(ARMS, this.entityData.get(ARMS) + 8);
            this.playSound(Content.GOLD_LASH.get(), 0.9F, 0.9F + this.random.nextFloat() * 0.3F);
        } else this.nextStrike = 4;
    }

    /** With a friend to look after it does not go anywhere, and without one it strikes whoever comes close. */
    @Override
    public boolean keepsPost() {
        return this.companion != null;
    }

    private boolean canReach(LivingEntity target) {
        return Combat.center(target).distanceTo(this.position()) < STRIKE && this.hasLineOfSight(target);
    }

    private void land(LivingEntity target) {
        if (this.armCount() == 0 || !this.canReach(target)) return;
        if (Combat.scorch(target, this, this, DAMAGE, 2)) {
            Vec3 at = Combat.center(target);
            ((ServerLevel) this.level()).sendParticles(Glint.flame(Metal.GOLD, 1), at.x, at.y, at.z, 12, 0.2, 0.3, 0.2, 0.06);
        }
    }

    private void setArms(int count) {
        if (this.armCount() != count) this.entityData.set(ARMS, this.entityData.get(ARMS) & ~7 | count);
    }

    @Override
    public void standDown() {
        super.standDown();
        this.fightTicks = 0;
        this.setArms(0);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
    }

    @Override
    protected void show() {
        int strikes = this.entityData.get(ARMS) >> 3;
        for (int i = 0; i < MAX_ARMS; i++) this.struck[i]++;
        if (strikes != this.seenStrikes && this.armCount() > 0) this.struck[strikes % this.armCount()] = 0;
        this.seenStrikes = strikes;
        this.tether.tick(this.armCount() == 0 && this.other() != null ? 1 : 0);
        for (int i = 0; i < MAX_ARMS; i++) this.arms[i].tick(i < this.armCount() ? 1 : 0);
    }

    @Override
    protected float spinSpeed() {
        return 1.35F;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Entity other = this.other();
        AABB box = super.getBoundingBoxForCulling().inflate(2);
        return other == null ? box : box.minmax(other.getBoundingBox());
    }

    /** Stays with its friend when there is no fight. One that was told to stay or to wander does not run after anyone. */
    private class TendGoal extends Goal {
        TendGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Bond bond = Bond.of(GoldBlaze.this);
            return GoldBlaze.this.companion != null && (bond == null || bond.order() == Bond.Order.FOLLOW);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            GoldBlaze.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (GoldBlaze.this.companion != null) GoldBlaze.this.tend(GoldBlaze.this.companion);
        }
    }
}
