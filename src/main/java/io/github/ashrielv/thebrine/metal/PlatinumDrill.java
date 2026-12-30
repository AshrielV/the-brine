package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** A beam as wide as three blocks that digs through whatever is in its way, as fast as somebody with a pickaxe of iron would who works on all of it at once. If it is fueled, it is three times as wide, and as fast as a better pickaxe. */
public final class PlatinumDrill extends PrismPower {
    /** How many blocks wide it is, and how far it gets. */
    public static final int WIDTH = 3, FUELED_WIDTH = 9, RANGE = 16, FUELED_RANGE = 32;
    /** Each part of it looks where it ends once in so many ticks, and right after it has broken something. */
    private static final int PACE = 5;
    /** The game wants a number from everybody who puts cracks into a block. Those below 0 are not mobs. */
    private static final AtomicInteger CRACKS = new AtomicInteger(-1_400_000_000);

    /** A block that it works on. */
    private static final class Dig {
        final BlockState state;
        final int crack = CRACKS.decrementAndGet();
        float done;
        int stage = -1;

        Dig(BlockState state) {
            this.state = state;
        }
    }

    private boolean drops = true;
    private int width;
    /** What is at the end of each part of the beam, and which of them have to look again. */
    private BlockPos[] targets = {};
    private final Map<BlockPos, Dig> digs = new HashMap<>();
    // Only on clients: how far each part of it gets.
    private float[] lengths = {};
    private final Fade shown = new Fade(0.12F, 0);

    public PlatinumDrill(Pylon pylon) {
        super(pylon);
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
        if (this.ticks < 0) {
            this.ticks = 0;
            this.spread();
            play(level, mouth, Content.PLATINUM_UNFOLD.get(), 1.4F, 0.8F);
        }
        int width = fueled ? FUELED_WIDTH : WIDTH;
        boolean fresh = this.width != width;
        if (fresh) {
            this.width = width;
            this.targets = new BlockPos[width * width];
        }
        Set<BlockPos> now = new HashSet<>();
        for (int i = 0; i < this.targets.length; i++) {
            BlockPos target = this.targets[i];
            if (fresh || (this.ticks + i) % PACE == 0 || target != null && level.getBlockState(target).isAir()) this.targets[i] = target = this.trace(level, i, width, fueled ? FUELED_RANGE : RANGE, null);
            if (target != null) now.add(target);
        }
        this.digs.entrySet().removeIf(dig -> {
            if (now.contains(dig.getKey()) && level.getBlockState(dig.getKey()) == dig.getValue().state) return false;
            level.destroyBlockProgress(dig.getValue().crack, dig.getKey(), -1);
            return true;
        });
        ItemStack tool = tool(level, fueled);
        now.forEach(pos -> this.dig(level, self, pos, tool, fueled));
        if (this.ticks % 40 == 0) play(level, mouth, SoundEvents.BEACON_AMBIENT, fueled ? 2.5F : 1.6F, fueled ? 1.2F : 1.5F);
        this.ticks++;
        return true;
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
        Dig dig = this.digs.computeIfAbsent(pos, one -> new Dig(state));
        boolean right = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        float speed = tool.getDestroySpeed(state);
        // What the first level of efficiency does.
        if (fueled && speed > 1) speed += 2;
        dig.done += hardness == 0 ? 1 : speed / hardness / (right ? 30 : 100);
        if (dig.done >= 1) {
            this.digs.remove(pos);
            level.destroyBlockProgress(dig.crack, pos, -1);
            if (Breakage.prevent(level, pos)) return;
            if (right && this.drops) Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null, self, tool);
            level.destroyBlock(pos, false, self);
            return;
        }
        int stage = (int) (dig.done * 10);
        // Clients forget them after a while.
        if (stage == dig.stage && this.ticks % 100 != 0) return;
        dig.stage = stage;
        level.destroyBlockProgress(dig.crack, pos, stage);
    }

    /**
     * On both sides.
     *
     * @param length where to put how far it gets, or null
     * @return the block that is in the way of this part of the beam, or null
     */
    @Nullable
    private BlockPos trace(Level level, int part, int width, double range, float @Nullable [] length) {
        double half = (width - 1) / 2.0;
        Vec3 from = SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(this.place(MUZZLE.add(part % width - half, 0.01, part / width - half))));
        BlockHitResult hit = ray(level, from, this.bearing(level), range, ClipContext.Block.OUTLINE);
        boolean found = hit.getType() != HitResult.Type.MISS;
        if (length != null) length[part] = (float) (found ? hit.getLocation().distanceTo(from) : range);
        return found ? hit.getBlockPos().immutable() : null;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.digs.forEach((pos, dig) -> level.destroyBlockProgress(dig.crack, pos, -1));
        this.digs.clear();
        this.width = 0;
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

    /** How far each part of it gets, row by row. */
    public float[] lengths() {
        return this.lengths;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        Level level = this.pylonLevel();
        if (this.ticks < 0 || level == null) return;
        int width = fueled ? FUELED_WIDTH : WIDTH;
        boolean fresh = this.lengths.length != width * width;
        if (fresh) this.lengths = new float[width * width];
        for (int i = 0; i < this.lengths.length; i++) if (fresh || (this.ticks + i) % PACE == 0) this.trace(level, i, width, fueled ? FUELED_RANGE : RANGE, this.lengths);
        this.ticks++;
    }

    @Override
    public AABB extent() {
        return this.ticks < 0 && this.shown.get(1) <= 0 ? super.extent() : this.mount().box(new AABB(-4, 0, -4, 5, 4 + FUELED_RANGE, 5));
    }
}
