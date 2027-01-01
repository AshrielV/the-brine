package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import io.github.ashrielv.thebrine.api.Tunable;

/** A thin beam that shakes the rock where it ends, and digs a tunnel as wide as three blocks that way, as fast as somebody with a pickaxe of iron would who works on all of it at once. If it is fueled, that is three times as wide, and as fast with a better pickaxe. A weaker signal makes the tunnel narrower, down to a single block. */
public final class PlatinumDrill extends PrismPower {
    /** How many blocks wide it is, and how far it gets. */
    public static final int WIDTH = 3, FUELED_WIDTH = 9, RANGE = 16, FUELED_RANGE = 32;
    /** Each part of it looks where it ends once in so many ticks, and right after it has broken something. */
    private static final int PACE = 5;
    /** Half as thick as the beam itself is, in blocks. */
    private static final double THIN = 0.1, FUELED_THIN = 0.2;
    /** In ticks: how long it takes from one shock to the next, and how long each of them can be seen. */
    public static final int SHOCK = 9, LASTS = 18;

    /** A cube of light that gets larger. How far away from the nozzle its middle is, and when it began. */
    public record Shock(float depth, int born) {
    }

    /** From that many blazes on its tunnel does not get any larger, as there would be too many parts of it for most computers. */
    private static final int MOST = 8;

    private boolean drops = true;
    /** The signal that it digs with, from 1 to 15, which clients know as well. */
    private int force = Tunable.STRONGEST;
    /** What is at the end of each part of the tunnel, and how far away that is, or -1 if there is nothing. */
    private BlockPos[] targets = {};
    private float[] lengths = {};
    /** How far the beam gets, and where its shocks begin, or -1 if it does not meet anything. */
    private float reach, impact = -1;
    private final Digs digs = new Digs();
    // Only on clients.
    private final List<Shock> shocks = new ArrayList<>();
    private int clock, sinceShock;
    private final Fade shown = new Fade(0.12F, 0);

    public PlatinumDrill(Pylon pylon) {
        super(pylon);
    }

    /** Whether that is the tunnel of a fueled one. */
    public boolean isWide() {
        return this.pylon().isFueled();
    }

    @Override
    public double swell() {
        return Math.min(super.swell(), Math.sqrt(MOST));
    }

    /** How much of its width the signal leaves. */
    public float share() {
        return this.force / (float) Tunable.STRONGEST;
    }

    /** How many blocks its tunnel is wide. The beam is always in the middle of one of them. */
    private int width(boolean fueled) {
        return odd(1 + (this.most(fueled) - 1) * this.share());
    }

    /** The same with the strongest signal. */
    private int most(boolean fueled) {
        return odd((fueled ? FUELED_WIDTH : WIDTH) * this.swell());
    }

    private float range(boolean fueled) {
        return (fueled ? FUELED_RANGE : RANGE) * (float) this.might();
    }

    public void setDrops(boolean drops) {
        this.drops = drops;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0);
        PlatinumBlaze self = this.self(level, PlatinumBlaze.class, mouth);
        if (self == null) return false;
        if (!this.isSignaled()) return this.pause(level, true);
        if (this.force != this.signal()) {
            this.force = this.signal();
            this.spread();
        }
        if (this.ticks < 0) {
            this.ticks = 0;
            this.spread();
            play(level, mouth, Content.PLATINUM_UNFOLD.get(), 1.4F, 0.8F);
        }
        this.look(level, fueled);
        this.burn(level, self, fueled);
        Set<BlockPos> now = new HashSet<>();
        for (BlockPos target : this.targets) if (target != null) now.add(target);
        this.digs.keep(level, now);
        ItemStack tool = tool(level, fueled);
        now.forEach(pos -> this.dig(level, self, pos, tool, fueled));
        this.ticks++;
        return true;
    }

    /** Whoever touches the beam gets what that of a free one deals, and so does whoever stands where the shocks go. It passes by the same friends. */
    private void burn(ServerLevel level, PlatinumBlaze self, boolean fueled) {
        double thin = (fueled ? FUELED_THIN : THIN) * this.swell(), half = this.width(fueled) / 2.0, low = MUZZLE.y;
        AABB beam = new AABB(MUZZLE.x - thin, low, MUZZLE.z - thin, MUZZLE.x + thin, low + this.reach, MUZZLE.z + thin);
        AABB shock = this.impact < 0 ? beam : new AABB(MUZZLE.x - half, low + Math.max(this.impact - half, 0), MUZZLE.z - half, MUZZLE.x + half, low + this.impact + half, MUZZLE.z + half);
        Vec3 source = this.ahead(level, Math.max(this.impact - 0.1, 0));
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, around(beam.minmax(shock), at -> this.outside(level, this.place(at))), one -> one != self && one.isAlive() && one.isPickable() && !Combat.spares(self, one))) {
            AABB box = around(one.getBoundingBox(), at -> this.mount().placeBack(this.inside(level, at)));
            if (box.intersects(beam) || box.intersects(shock) && isOpen(level, source, one)) one.hurt(level.damageSources().source(Content.LIGHT, self), PlatinumBlaze.DAMAGE * this.might());
        }
    }

    /** Whether there is no wall between these two. */
    private static boolean isOpen(ServerLevel level, Vec3 from, LivingEntity one) {
        for (Vec3 to : new Vec3[]{one.getBoundingBox().getCenter(), one.getEyePosition()}) {
            if (SubLevels.clip(level, new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    /** What this box covers somewhere else, where it may be turned. */
    private static AABB around(AABB box, UnaryOperator<Vec3> way) {
        AABB all = null;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = way.apply(new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
            all = all == null ? new AABB(corner, corner) : all.minmax(new AABB(corner, corner));
        }
        return all;
    }

    private static ItemStack tool(ServerLevel level, boolean fueled) {
        ItemStack tool = new ItemStack(fueled ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
        if (fueled) level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(Enchantments.EFFICIENCY).ifPresent(efficiency -> tool.enchant(efficiency, 1));
        return tool;
    }

    private void dig(ServerLevel level, PlatinumBlaze self, BlockPos pos, ItemStack tool, boolean fueled) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0) return;
        boolean right = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        float speed = tool.getDestroySpeed(state);
        // What the first level of efficiency does.
        if (fueled && speed > 1) speed += 2;
        if (!this.digs.dig(level, pos, hardness == 0 ? 1 : speed / hardness / (right ? 30 : 100)) || Breakage.prevent(level, pos)) return;
        if (right && this.drops) Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null, self, tool);
        level.destroyBlock(pos, false, self);
    }

    /** On both sides. */
    private void look(Level level, boolean fueled) {
        // A large one has too many parts to look at all of them that often.
        int width = this.width(fueled), middle = width * width / 2, pace = Math.max(PACE, width * width / 64);
        float range = this.range(fueled);
        boolean fresh = this.targets.length != width * width;
        if (fresh) {
            this.targets = new BlockPos[width * width];
            this.lengths = new float[width * width];
        }
        for (int i = 0; i < this.targets.length; i++) {
            BlockPos target = this.targets[i];
            boolean due = fresh || (this.ticks + i) % pace == 0;
            // What it has just broken was the first thing in its way, so there is no need to look at all of the tunnel again.
            if (due || target != null && level.getBlockState(target).isAir()) this.trace(level, i, width, range, due ? 0 : Math.max(this.lengths[i] - 2, 0));
        }
        this.reach = this.lengths[middle] < 0 ? range : this.lengths[middle];
        // If there is a hole in the middle, it is about whatever is closest to that.
        this.impact = -1;
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < this.lengths.length; i++) {
            int off = Math.max(Math.abs(i % width - width / 2), Math.abs(i / width - width / 2));
            if (this.lengths[i] < 0 || off >= least) continue;
            least = off;
            this.impact = this.lengths[i];
        }
    }

    /** Finds the block that is in the way of this part of the tunnel. */
    private void trace(Level level, int part, int width, double range, double start) {
        double half = (width - 1) / 2.0;
        Vec3 from = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE.add(part % width - half, 0.01, part / width - half))));
        Vec3 aim = this.bearing(level);
        BlockHitResult hit = ray(level, from.add(aim.scale(start)), aim, range - start, ClipContext.Block.OUTLINE);
        boolean found = hit.getType() != HitResult.Type.MISS;
        this.lengths[part] = found ? (float) hit.getLocation().distanceTo(from) : -1;
        this.targets[part] = found ? hit.getBlockPos().immutable() : null;
    }

    @Override
    public boolean digs(ServerLevel level) {
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.digs.clear(level);
        this.targets = new BlockPos[0];
        return super.pause(level, free);
    }

    @Override
    public void end(ServerLevel level) {
        this.pause(level, false);
    }

    // Looks

    /** From 0 to 1. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    @Override
    protected Hum hum(Level level, boolean fueled) {
        if (this.ticks < 0) return null;
        Vec3 nozzle = this.nozzle(level);
        return new Hum(Content.PRISM_DRILL.get(), fueled ? 2 : 1.3F, nozzle, nozzle.add(this.bearing(level).scale(this.reach)));
    }

    /** How far away the end of each part of the tunnel is, row by row, or -1 if there is none. */
    public float[] lengths() {
        return this.lengths;
    }

    public float reach() {
        return this.reach;
    }

    public List<Shock> shocks() {
        return this.shocks;
    }

    public float age(Shock shock, float partialTick) {
        return this.clock - shock.born + partialTick;
    }

    /** From 0 to 1, how close the next shock is. */
    public float charged(float partialTick) {
        return Math.clamp((this.sinceShock + partialTick) / SHOCK, 0, 1);
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeByte(this.force);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.force = buffer.readByte();
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        Level level = this.pylonLevel();
        this.clock++;
        this.shocks.removeIf(shock -> this.clock - shock.born >= LASTS);
        if (this.ticks < 0 || level == null) {
            this.targets = new BlockPos[0];
            this.sinceShock = 0;
            return;
        }
        this.look(level, fueled);
        this.ticks++;
        if (++this.sinceShock < SHOCK) return;
        this.sinceShock = 0;
        if (this.impact >= 0) this.shocks.add(new Shock(this.impact, this.clock));
    }

    @Override
    public AABB extent() {
        return this.ticks < 0 && this.shown.get(1) <= 0 ? super.extent() : this.mount().box(new AABB(0, 0, 0, 1, 8 + this.range(true), 1).inflate(this.most(true) / 2.0, 0, this.most(true) / 2.0));
    }
}
