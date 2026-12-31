package io.github.ashrielv.thebrine.compat;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelOccupancySavedData;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Packs a ship into an enchanted bubble, and gets it out again. How that goes is what Sable in Bottle by Clownfish170 does (MIT), but this also takes along whatever is mounted on
 * the ship, looks for room first, and keeps the place of the ship in the storage of Sable free, as it only fits in there.
 */
public final class Stowage {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SHIPS = "Ships", SHIP = "Ship", ENTITIES = "Entities", HULL = "Hull", CENTER = "Center";
    /** The bubble weighs this much of what is in it. */
    private static final double SHARE = 0.01, LEAST = 0.05;
    /** Parts of a block in which places are saved, and how much of a block has to be free. */
    private static final int GRAIN = 16;
    private static final double ROOM = 0.3;
    /** For the moment in which the block is there, but does not know what is in it. */
    private static double expected;

    private Stowage() {
    }

    /** What this one weighs. */
    public static double mass(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble && bubble.mass() > 0 ? bubble.mass() : Math.max(expected, LEAST);
    }

    /** What the next one weighs until it knows that itself. */
    public static void expect(double mass) {
        expected = mass;
    }

    /** The ship that this block is on, and all that hangs together with it. Nothing if the ground holds some of that. */
    public static List<UUID> fleet(ServerLevel level, BlockPos pos) {
        return Leap.Sable.fleet(level, List.of(pos)).stream().map(ServerSubLevel::getUniqueId).toList();
    }

    // In

    public static void pack(ServerLevel level, BubbleCoreEntity core) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || core.bubble() == null || !(SableCompanion.INSTANCE.getContaining(level, core.getBlockPos()) instanceof ServerSubLevel home)) return;
        Set<ServerSubLevel> fleet = Leap.Sable.fleet(level, List.of(core.getBlockPos()));
        if (fleet.isEmpty()) return;
        Vec3 middle = SubLevels.outside(level, core.getBlockPos(), core.bubble().box().getCenter());
        double mass = Math.max(Leap.Sable.mass(fleet) * SHARE, LEAST);
        String name = home.getName() == null ? "" : home.getName();
        for (ServerSubLevel ship : fleet) if (CreateMod.isLoaded()) Machines.stop(ship);
        core.fold();
        core.setChanged();
        CompoundTag cargo = new CompoundTag();
        ListTag ships = new ListTag();
        IntArrayList hull = new IntArrayList();
        // Everything has to be saved before anything is gone.
        for (ServerSubLevel ship : fleet) {
            CompoundTag one = new CompoundTag();
            ListTag entities = new ListTag();
            for (Entity entity : aboard(level, ship)) {
                CompoundTag tag = new CompoundTag();
                if (!entity.isPassenger() && entity.save(tag)) entities.add(tag);
            }
            one.put(ENTITIES, entities);
            one.put(SHIP, SubLevelSerializer.toData(ship, List.of()).fullTag().copy());
            ships.add(one);
            addHull(level, ship, middle, hull);
        }
        cargo.put(SHIPS, ships);
        cargo.putIntArray(HULL, hull.toIntArray());
        cargo.put(CENTER, vector(middle));
        ServerSubLevel bubble = blow(level, container, middle, cargo, mass, name);
        if (bubble == null) return;
        for (ServerSubLevel ship : fleet) {
            int index = index(container, ship);
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            // Nobody else may move in there.
            container.getOccupancy().set(index);
        }
        SubLevelOccupancySavedData.getOrLoad(level).setDirty();
        level.sendParticles(Content.BUBBLE.get(), middle.x, middle.y, middle.z, 40, 0.6, 0.6, 0.6, 0.05);
    }

    private static int index(ServerSubLevelContainer container, ServerSubLevel ship) {
        return container.getIndex(ship.getPlot().plotPos.x - container.getOrigin().x, ship.getPlot().plotPos.z - container.getOrigin().y);
    }

    /** A sub-level with nothing but the bubble. */
    @Nullable
    private static ServerSubLevel blow(ServerLevel level, ServerSubLevelContainer container, Vec3 middle, CompoundTag cargo, double mass, String name) {
        Pose3d pose = new Pose3d();
        pose.position().set(middle.x, middle.y, middle.z);
        ServerSubLevel ship = (ServerSubLevel) container.allocateNewSubLevel(pose);
        ship.getPlot().newEmptyChunk(ship.getPlot().getCenterChunk());
        BlockPos pos = ship.getPlot().getCenterBlock();
        expected = mass;
        try {
            level.setBlock(pos, Content.ENCHANTED_BUBBLE.get().defaultBlockState(), Block.UPDATE_ALL);
        } finally {
            expected = 0;
        }
        if (!(level.getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble)) {
            LOGGER.error("There is no enchanted bubble at {}, so the ship stays", pos);
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            return null;
        }
        bubble.fill(cargo, mass, name);
        ship.logicalPose().rotationPoint().set(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        ship.logicalPose().position().set(middle.x, middle.y, middle.z);
        container.physicsSystem().getPipeline().teleport(ship, ship.logicalPose().position(), ship.logicalPose().orientation());
        ship.updateLastPose();
        return ship;
    }

    /** All that is in there with its blocks, such as item frames. Whoever only stands on it is not. */
    private static List<Entity> aboard(ServerLevel level, ServerSubLevel ship) {
        ChunkPos first = ship.getPlot().getChunkMin(), last = ship.getPlot().getChunkMax();
        AABB all = new AABB(first.getMinBlockX(), level.getMinBuildHeight(), first.getMinBlockZ(), last.getMaxBlockX() + 1, level.getMaxBuildHeight(), last.getMaxBlockZ() + 1);
        List<Entity> found = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, all, one -> !(one instanceof Player))) {
            if (!ship.getPlot().contains(entity.position())) continue;
            for (Entity rider : List.copyOf(entity.getPassengers())) if (rider instanceof Player) rider.stopRiding();
            found.add(entity);
        }
        return found;
    }

    /** Where it has solid blocks on its outside, from the middle of the bubble, but turned as the world is. */
    private static void addHull(ServerLevel level, ServerSubLevel ship, Vec3 middle, IntArrayList hull) {
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        Vector3d at = new Vector3d();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!isSolid(level, pos)) continue;
            boolean outside = false;
            for (Direction side : Direction.values()) outside |= !isSolid(level, pos.relative(side));
            if (!outside) continue;
            ship.logicalPose().transformPosition(at.set(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
            hull.add((int) Math.round((at.x - middle.x) * GRAIN));
            hull.add((int) Math.round((at.y - middle.y) * GRAIN));
            hull.add((int) Math.round((at.z - middle.z) * GRAIN));
        }
    }

    private static boolean isSolid(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    // Out

    /** Everything is there again, where the bubble has been. Returns why not, or null. */
    @Nullable
    public static String open(ServerLevel level, EnchantedBubbleEntity bubble) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        BlockPos pos = bubble.getBlockPos();
        // Somebody may have put it back into the world together with what has been built onto it.
        ServerSubLevel own = SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship ? ship : null;
        if (container == null || own != null && own.isRemoved()) return "the_brine.wand.no_room";
        if (own != null && isBuiltOn(level, own, pos)) return "the_brine.wand.burdened";
        CompoundTag cargo = bubble.cargo();
        ListTag ships = cargo.getList(SHIPS, Tag.TAG_COMPOUND);
        int[] hull = cargo.getIntArray(HULL);
        Vec3 here = SubLevels.outside(level, pos, Vec3.atCenterOf(pos)), middle = room(level, container, own, pos, here, hull);
        if (middle == null || ships.isEmpty()) return "the_brine.wand.no_room";
        Vec3 step = middle.subtract(vector(cargo.getCompound(CENTER)));
        List<ServerSubLevel> there = new ArrayList<>();
        for (int i = 0; i < ships.size(); i++) {
            CompoundTag tag = ships.getCompound(i).getCompound(SHIP).copy();
            move(tag, step);
            ServerSubLevel ship = null;
            try {
                SubLevelData data = SubLevelSerializer.fromData(tag);
                if (data != null) ship = SubLevelSerializer.fullyLoad(level, data);
            } catch (RuntimeException e) {
                LOGGER.error("Could not get a ship out of the enchanted bubble at {}", here, e);
            }
            if (ship != null) {
                there.add(ship);
                continue;
            }
            // Either all of them or none, or something would be lost.
            for (ServerSubLevel one : there) {
                int index = index(container, one);
                container.removeSubLevel(one, SubLevelRemovalReason.REMOVED);
                container.getOccupancy().set(index);
            }
            return "the_brine.wand.broken";
        }
        for (int i = 0; i < ships.size(); i++) for (Tag tag : ships.getCompound(i).getList(ENTITIES, Tag.TAG_COMPOUND)) {
            Entity entity = EntityType.loadEntityRecursive((CompoundTag) tag, level, one -> one);
            if (entity != null) level.tryAddFreshEntityWithPassengers(entity);
        }
        if (own != null) container.removeSubLevel(own, SubLevelRemovalReason.REMOVED);
        else level.removeBlock(pos, false);
        return null;
    }

    /** Whether there is an enchanted bubble anywhere on it. Nothing puts such a sub-level back into the world. */
    public static boolean hasBubble(SubLevel ship) {
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) for (BlockEntity entity : holder.getChunk().getBlockEntities().values()) if (entity instanceof EnchantedBubbleEntity) return true;
        return false;
    }

    /** Whether there is anything else on the sub-level of the bubble. All of that would be gone. */
    private static boolean isBuiltOn(ServerLevel level, ServerSubLevel own, BlockPos bubble) {
        BoundingBox3ic box = own.getPlot().getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (!pos.equals(bubble) && !level.getBlockState(pos).isAir()) return true;
        return aboard(level, own).stream().anyMatch(entity -> entity instanceof HangingEntity);
    }

    private static void move(CompoundTag tag, Vec3 step) {
        CompoundTag at = tag.getCompound("pose").getCompound("position"), box = tag.getCompound("world_bounds");
        add(at, "x", step.x);
        add(at, "y", step.y);
        add(at, "z", step.z);
        for (String end : new String[]{"min", "max"}) {
            add(box, end + "X", step.x);
            add(box, end + "Y", step.y);
            add(box, end + "Z", step.z);
        }
        tag.remove("linear_velocity");
        tag.remove("angular_velocity");
    }

    private static void add(CompoundTag tag, String key, double step) {
        if (tag.contains(key, Tag.TAG_ANY_NUMERIC)) tag.putDouble(key, tag.getDouble(key) + step);
    }

    private static CompoundTag vector(Vec3 at) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", at.x);
        tag.putDouble("y", at.y);
        tag.putDouble("z", at.z);
        return tag;
    }

    private static Vec3 vector(CompoundTag tag) {
        return new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }

    /** Where the middle of it can be. The bubble may lie on the ground, and then the ship has to be above that. */
    @Nullable
    private static Vec3 room(ServerLevel level, ServerSubLevelContainer container, @Nullable ServerSubLevel own, BlockPos bubble, Vec3 here, int[] hull) {
        int low = 0;
        for (int i = 1; i < hull.length; i += 3) low = Math.min(low, hull[i]);
        for (int up = 0; up <= -low / GRAIN + 2; up++) if (fits(level, container, own, bubble, here.add(0, up, 0), hull)) return here.add(0, up, 0);
        return null;
    }

    private static boolean fits(ServerLevel level, ServerSubLevelContainer container, @Nullable ServerSubLevel own, BlockPos bubble, Vec3 middle, int[] hull) {
        List<ServerSubLevel> others = new ArrayList<>();
        for (ServerSubLevel ship : container.getAllSubLevels()) if (ship != own && !ship.isRemoved()) others.add(ship);
        Vector3d in = new Vector3d();
        for (int i = 0; i + 2 < hull.length; i += 3) {
            Vec3 at = middle.add(hull[i] / (double) GRAIN, hull[i + 1] / (double) GRAIN, hull[i + 2] / (double) GRAIN);
            BlockPos pos = BlockPos.containing(at);
            if (!level.isLoaded(pos)) return false;
            AABB box = AABB.ofSize(at, ROOM * 2, ROOM * 2, ROOM * 2);
            for (BlockPos near : BlockPos.betweenClosed(BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) if (!near.equals(bubble) && isIn(level, near, box)) return false;
            for (ServerSubLevel ship : others) {
                BoundingBox3dc all = ship.boundingBox();
                if (at.x < all.minX() || at.x > all.maxX() || at.y < all.minY() || at.y > all.maxY() || at.z < all.minZ() || at.z > all.maxZ()) continue;
                ship.logicalPose().transformPositionInverse(in.set(at.x, at.y, at.z));
                if (isSolid(level, BlockPos.containing(in.x, in.y, in.z))) return false;
            }
        }
        return true;
    }

    private static boolean isIn(Level level, BlockPos pos, AABB box) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return false;
        for (AABB part : state.getCollisionShape(level, pos).toAabbs()) if (part.move(pos).intersects(box)) return true;
        return false;
    }

    /** Only ever loaded together with Create. What turns is no block, and only its machine knows where it belongs. */
    private static final class Machines {
        static void stop(ServerSubLevel ship) {
            for (PlotChunkHolder holder : List.copyOf(ship.getPlot().getLoadedChunks())) for (BlockEntity entity : List.copyOf(holder.getChunk().getBlockEntities().values())) {
                if (entity instanceof MechanicalBearingBlockEntity bearing && (bearing.isRunning() || bearing.getMovedContraption() != null)) bearing.disassemble();
                else if (entity instanceof ClockworkBearingBlockEntity clock && clock.isRunning()) clock.disassemble();
                else if (entity instanceof LinearActuatorBlockEntity actuator && actuator.running) actuator.disassemble();
            }
            for (KinematicContraption moving : List.copyOf(ship.getPlot().getContraptions())) if (moving instanceof AbstractContraptionEntity entity && entity.isAlive()) entity.disassemble();
        }
    }
}
