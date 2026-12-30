package io.github.ashrielv.thebrine.compat;

import com.rekindled.embers.RegistryManager;
import com.rekindled.embers.api.capabilities.EmbersCapabilities;
import com.rekindled.embers.api.power.IEmberCapability;
import com.rekindled.embers.api.power.IEmberPacketReceiver;
import com.rekindled.embers.blockentity.EmberRelayBlockEntity;
import com.rekindled.embers.blockentity.MirrorRelayBlockEntity;
import com.rekindled.embers.compat.sublevel.SubLevelCompat;
import com.rekindled.embers.datagen.EmbersSounds;
import com.rekindled.embers.entity.EmberPacketEntity;
import com.rekindled.embers.power.DefaultEmberCapability;
import com.rekindled.embers.util.CapabilityCompat;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** The ember that flies from one machine of Embers to another. All of this does nothing without that mod. */
public final class EmberLinks {
    public static final boolean LOADED = Embers.LOADED;

    private EmberLinks() {
    }

    /** So that the machines of Embers can put some into a pylon. */
    static void register(RegisterCapabilitiesEvent event) {
        if (LOADED) Inside.register(event);
    }

    /** Whether this pylon keeps ember, and still has room for so much. */
    public static boolean hasRoom(Pylon pylon, double amount) {
        return pylon.job() instanceof EmberCaster caster && caster.ember() + amount <= EmberCaster.CAPACITY;
    }

    /** A packet has got here. Returns whether the pylon takes it. */
    public static boolean receive(Pylon pylon, Entity packet, double amount) {
        if (!(pylon.job() instanceof EmberCaster caster)) return false;
        if (packet.level() instanceof ServerLevel level) Inside.playArrival(level, SubLevels.outside(level, pylon.pos(), Vec3.atLowerCornerOf(pylon.pos()).add(caster.heart())), amount >= 100);
        return true;
    }

    /** Whether packets of ember can be sent there. */
    public static boolean isReceiver(Level level, BlockPos pos) {
        return LOADED && level.isLoaded(pos) && Inside.isReceiver(level.getBlockEntity(pos));
    }

    /** Whether the receiver takes a packet of this size. What is still on its way there counts as well, and that needs its time. */
    public static boolean hasRoom(Level level, BlockPos pos, double amount) {
        return isReceiver(level, pos) && Inside.hasRoom(level, level.getBlockEntity(pos), amount);
    }

    /**
     * Returns the packet, or null if there is none.
     *
     * @param from where it really starts
     * @param up   which way it goes first
     */
    @Nullable
    public static Entity send(ServerLevel level, BlockPos pylon, Vec3 from, Vec3 up, BlockPos to, double amount) {
        return LOADED ? Inside.send(level, pylon, from, up, to, amount) : null;
    }

    /** Keeps it on its way to a receiver that may be on a sub-level that moves. Returns whether it is still flying. */
    public static boolean guide(ServerLevel level, Entity packet, BlockPos to) {
        return LOADED && Inside.guide(level, packet, to);
    }

    public static void playShot(ServerLevel level, Vec3 at, boolean big) {
        if (LOADED) Inside.playShot(level, at, big);
    }

    /** Where it ends up if somebody gives ember to this one. Only if it is a receiver. */
    static BlockEntity last(BlockEntity receiver) {
        return Inside.last(receiver);
    }

    /** Java wants to see the classes of Embers as soon as it loads this one. */
    private static final class Inside {
        static void register(RegisterCapabilitiesEvent event) {
            event.registerBlockEntity(EmbersCapabilities.EMBER_BLOCK_CAPABILITY, Content.PYLON_ENTITY.get(), (entity, side) ->
                    entity instanceof Pylon.Holder holder && holder.pylon().job() instanceof EmberCaster caster ? new Cell(caster) : null);
        }

        static boolean isReceiver(BlockEntity entity) {
            return entity instanceof IEmberPacketReceiver && !(entity instanceof Pylon.Holder holder && !(holder.pylon().job() instanceof EmberCaster));
        }

        /** All packets out of pylons that are still flying, and the receivers that those have thrown them at. */
        private static final Map<EmberPacketEntity, BlockPos> FLYING = new WeakHashMap<>();

        static boolean hasRoom(Level level, BlockEntity entity, double amount) {
            if (!((IEmberPacketReceiver) entity).hasRoomFor(amount)) return false;
            BlockEntity last = last(entity);
            IEmberCapability cell = CapabilityCompat.getCapability(last, EmbersCapabilities.EMBER_CAPABILITY).orElse(null);
            if (cell == null) return true;
            double coming = amount;
            FLYING.keySet().removeIf(Entity::isRemoved);
            for (Map.Entry<EmberPacketEntity, BlockPos> one : FLYING.entrySet()) {
                EmberPacketEntity packet = one.getKey();
                // One that has just arrived stays for another moment.
                if (packet.level() != level || packet.getEntityData().get(EmberPacketEntity.lifetime) <= 2) continue;
                BlockEntity goal = level.isLoaded(one.getValue()) ? level.getBlockEntity(one.getValue()) : null;
                if (goal != null && last(goal) == last) coming += packet.value;
            }
            return cell.getEmber() + coming <= cell.getEmberCapacity();
        }

        /** Where a packet ends up that is thrown at this one: relays only pass it on. */
        private static BlockEntity last(BlockEntity entity) {
            for (int i = 0; i < 16; i++) {
                BlockEntity next = entity instanceof EmberRelayBlockEntity relay ? SubLevelCompat.findReachableLinkedTarget(relay, relay.target, relay.targetSubLevelId, relay.targetPhysicalPosition)
                        : entity instanceof MirrorRelayBlockEntity mirror ? SubLevelCompat.findReachableLinkedTarget(mirror, mirror.target, mirror.targetSubLevelId, mirror.targetPhysicalPosition) : null;
                if (next == null) break;
                entity = next;
            }
            return entity;
        }

        static Entity send(ServerLevel level, BlockPos pylon, Vec3 from, Vec3 up, BlockPos to, double amount) {
            EmberPacketEntity packet = (EmberPacketEntity) RegistryManager.EMBER_PACKET.get().create(level);
            if (packet == null) return null;
            Vec3 there = SubLevels.outside(level, to, Vec3.atCenterOf(to)), way = there.subtract(from).normalize().scale(0.6).add(up.normalize().scale(0.4)).normalize().scale(0.5);
            packet.initCustom(from, there, way.x, way.y, way.z, amount);
            packet.pos = pylon.immutable();
            if (!level.addFreshEntity(packet)) return null;
            FLYING.put(packet, to.immutable());
            return packet;
        }

        /** Packets of Embers can follow a sub-level on their own, but they do not find it on a dedicated server, since they stumble over a class that only clients have. */
        static boolean guide(ServerLevel level, Entity entity, BlockPos to) {
            if (entity.isRemoved() || !level.isLoaded(to) || !(entity instanceof EmberPacketEntity packet)) return false;
            // A relay has sent it on.
            if (packet.trackedTarget != null) return false;
            Vec3 there = SubLevels.outside(level, to, Vec3.atCenterOf(to));
            packet.dest = BlockPos.containing(there);
            // It flies to the middle of a block of the world, which may be this far away from the middle of the receiver.
            if (!SubLevels.isOn(level, to) || packet.position().distanceTo(there) > 0.9) return true;
            packet.affectTileEntity(level.getBlockState(to), level.getBlockEntity(to));
            return false;
        }

        static void playShot(ServerLevel level, Vec3 at, boolean big) {
            level.playSound(null, at.x, at.y, at.z, big ? EmbersSounds.EMBER_EMIT_BIG.get() : EmbersSounds.EMBER_EMIT.get(), SoundSource.BLOCKS, 1, 1);
        }

        static void playArrival(ServerLevel level, Vec3 at, boolean big) {
            level.playSound(null, at.x, at.y, at.z, big ? EmbersSounds.EMBER_RECEIVE_BIG.get() : EmbersSounds.EMBER_RECEIVE.get(), SoundSource.BLOCKS, 1, 1);
            level.sendParticles(Glint.spark(Metal.DAWNSTONE, 0.8F), at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.05);
        }

        /** Ember only goes in. */
        private static final class Cell extends DefaultEmberCapability {
            private final EmberCaster caster;

            Cell(EmberCaster caster) {
                this.caster = caster;
            }

            @Override
            public double getEmber() {
                return this.caster == null ? 0 : this.caster.ember();
            }

            @Override
            public double getEmberCapacity() {
                return EmberCaster.CAPACITY;
            }

            @Override
            public void setEmber(double value) {
            }

            @Override
            public double addAmount(double value, boolean real) {
                return this.caster.add(value, real);
            }

            @Override
            public double removeAmount(double value, boolean real) {
                return 0;
            }
        }
    }
}
