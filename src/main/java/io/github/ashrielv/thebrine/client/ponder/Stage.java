package io.github.ashrielv.thebrine.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder.WorldInstructions;
import io.github.ashrielv.thebrine.metal.ChargeThrower;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import io.netty.buffer.Unpooled;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Consumer;

/** A scene and what our own blocks and blazes do in it. There is no server that tells them what to do, so this tells them the same in its place. */
final class Stage {
    /** Ticks that a small fire charge of a turret needs to get ready, and between two of them. */
    private static final int LOAD = 20, GAP = 11;

    final CreateSceneBuilder scene;
    final SceneBuildingUtil util;

    Stage(SceneBuilder builder, SceneBuildingUtil util, String id, String title, int wide) {
        this.scene = new CreateSceneBuilder(builder);
        this.util = util;
        this.scene.title(id, title);
        this.scene.configureBasePlate(0, 0, wide);
        this.scene.showBasePlate();
        this.scene.idle(10);
    }

    // Everything

    WorldInstructions world() {
        return this.scene.world();
    }

    void idle(int ticks) {
        this.scene.idle(ticks);
    }

    void act(Consumer<PonderLevel> action) {
        this.scene.addInstruction(scene -> action.accept(scene.getWorld()));
    }

    /** Explains something, and waits until one has read that. */
    void say(int ticks, Vec3 at, String text) {
        this.note(ticks, at, text);
        this.idle(ticks + 10);
    }

    /** The same while something else goes on. */
    void note(int ticks, Vec3 at, String text) {
        this.scene.overlay().showText(ticks).text(text).pointAt(at).placeNearTarget().attachKeyFrame();
    }

    InputElementBuilder click(Vec3 at, int ticks) {
        return this.scene.overlay().showControls(at, Pointing.DOWN, ticks).rightClick();
    }

    <T extends Comparable<T>> void set(BlockPos pos, Property<T> property, T value) {
        this.world().modifyBlock(pos, state -> state.setValue(property, value), false);
    }

    void lever(BlockPos pos, boolean on) {
        this.set(pos, LeverBlock.POWERED, on);
        if (on) this.scene.effects().indicateRedstone(pos);
    }

    void burst(ParticleOptions particle, Vec3 at, int count, double wide, double speed) {
        this.act(level -> {
            RandomSource random = level.random;
            for (int i = 0; i < count; i++) level.addParticle(particle, at.x + random.nextGaussian() * wide, at.y + random.nextGaussian() * wide, at.z + random.nextGaussian() * wide, random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
        });
    }

    // Mobs

    /** @param yaw where it looks, as in the game: 180 is north, which is toward the reader */
    ElementLink<EntityElement> mob(EntityType<?> type, Vec3 at, float yaw, Consumer<Entity> more) {
        return this.world().createEntity(level -> {
            Entity mob = type.create(level);
            mob.moveTo(at.x, at.y, at.z, yaw, 0);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            if (mob instanceof LivingEntity living) {
                living.yBodyRotO = yaw;
                living.yHeadRotO = yaw;
            }
            more.accept(mob);
            return mob;
        });
    }

    ElementLink<EntityElement> mob(EntityType<?> type, Vec3 at, float yaw) {
        return this.mob(type, at, yaw, mob -> {
        });
    }

    void glide(ElementLink<EntityElement> mob, Vec3 way, int ticks) {
        for (int i = 0; i < ticks; i++) {
            this.world().modifyEntity(mob, one -> one.setPos(one.position().add(way.scale(1.0 / ticks))));
            this.idle(1);
        }
    }

    void remove(ElementLink<EntityElement> mob) {
        this.world().modifyEntity(mob, Entity::discard);
    }

    void hit(ElementLink<EntityElement> mob, Vec3 at) {
        this.world().modifyEntity(mob, one -> {
            if (one instanceof LivingEntity living) living.hurtTime = living.hurtDuration = 10;
        });
        this.burst(ParticleTypes.FLAME, at, 10, 0.2, 0.04);
    }

    void defeat(ElementLink<EntityElement> mob, Vec3 at) {
        this.remove(mob);
        this.burst(ParticleTypes.POOF, at, 16, 0.3, 0.03);
    }

    // Pylons

    private void pylon(BlockPos pos, Consumer<Pylon> action) {
        this.act(level -> {
            Pylon pylon = Pylon.at(level, pos);
            if (pylon != null) action.accept(pylon);
        });
    }

    void occupy(BlockPos pos, EntityType<?> blaze) {
        this.set(pos, BlazePylon.OCCUPIED, true);
        this.pylon(pos, pylon -> pylon.take(soul(blaze)));
    }

    private static Soul soul(EntityType<?> type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(type).toString());
        return Soul.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    void open(BlockPos pos, boolean open) {
        this.set(pos, BlazePylon.OPEN, open);
    }

    /** It bumps its head into the lid. */
    void complain(BlockPos pos) {
        this.act(level -> level.getBlockState(pos).triggerEvent(level, pos, BlazePylon.COMPLAINT, 0));
    }

    void fuel(BlockPos pos, boolean fueled) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Fueled", fueled);
        this.pylon(pos, pylon -> pylon.loadLook(tag));
    }

    private static void tell(PylonJob job, PonderLevel level, Consumer<RegistryFriendlyByteBuf> news) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        news.accept(buffer);
        job.read(buffer);
    }

    private void volley(BlockPos pos, int count, int ticks, int fired, Vec3 aim) {
        this.pylon(pos, pylon -> {
            if (pylon.job() != null) tell(pylon.job(), (PonderLevel) pylon.level(), buffer -> {
                buffer.writeBoolean(true);
                buffer.writeByte(count);
                buffer.writeVarInt(ticks + 1);
                buffer.writeByte(fired);
                buffer.writeVector3f(aim.toVector3f());
            });
        });
    }

    /** An ordinary blaze lets fire charges grow above its cage and throws them at somebody. */
    void shoot(BlockPos pos, int count, ElementLink<EntityElement> target, Vec3 there) {
        Vec3 from = Vec3.atLowerCornerOf(pos).add(0.5, 1.62, 0.5), aim = there.subtract(from).normalize(), side = new Vec3(-aim.z, 0, aim.x).normalize();
        this.volley(pos, count, 0, 0, aim);
        this.idle(LOAD);
        for (int i = 0; i < count; i++) {
            Vec3 start = count == 1 ? from : from.add(side.scale((i - 1) * 0.42)).add(0, i == 1 ? 0.06 : -0.2, 0);
            this.volley(pos, count, LOAD + i * GAP, i + 1, aim);
            this.fly(EntityType.SMALL_FIREBALL, start, there, 8, target);
            this.idle(GAP - 8);
        }
        this.volley(pos, count, -1, count, aim);
    }

    /** From one place to another in so many ticks, and whoever is there gets it. */
    void fly(EntityType<?> kind, Vec3 from, Vec3 to, int ticks, ElementLink<EntityElement> target) {
        Vec3 way = to.subtract(from);
        ElementLink<EntityElement> shot = this.world().createEntity(level -> {
            Entity one = kind.create(level);
            one.moveTo(from.x, from.y, from.z, 0, 0);
            return one;
        });
        for (int i = 1; i <= ticks; i++) {
            Vec3 at = from.add(way.scale((double) i / ticks));
            this.idle(1);
            this.world().modifyEntity(shot, one -> {
                one.setDeltaMovement(Vec3.ZERO);
                one.setPos(at);
            });
        }
        this.remove(shot);
        if (target != null) this.hit(target, to);
    }

    /** Lets one of lead whirl its rods all the time, or leave them in its cage. */
    void whirl(BlockPos pos, boolean on) {
        this.pylon(pos, pylon -> {
            if (pylon.job() != null) tell(pylon.job(), (PonderLevel) pylon.level(), buffer -> {
                buffer.writeBoolean(on);
                buffer.writeBoolean(true);
                buffer.writeByte(-1);
                buffer.writeByte(-1);
                buffer.writeVarInt(0);
                buffer.writeVector3f(new Vector3f(0, 0, -1));
            });
        });
    }

    // Prisms

    /** The blaze flies up into its prism, or back into its cage. */
    void rise(BlockPos pos, Mount mount, boolean up) {
        this.pylon(pos, pylon -> tell(pylon, up));
        BlockPos chamber = pos.relative(mount.top());
        if (up) this.open(pos, true);
        this.idle(up ? Ascent.LIT : Ascent.TOP - Ascent.LIT);
        for (BlockPos part : List.of(chamber, chamber.relative(mount.top()))) this.set(part, BlazePrism.LIT, up);
        this.idle(up ? Ascent.TOP - Ascent.LIT + 4 : Ascent.LIT);
        if (up) this.power(pos, false, 0);
        else this.open(pos, false);
    }

    /** A blaze comes through a pipe into this prism, or leaves it again. Its pylon is opened as well. */
    void visit(BlockPos chamber, EntityType<?> blaze, boolean up, BlockPos... pylons) {
        for (BlockPos pos : pylons) {
            this.pylon(pos, pylon -> tell(pylon, up));
            if (up) this.open(pos, true);
        }
        this.act(level -> {
            if (!(level.getBlockEntity(chamber) instanceof PrismEntity prism)) return;
            Pylon guest = prism.guest().pylon();
            if (up && guest.soul() == null) guest.take(soul(blaze));
            tell(guest, up);
        });
        this.idle(Ascent.TOP + 4);
        if (!up) for (BlockPos pos : pylons) this.open(pos, false);
    }

    private static void tell(Pylon pylon, boolean up) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), pylon.level().registryAccess(), ConnectionType.NEOFORGE);
        buffer.writeByte(pylon.ascent().ticks());
        buffer.writeBoolean(up);
        pylon.ascent().read(buffer);
    }

    /**
     * Tells an ordinary blaze in a prism what it does.
     *
     * @param large whether it lets a large fireball grow from now on
     * @param shots how many small ones it has just thrown
     */
    void power(BlockPos pos, boolean large, int shots) {
        this.pylon(pos, pylon -> {
            if (pylon.power() instanceof ChargeThrower thrower) tell(thrower, (PonderLevel) pylon.level(), buffer -> {
                buffer.writeVarInt(large ? 1 : 0);
                buffer.writeVarInt(thrower.shots() + shots);
            });
        });
    }

    // Fluids

    /** Any molten metal that somebody has, and lava without that. The first one of these that there is. */
    static Metal molten(Metal... metals) {
        for (Metal metal : metals) if (source(metal) != null) return metal;
        for (Metal metal : Metal.values()) if (source(metal) != null) return metal;
        return null;
    }

    static Fluid source(Metal metal) {
        return BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.defaultFluidState().isSource() && metal.is(fluid.defaultFluidState()) && !fluid.getBucket().getDefaultInstance().isEmpty()).findFirst().orElse(null);
    }

    static BlockState pool(Metal metal) {
        return source(metal).defaultFluidState().createLegacyBlock();
    }
}
