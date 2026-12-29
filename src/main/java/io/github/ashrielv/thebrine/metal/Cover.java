package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** What the walls of force around pylons keep safe from an explosion. Those that break are counted as well, so it has to be there before anything happens to them. */
public final class Cover {
    /** @param standing for each side whether it was there when it happened */
    private record Shelter(BlockPos pylon, Cube cube, boolean[] standing, Vec3 blast) {
    }

    private final ServerLevel level;
    private final List<Shelter> shelters = new ArrayList<>();

    /**
     * Hits all walls around it, but only from the outside.
     *
     * @param radius   how strong it is, as for those of the game
     * @param harmless whether it only pushes
     */
    public Cover(ServerLevel level, Vec3 blast, float radius, boolean harmless) {
        this.level = level;
        float reach = radius * 2;
        List<Bastion> near = Bastion.all(level).stream().filter(bastion -> bastion.cube().middle().distanceTo(bastion.inside(blast)) < reach + bastion.cube().half() * 1.8).toList();
        for (Bastion bastion : near) {
            boolean[] standing = new boolean[6];
            for (Direction side : Direction.values()) standing[side.ordinal()] = bastion.stands(side);
            this.shelters.add(new Shelter(bastion.place(), bastion.cube(), standing, bastion.inside(blast)));
        }
        if (harmless) return;
        for (int i = 0; i < near.size(); i++) {
            Shelter shelter = this.shelters.get(i);
            // It only gets to those that are not inside of another one that it is joined with.
            if (shelter.cube.holds(shelter.blast)) continue;
            for (Direction side : Direction.values()) {
                Vec3 at = shelter.standing[side.ordinal()] && shelter.cube.isOutside(side, shelter.blast) ? shelter.cube.nearest(side, shelter.blast) : null;
                if (at == null) continue;
                // What it would do to somebody who stands there.
                double force = 1 - at.distanceTo(shelter.blast) / reach;
                if (force > 0) near.get(i).strike(level, side, (float) ((force * force + force) / 2 * 7 * reach + 1), at);
            }
        }
    }

    public boolean isEmpty() {
        return this.shelters.isEmpty();
    }

    /** Whether nothing happens to this block. */
    public boolean covers(BlockPos pos) {
        return !this.isEmpty() && this.covers(SubLevels.outside(this.level, pos, Vec3.atCenterOf(pos)));
    }

    /** Whether nothing happens to whoever is here. */
    public boolean covers(Vec3 at) {
        for (Shelter shelter : this.shelters) {
            Vec3 there = SubLevels.inside(this.level, shelter.pylon, at);
            if (!shelter.cube.holds(there)) continue;
            Cube.Entry entry = shelter.cube.enter(shelter.blast, there);
            // Whatever comes in through another one that it is joined with is up to that one.
            if (entry != null && shelter.standing[entry.side().ordinal()] && shelter.cube.isThere(entry.side(), entry.at())) return true;
        }
        return false;
    }
}
