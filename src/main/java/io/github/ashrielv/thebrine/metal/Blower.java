package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Air;
import io.github.ashrielv.thebrine.compat.Cushion;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.mixin.HangTimeAccessor;
import io.github.ashrielv.thebrine.pet.Pylon;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A blaze of aluminum. Its rods are a fan that pushes everybody away or pulls them in, like the nozzle of Create on a fan at 256 RPM, and three times as far and as hard if it is fueled. */
public final class Blower extends CagedBlaze {
    /** Where all of the wind comes from, and where it leaves the cage. */
    private static final Vec3 HEART = new Vec3(0.5, 1, 0.5), MOUTH = new Vec3(0.5, 1.25, 0.5);
    private static final int MORE = 3, LOOK = 5, MOST = 15;
    /** What Create divides the distance by, and how close somebody can be pulled. */
    private static final float WEIGHT = 32, ITEM_WEIGHT = 128, CLOSE = 1.5F;
    /** Nobody gets any faster than that in blocks per tick, or servers would put players back where they were. */
    private static final double FASTEST = 6;

    private boolean blows, strong, pulls;
    /** The redstone signal, and how hard it blows because of that and of the air around it: 1 is all it can do on the ground. */
    private int signal = MOST;
    private float force = 1;
    private float pushReach = 20, pullReach = 20;
    private final Set<Entity> caught = new HashSet<>();
    // Only on clients.
    private final Spinner fan = new Spinner(0.035F, 1);
    private float flow, flowO, turned, turnedO;

    public Blower(Pylon pylon) {
        super(pylon);
    }

    /** @param pulls whether it pulls, and does not push */
    public void set(boolean pulls, float pushReach, float pullReach) {
        this.pushReach = pushReach;
        this.pullReach = pullReach;
        if (this.pulls == pulls) return;
        this.pulls = pulls;
        this.spread();
    }

    /** @param signal from 0 to 15 */
    public void setSignal(int signal) {
        this.signal = signal;
    }

    public float reach() {
        return (this.pulls ? this.pullReach : this.pushReach) * (this.strong ? MORE : 1);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!this.blows || this.strong != fueled) {
            this.blows = true;
            this.strong = fueled;
            this.spread();
        }
        float force = this.signal / (float) MOST * Air.pressure(level, this.outside(level, this.place(HEART)));
        // On its way up the air gets thinner little by little, and nobody has to hear of every bit of that.
        if (Math.abs(force - this.force) > 0.01F || force <= 0 != this.force <= 0) {
            this.force = force;
            this.spread();
        }
        this.blow(level);
        Cushion.blow(level, this.pos(), this.mount(), this.strong ? MORE : 1, force, this.pulls);
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.caught.clear();
        if (this.blows) {
            this.blows = false;
            this.spread();
        }
        return false;
    }

    // Everybody around it. Players move on their own computer.

    private void blow(Level level) {
        Vec3 heart = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(HEART)));
        float reach = this.reach();
        if (this.force <= 0) {
            this.caught.clear();
            return;
        }
        if (level.getGameTime() % LOOK == 0) this.look(level, heart, reach);
        this.caught.removeIf(one -> {
            Vec3 way = one.position().subtract(heart);
            double distance = way.length();
            if (!one.isAlive() || one.level() != level || distance > reach || !isLight(one)) return true;
            one.fallDistance = 0;
            if (one instanceof ServerPlayer player) ((HangTimeAccessor) player.connection).the_brine$setHangTime(0);
            boolean moves = one instanceof Player player ? level.isClientSide && player.isLocalPlayer() : !level.isClientSide;
            if (!moves || distance < 0.01 || this.pulls && distance < CLOSE) return false;
            way = way.scale((this.pulls ? -1 : 1) / distance);
            double push = Math.min(this.force * (reach - distance) / (one instanceof ItemEntity ? ITEM_WEIGHT : WEIGHT), FASTEST - one.getDeltaMovement().dot(way));
            if (push <= 0) return false;
            one.setDeltaMovement(one.getDeltaMovement().add(way.scale(push)));
            one.hurtMarked = true;
            return false;
        });
    }

    /** Like a nozzle, it catches those within half of its reach, and lets go of them at the end of it. */
    private void look(Level level, Vec3 heart, float reach) {
        Vec3 mouth = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(MOUTH)));
        this.caught.removeIf(one -> !sees(level, mouth, one));
        for (Entity one : level.getEntities((Entity) null, new AABB(heart, heart).inflate(reach / 2), Blower::isLight)) {
            if (!this.caught.contains(one) && !SubLevels.isOn(level, one.blockPosition()) && sees(level, mouth, one)) this.caught.add(one);
        }
    }

    /** Sneaking helps against it, and so does flying in creative mode. */
    static boolean isLight(Entity one) {
        return !one.isShiftKeyDown() && !one.isPassenger() && !one.isSpectator() && !(one instanceof Player player && player.getAbilities().flying);
    }

    @SuppressWarnings("deprecation")
    private static boolean sees(Level level, Vec3 mouth, Entity one) {
        Vec3 at = one.getBoundingBox().getCenter();
        return level.hasChunksAt(BlockPos.containing(mouth), BlockPos.containing(at)) && level.clip(new ClipContext(at, mouth, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, one)).getType() == HitResult.Type.MISS;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeByte((this.blows ? 1 : 0) | (this.strong ? 2 : 0) | (this.pulls ? 4 : 0));
        buffer.writeFloat(this.pushReach);
        buffer.writeFloat(this.pullReach);
        buffer.writeFloat(this.force);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.read(buffer.readByte());
        this.pushReach = buffer.readFloat();
        this.pullReach = buffer.readFloat();
        this.force = buffer.readFloat();
    }

    private void read(int state) {
        this.blows = (state & 1) != 0;
        this.strong = (state & 2) != 0;
        this.pulls = (state & 4) != 0;
    }

    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveShown(tag, registries);
        tag.putByte("Wind", (byte) ((this.blows ? 1 : 0) | (this.strong ? 2 : 0) | (this.pulls ? 4 : 0)));
        tag.putFloat("Force", this.force);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        if (tag.contains("Wind")) this.read(tag.getByte("Wind"));
        if (tag.contains("Force")) this.force = tag.getFloat("Force");
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.fan.tick(this.blows);
        this.flowO = this.flow;
        this.flow = Mth.approach(this.flow, this.blows ? (this.strong ? 1 : 0.6F) * Math.min(this.force, 1) : 0, 0.04F);
        this.turnedO = this.turned;
        this.turned = Mth.approach(this.turned, this.pulls ? -1 : 1, 0.12F);
        Level level = this.pylonLevel();
        if (level == null) return;
        if (!this.blows) {
            this.caught.clear();
            return;
        }
        this.blow(level);
        float force = Math.min(this.force, 1);
        Vec3 mouth = Vec3.atLowerCornerOf(this.pos()).add(this.place(MOUTH));
        RandomSource random = level.random;
        if ((level.getGameTime() + this.pos().hashCode()) % 7 == 0) level.playLocalSound(mouth.x, mouth.y, mouth.z, Content.ALUMINUM_ROTOR.get(), SoundSource.BLOCKS, (this.strong ? 0.75F : 0.5F) * (0.35F + 0.65F * force), (this.strong ? 1.15F : 0.95F) * (this.pulls ? 0.9F : 1), false);
        if (random.nextFloat() >= force || random.nextInt(this.strong ? 2 : 4) != 0) return;
        Vec3 way = this.mount().way(new Vec3(random.nextGaussian(), Math.abs(random.nextGaussian()), random.nextGaussian()).normalize());
        double away = this.pulls ? 2 + random.nextDouble() * (this.strong ? 7 : 4) : 0.6;
        Vec3 at = mouth.add(way.scale(away)), pace = way.scale(this.pulls ? -away * 0.09 : (this.strong ? 0.75 : 0.4) * (0.4 + 0.6 * force));
        level.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, pace.x, pace.y, pace.z);
        Cushion.raise(level, this.pos(), this.mount(), this.strong ? MORE : 1, this.pulls);
    }

    public Spinner fan() {
        return this.fan;
    }

    /** How much wind there is, from 0 to 1. */
    public float flow(float partialTick) {
        return Mth.lerp(partialTick, this.flowO, this.flow);
    }

    /** From 1, when it pushes, to -1, when it pulls. */
    public float turned(float partialTick) {
        return Mth.lerp(partialTick, this.turnedO, this.turned);
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-2.5, 0, -2.5, 3.5, 4, 3.5));
    }
}
