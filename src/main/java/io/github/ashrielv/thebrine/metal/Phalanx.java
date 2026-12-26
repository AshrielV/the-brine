package io.github.ashrielv.thebrine.metal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Bronze Flickers under the command of a blaze. Shield next to shield they advance on somebody, until all of them leap on the weakest one at once. */
final class Phalanx {
    /** Blocks from one to the next, blocks per tick, and how close the line gets before they leap. */
    private static final double SPACING = 1.15, PACE = 0.085, CLOSE = 4.2, SEARCH = 9;
    /** Ticks for which the others wait for somebody who is behind, and after which a leap is over in any case. */
    private static final int WAIT = 60, LEAP = 110;
    private final List<BronzeFlicker> line = new ArrayList<>();
    @Nullable
    private Vec3 middle;
    private Vec3 ahead = new Vec3(1, 0, 0);
    @Nullable
    private LivingEntity prey;
    private int waited, leaping;

    /** @param members who is there to take part in it, which may change at any time */
    void tick(List<BronzeFlicker> members, @Nullable LivingEntity target) {
        // On its own none of them makes a line.
        boolean holds = target != null && target.isAlive() && members.size() > 1;
        for (BronzeFlicker flicker : this.line) if (!holds || !members.contains(flicker)) flicker.join(null);
        this.line.removeIf(flicker -> !holds || !members.contains(flicker));
        if (!holds) {
            this.middle = null;
            this.prey = null;
            return;
        }
        for (BronzeFlicker flicker : members) {
            if (this.line.contains(flicker)) continue;
            this.line.add(flicker);
            flicker.join(this);
        }
        if (this.prey != null) {
            this.leaping++;
            if (this.prey.isAlive() && this.leaping < LEAP && (this.leaping < 5 || this.line.stream().anyMatch(BronzeFlicker::isPouncing))) return;
            this.prey = null;
            this.middle = null;
        }
        this.advance(target);
    }

    private void advance(LivingEntity target) {
        boolean fresh = this.middle == null;
        if (fresh) this.middle = this.line.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / this.line.size());
        Vec3 way = target.position().subtract(this.middle).multiply(1, 0, 1);
        double distance = way.length();
        if (distance > 0.1) this.ahead = fresh ? way.normalize() : Combat.turn(this.ahead, way.normalize(), 0.06);
        Vec3 aside = this.aside();
        // Whoever is on the left stays on the left.
        this.line.sort(Comparator.comparingDouble(flicker -> flicker.position().dot(aside)));
        boolean formed = this.line.stream().allMatch(flicker -> this.post(flicker).subtract(flicker.position()).horizontalDistance() < 0.9);
        this.waited = formed ? 0 : this.waited + 1;
        if (!formed && this.waited < WAIT) {
            if (distance < CLOSE) this.middle = this.middle.subtract(this.ahead.scale(PACE));
            return;
        }
        if (distance > CLOSE) {
            this.middle = this.middle.add(this.ahead.scale(Math.min(PACE, distance - CLOSE + 0.01)));
            return;
        }
        LivingEntity weakest = null;
        for (BronzeFlicker flicker : this.line) {
            LivingEntity one = flicker.weakest(SEARCH);
            if (one != null && (weakest == null || one.getHealth() < weakest.getHealth())) weakest = one;
        }
        if (weakest == null) return;
        this.prey = weakest;
        this.leaping = 0;
        for (BronzeFlicker flicker : this.line) flicker.pounce(weakest);
    }

    private Vec3 aside() {
        return new Vec3(-this.ahead.z, 0, this.ahead.x);
    }

    private Vec3 post(BronzeFlicker flicker) {
        Vec3 middle = this.middle == null ? flicker.position() : this.middle;
        return middle.add(this.aside().scale((this.line.indexOf(flicker) - (this.line.size() - 1) / 2.0) * SPACING));
    }

    /** Takes one of them to its place in the line. */
    void lead(BronzeFlicker flicker) {
        Vec3 post = this.post(flicker), way = post.subtract(flicker.position()).multiply(1, 0, 1);
        double distance = way.length();
        if (distance > 3) {
            if (flicker.tickCount % 8 == 0) flicker.getNavigation().moveTo(post.x, flicker.getY(), post.z, 1.15);
        } else if (distance > 0.15) flicker.glide(way, Mth.clamp(distance * 1.1, 0.35, 1.05));
        else flicker.getNavigation().stop();
    }

    void disband() {
        this.line.forEach(flicker -> flicker.join(null));
        this.line.clear();
        this.middle = null;
        this.prey = null;
    }
}
