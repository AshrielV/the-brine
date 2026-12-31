package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Gyro;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.mixin.LivingEntityAccessor;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

/** Whirls its rods around the pylon as soon as somebody comes close, or all the time. If it is fueled it does something else: it raises one of them over the pylon until it glows, and hurls it at somebody far away. */
public final class LeadTurret extends Turret {
    public static final int ARMS = 4;
    /** How close they have to come for the whirl, and how far away the rods find them. */
    private static final double NEAR = 5, RANGE = 72;
    /** Where the middle of the whirl is, and where the rod that it throws, if the pylon stands on the ground. */
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.55, 0.5);
    public static final Vec3 ROD = new Vec3(0.5, 1.6, 0.5);
    /** All of the pylon is closer to its middle than this, at the height of the whirl. */
    private static final double EDGE = 0.8;
    /** How far the whirl leans over at most, in radians. More would take the rods through the ground. */
    private static final double LEAN = 0.38;
    private static final int LINGER = 30, REST = 60, WAIT = 100;
    /** Ticks until there is a new rod for the one that it has thrown. */
    private static final int REGROW = 34;

    private final Spinner spinner = new Spinner(0.0045F, 0.34F);
    private boolean spinning, always;
    /** Which way the rods whirl. By default like a right hand whose thumb points out of the top of the cage, and against the ship while they turn it. */
    private int way = -1;
    /** Where its face should point in the world, or null if it only keeps the ship from tilting. */
    @Nullable
    private Direction toward;
    private Vec3 aim = new Vec3(0, 0, -1), aimO = this.aim, told = this.aim;
    private int sinceThrown = REGROW;
    private float out, outO;
    private final Fade steady = new Fade(0.04F, 0);
    // Only on servers.
    private int unseen = LINGER, rest, waiting;

    /** The signal that decides how strong the gyroscope is, only on servers. */
    private int felt;
    private final RedstoneInput input = new RedstoneInput(() -> this.felt);

    public LeadTurret(Pylon pylon) {
        super(pylon);
    }

    /** Whether it whirls all the time, and not only if there is somebody to hit. */
    public void setAlways(boolean always) {
        if (this.always != always) this.spread();
        this.always = always;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 from = this.outside(level, this.place(fueled || this.ticks >= 0 ? ROD : MIDDLE));
        LeadBlaze self = this.self(level, LeadBlaze.class, from);
        if (self == null) return false;
        if (fueled || this.ticks >= 0) {
            this.spin(this.always);
            this.look(level, from, RANGE);
            this.hurl(level, self, from, fueled);
        } else {
            // The brazier is in the way of its eyes, so it does not look, but feels who is there.
            Vec3 near = this.mount().way(new Vec3(NEAR, 2.5, NEAR));
            if (level.getGameTime() % 4 == 0) this.unseen = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(Math.abs(near.x), Math.abs(near.y), Math.abs(near.z)), this::isAfter).stream().anyMatch(one -> one.distanceToSqr(from) < NEAR * NEAR && this.reaches(level, one)) ? 0 : this.unseen + 4;
            this.spin(this.always || this.unseen < LINGER && (this.unseen == 0 || this.spinning));
        }
        this.steer(level, fueled);
        this.spinner.tick(this.spinning, this.way);
        if (this.spinner.pace() > 0) this.whirl(level, self);
        return this.spinning || this.spinner.pace() > 0 || this.ticks >= 0;
    }

    /** Holds the ship, and turns it if the signal comes from one of the sides. What the rods look like has nothing to do with how hard that is. */
    private void steer(ServerLevel level, boolean fueled) {
        Direction toward = null;
        int way = -1;
        if (this.always && SubLevels.isOn(level, this.pos())) {
            Direction top = this.mount().top();
            int power = Math.max(this.signal(level, top), this.signal(level, top.getOpposite()));
            // From above or below it only holds the ship, whatever the sides say.
            if (power == 0) for (Direction side : Direction.values()) {
                int signal = side.getAxis() == top.getAxis() ? 0 : this.signal(level, side);
                if (signal > power || signal > 0 && signal == power && side == this.toward) {
                    power = signal;
                    toward = side;
                }
            }
            this.felt = power;
            power = this.input.get();
            int turns = Gyro.steady(level, this.pos(), this.mount(), toward, this.way, (fueled ? Config.PYLON_GYROSCOPE_FUELED : Config.PYLON_GYROSCOPE).get() * power / 15);
            if (toward != null) way = turns == 0 ? this.way : turns;
        }
        if (toward == this.toward && way == this.way) return;
        this.toward = toward;
        this.way = way;
        this.spread();
    }

    /** How strongly it turns or holds its ship. Which way it does that is still up to the sides that the signals come from. */
    public RedstoneInput input() {
        return this.input;
    }

    private int signal(ServerLevel level, Direction side) {
        return level.getSignal(this.pos().relative(side), side);
    }

    /** Where in the world it tries to point its face right now, or null if that does not matter to it. */
    @Nullable
    public Direction toward() {
        return this.toward;
    }

    private void spin(boolean spinning) {
        if (this.spinning == spinning) return;
        this.spinning = spinning;
        this.spread();
    }

    /** Where somebody is, seen from the middle of the whirl, as if the pylon stood on the ground. */
    private Vec3 around(ServerLevel level, LivingEntity entity) {
        return this.mount().placeBack(this.inside(level, Combat.center(entity))).subtract(MIDDLE);
    }

    /** Whether there is no wall between the edge of the pylon and somebody. */
    private boolean reaches(ServerLevel level, LivingEntity entity) {
        Vec3 way = this.around(level, entity).multiply(1, 0, 1);
        return way.length() < EDGE || this.sees(level, this.outside(level, this.place(MIDDLE.add(way.normalize().scale(EDGE)))), Combat.center(entity));
    }

    /** How far from the middle its rods are, in pixels. They have to get past the open cage. */
    public static float armRadius(float pace) {
        return Mth.lerp(pace, 19, 27);
    }

    /** Like the whirl of one that is free, only around a block, which does not have to be upright. */
    private void whirl(ServerLevel level, LeadBlaze self) {
        float pace = this.spinner.pace();
        Vec3 middle = this.outside(level, this.place(MIDDLE));
        if (Mth.floor(this.spinner.angle(1) / Mth.PI) != Mth.floor(this.spinner.angle(0) / Mth.PI)) play(level, middle, Content.LEAD_WHIRL.get(), 0.35F + pace * 0.5F, 0.6F + pace * 0.6F);
        // The rods have to be out first.
        if (pace < 0.12F) return;
        float damage = (float) self.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double reach = (armRadius(pace) + 4) / 16 + 0.15;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(reach + 0.5), this::isAfter)) {
            Vec3 at = this.around(level, entity), half = this.mount().wayBack(new Vec3(entity.getBbWidth() / 2, entity.getBbHeight() / 2, entity.getBbWidth() / 2));
            // On a wall it meets them from the side.
            double distance = at.horizontalDistance(), radius = distance < 0.01 ? Math.abs(half.x) : distance / Math.hypot(at.x / half.x, at.z / half.z);
            if (distance - radius > reach || Math.abs(at.y) > Math.abs(half.y) + 0.4) continue;
            double bearing = Mth.atan2(at.z, at.x), wide = distance <= radius ? Math.PI : Math.asin(radius / distance);
            for (int arm = 0; arm < ARMS; arm++) {
                double ahead = Mth.positiveModulo((bearing - this.spinner.from() - arm * Mth.TWO_PI / ARMS) * Math.signum(this.spinner.speed()) + wide, Mth.TWO_PI) - wide;
                if (ahead > Math.abs(this.spinner.speed()) + wide) continue;
                if (this.reaches(level, entity)) this.smack(level, self, entity, damage);
                break;
            }
        }
    }

    private void smack(ServerLevel level, LeadBlaze self, LivingEntity entity, float damage) {
        Vec3 movement = entity.getDeltaMovement(), away = this.around(level, entity).multiply(1, 0, 1).normalize();
        // Along with the rod that hits them.
        Vec3 along = this.outside(level, this.place(MIDDLE.add(-away.z, 0, away.x))).subtract(this.outside(level, this.place(MIDDLE))).scale(Math.signum(this.spinner.speed()));
        // Mobs that die of it leave the same as if a player had done it.
        if (entity instanceof Mob) {
            entity.setLastHurtByPlayer(FakePlayerFactory.getMinecraft(level));
            ((LivingEntityAccessor) entity).theBrine$setLastHurtByPlayerTime(100);
        }
        if (!entity.hurt(self.damageSources().mobAttack(self), damage)) return;
        entity.setDeltaMovement(movement.multiply(0.5, 1, 0.5).add(along.scale(0.16)).add(0, 0.04, 0));
        entity.hurtMarked = true;
        play(level, Combat.center(entity), Content.LEAD_SMACK.get(), 0.9F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    /** Raises a rod as soon as there is somebody to throw it at. If they are gone when it is hot, it waits for the next one. */
    private void hurl(ServerLevel level, LeadBlaze self, Vec3 from, boolean fueled) {
        LivingEntity target = this.target();
        this.follow(target);
        if (this.rest > 0) this.rest--;
        if (this.ticks < 0) {
            if (target == null || this.rest > 0 || !fueled) return;
            this.ticks = this.waiting = 0;
            this.spread();
        }
        if (this.ticks == LeadBlaze.HURL - 1 && target == null) {
            if (++this.waiting > WAIT || !fueled) this.stop();
            return;
        }
        this.ticks++;
        if (target != null && this.ticks < LeadBlaze.HURL) this.point(level, Combat.center(target).subtract(from).normalize());
        if (this.ticks == 1) play(level, from, Content.LEAD_RAISE.get(), 1, 1);
        if (this.ticks >= LeadBlaze.RAISED && this.ticks < LeadBlaze.HOT && this.ticks % 4 == 0) play(level, from, Content.LEAD_RATTLE.get(), 0.7F, 0.7F + 0.8F * (this.ticks - LeadBlaze.RAISED) / (LeadBlaze.HOT - LeadBlaze.RAISED));
        if (this.ticks == LeadBlaze.HURL && target != null) {
            level.addFreshEntity(new HurledRod(self, from, this.ahead(level, from, target, distance -> distance / HurledRod.SPEED).subtract(from).normalize()));
            play(level, from, Content.LEAD_HURL.get(), 1.5F, 1);
            this.spread();
        }
        if (this.ticks >= LeadBlaze.HURL_END) this.stop();
    }

    private void stop() {
        this.ticks = -1;
        this.rest = REST;
        this.spread();
    }

    private void point(ServerLevel level, Vec3 way) {
        this.aim = this.turnInside(level, way);
        if ((level.getGameTime() & 1) != 0 || this.aim.distanceToSqr(this.told) < 0.0004) return;
        this.told = this.aim;
        this.spread();
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.lookAway();
        this.unseen = LINGER;
        this.spin(false);
        if (this.toward != null) this.spread();
        this.toward = null;
        this.spinner.tick(false);
        if (this.ticks >= 0) this.stop();
        return this.spinner.pace() > 0;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(this.spinning);
        buffer.writeBoolean(this.always);
        buffer.writeByte(this.way);
        buffer.writeByte(this.toward == null ? -1 : this.toward.get3DDataValue());
        this.writeTicks(buffer);
        buffer.writeVector3f(this.aim.toVector3f());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.spinning = buffer.readBoolean();
        this.always = buffer.readBoolean();
        this.way = buffer.readByte();
        int toward = buffer.readByte();
        this.toward = toward < 0 ? null : Direction.from3DDataValue(toward);
        int before = this.ticks;
        this.readTicks(buffer);
        this.told = new Vec3(buffer.readVector3f());
        if (this.ticks >= LeadBlaze.HURL && before < LeadBlaze.HURL) this.sinceThrown = 0;
        if (this.ticks >= 0 && before < 0) this.aim = this.aimO = this.told;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.spinner.tick(this.spinning, this.way);
        this.steady.tick(this.spinning && this.always ? 1 : 0);
        this.outO = this.out;
        this.out = Mth.approach(this.out, this.spinning ? 1 : 0, 0.07F);
        // It is gone when the server says so.
        if (this.ticks >= 0 && this.ticks != LeadBlaze.HURL - 1) this.ticks++;
        if (this.sinceThrown < REGROW && this.ticks < 0) this.sinceThrown++;
        this.aimO = this.aim;
        this.aim = this.aim.lerp(this.told, 0.4);
    }

    /** How far the rods have come out for the whirl, from 0 to 1. */
    public float out(float partialTick) {
        return Mth.lerp(partialTick, this.outO, this.out);
    }

    /** What its rods whirl around, seen from a pylon that stands on the ground. On a ship that leans over they lean to where the pylon should point. */
    public Vec3 axis(float partialTick) {
        Vec3 up = new Vec3(0, 1, 0);
        float steady = (float) Mth.smoothstep(this.steady.get(partialTick)) * this.spinner.pace();
        if (steady <= 0 || this.pylonLevel() == null) return up;
        Vec3 wish = this.mount().wayBack(Gyro.wish(this.pylonLevel(), this.pos(), this.mount().way(up), partialTick)), side = wish.multiply(1, 0, 1);
        double angle = Math.atan2(side.length(), wish.y);
        if (angle < 0.001) return up;
        // Upside down there is no side that is better than the others.
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        double lean = Math.min(angle, LEAN) * steady;
        return up.scale(Math.cos(lean)).add(side.scale(Math.sin(lean)));
    }

    public Spinner spinner() {
        return this.spinner;
    }

    /** While it waits for somebody to throw it at, it goes no further. */
    @Override
    public float ticks(float partialTick) {
        return this.ticks == LeadBlaze.HURL - 1 ? this.ticks : super.ticks(partialTick);
    }

    /** How much there is of the rod that it throws, from 0 to 1. */
    public float grown(float partialTick) {
        return this.sinceThrown >= REGROW ? 1 : this.ticks >= 0 ? 0 : (this.sinceThrown + partialTick) / REGROW;
    }

    public Vec3 aim(float partialTick) {
        return this.aimO.lerp(this.aim, partialTick);
    }

    @Override
    public AABB extent() {
        return this.mount().box(new AABB(-1.6, -0.2, -1.6, 2.6, 2.6, 2.6));
    }
}
