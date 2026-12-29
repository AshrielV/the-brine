package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/** The part of a {@link Bastion} that others can run into and hit. All that it knows it asks the pylon that it is in. Its walls are parts, as the game finds those no matter how large they are. */
public class BastionWalls extends Entity {
    private final Side[] sides = new Side[6];
    /** Ticks for which nobody has needed it. */
    private int useless;

    public BastionWalls(EntityType<? extends BastionWalls> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        for (Direction side : Direction.values()) this.sides[side.ordinal()] = new Side(this, side);
        // Its parts have the numbers after its own, on both sides.
        this.setId(ENTITY_COUNTER.getAndAdd(this.sides.length + 1) + 1);
    }

    BastionWalls(ServerLevel level, Vec3 middle) {
        this(Content.BASTION_WALLS.get(), level);
        this.setPos(middle);
        this.arrange();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.sides.length; i++) if (this.sides[i] != null) this.sides[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.sides;
    }

    @Nullable
    private Bastion bastion() {
        Pylon pylon = this.level().isLoaded(this.blockPosition()) ? Pylon.at(this.level(), this.blockPosition()) : null;
        return pylon != null && pylon.job() instanceof Bastion bastion ? bastion : null;
    }

    private void arrange() {
        for (Side side : this.sides) side.arrange();
    }

    @Override
    public void tick() {
        super.tick();
        Bastion bastion = this.bastion();
        if (!this.level().isClientSide) {
            this.useless = bastion != null && bastion.owns(this) ? 0 : this.useless + 1;
            if (this.useless > 2) {
                this.discard();
                return;
            }
        }
        this.arrange();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    /** One of the six. */
    public static final class Side extends PartEntity<BastionWalls> implements Barrier {
        private final Direction side;

        private Side(BastionWalls parent, Direction side) {
            super(parent);
            this.side = side;
            this.noPhysics = true;
            this.setNoGravity(true);
        }

        private void arrange() {
            Bastion bastion = this.getParent().bastion();
            if (bastion == null) return;
            AABB wall = bastion.cube().wall(this.side);
            Vec3 middle = wall.getCenter();
            this.setPosRaw(middle.x, middle.y, middle.z);
            this.setOldPosAndRot();
            this.setBoundingBox(wall);
        }

        @Nullable
        private Bastion standing() {
            Bastion bastion = this.getParent().isRemoved() ? null : this.getParent().bastion();
            return bastion != null && bastion.stands(this.side) ? bastion : null;
        }

        @Override
        public boolean stops(Entity entity) {
            Bastion bastion = this.standing();
            return bastion != null && bastion.cube().isThere(this.side, entity.getBoundingBox()) && bastion.stops(entity);
        }

        @Override
        public boolean canBeCollidedWith() {
            return this.standing() != null;
        }

        /** Only for those who cannot get through. The game asks this about whatever its player looks at. */
        @Override
        public boolean isPickable() {
            Player viewer = this.level().isClientSide ? ForceField.viewer.get() : null;
            Bastion bastion = viewer == null ? null : this.standing();
            if (bastion == null || !bastion.stops(viewer)) return false;
            Vec3 at = this.spot(viewer);
            return at != null && bastion.cube().isThere(this.side, at);
        }

        /** Where somebody looks at it, or null. */
        @Nullable
        private Vec3 spot(Entity viewer) {
            Vec3 eyes = viewer.getEyePosition();
            return this.getBoundingBox().clip(eyes, eyes.add(viewer.getViewVector(1).scale(8))).orElse(null);
        }

        /** The pylon itself looks after shots and explosions. */
        @Override
        public boolean canBeHitByProjectile() {
            return false;
        }

        @Override
        public boolean ignoreExplosion(Explosion explosion) {
            return true;
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            Entity attacker = source.getEntity();
            Bastion bastion = this.standing();
            if (!(this.level() instanceof ServerLevel level) || bastion == null || attacker == null || attacker != source.getDirectEntity() || source.is(DamageTypeTags.IS_EXPLOSION) || !bastion.stops(attacker)) return false;
            Vec3 at = this.spot(attacker);
            if (at == null) at = bastion.cube().nearest(this.side, attacker.getEyePosition());
            if (at == null) return false;
            bastion.strike(level, this.side, amount, at);
            return true;
        }

        @Override
        public void push(double x, double y, double z) {
        }

        @Override
        public boolean is(Entity entity) {
            return this == entity || this.getParent() == entity;
        }

        @Override
        public PushReaction getPistonPushReaction() {
            return PushReaction.IGNORE;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {
        }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {
        }
    }
}
