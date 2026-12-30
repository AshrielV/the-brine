package io.github.ashrielv.thebrine.compat;

import com.rekindled.embers.ConfigManager;
import com.rekindled.embers.api.capabilities.EmbersCapabilities;
import com.rekindled.embers.api.power.IEmberCapability;
import com.rekindled.embers.api.upgrades.IUpgradeProxy;
import com.rekindled.embers.block.MechEdgeBlockBase;
import com.rekindled.embers.damage.DamageEmber;
import com.rekindled.embers.datagen.EmbersDamageTypes;
import com.rekindled.embers.datagen.EmbersSounds;
import com.rekindled.embers.particle.StarParticleOptions;
import com.rekindled.embers.util.CapabilityCompat;
import com.rekindled.embers.util.EmbersColors;
import com.rekindled.embers.util.Misc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The ember that a prism gets from whatever touches the sides of its chamber, also through the mechanical cores of Embers. All of this does nothing without that mod. */
public final class EmberGrid {
    private EmberGrid() {
    }

    /**
     * Takes some out of the machines that are connected with this block.
     *
     * @param sides on which of its sides they may be
     * @return how much there was
     */
    public static double draw(Level level, BlockPos pos, List<Direction> sides, double amount) {
        return EmberLinks.LOADED && amount > 0 ? Inside.draw(level, pos, sides, amount) : 0;
    }

    /** Puts some into a receiver, or into the last one of its relays. Returns how much of it has found room. */
    public static double give(Level level, BlockPos pos, double amount, boolean real) {
        return EmberLinks.isReceiver(level, pos) ? Inside.give(level.getBlockEntity(pos), amount, real) : 0;
    }

    /** What the shot of a beam cannon does to people. */
    public static DamageSource scorch(ServerLevel level, Vec3 from) {
        return EmberLinks.LOADED ? Inside.scorch(level, from) : level.damageSources().inFire();
    }

    public static void playBeam(ServerLevel level, Vec3 at, float pitch) {
        if (EmberLinks.LOADED) Inside.playBeam(level, at, pitch);
    }

    /** On clients: the same stars as in the shot of a beam cannon, one for each of these places in it. */
    public static void sparkle(Level level, Vec3 at, float size) {
        if (EmberLinks.LOADED) Inside.sparkle(level, at, size);
    }

    /** Java wants to see the classes of Embers as soon as it loads this one. */
    private static final class Inside {
        static double draw(Level level, BlockPos pos, List<Direction> sides, double amount) {
            double[] left = {amount};
            Set<BlockEntity> seen = new HashSet<>();
            for (Direction side : sides) draw(level, pos.relative(side), side.getOpposite(), ConfigManager.MAX_PROXY_DISTANCE.get(), seen, left);
            return amount - left[0];
        }

        /** Goes on through the cores as Embers does when it looks for upgrades: each of them takes away one of the steps that there are. */
        private static void draw(Level level, BlockPos pos, Direction side, int distance, Set<BlockEntity> seen, double[] left) {
            if (left[0] <= 0 || distance < 0 || !level.isLoaded(pos)) return;
            BlockState state = level.getBlockState(pos);
            BlockEntity entity = level.getBlockEntity(pos);
            // The outer blocks of a large machine leave everything to the one in the middle.
            if (entity == null && state.getBlock() instanceof MechEdgeBlockBase && state.hasProperty(MechEdgeBlockBase.EDGE)) {
                BlockPos middle = pos.offset(state.getValue(MechEdgeBlockBase.EDGE).centerPos);
                entity = level.getBlockEntity(middle);
                if (entity == null || !Misc.isSideProxyable(level.getBlockState(middle), entity, side)) return;
            }
            if (entity == null || !seen.add(entity)) return;
            if (entity instanceof IUpgradeProxy) {
                // Only its two ends lead to a machine.
                if (state.hasProperty(BlockStateProperties.FACING) && state.getValue(BlockStateProperties.FACING).getAxis() != side.getAxis()) return;
                for (Direction next : Direction.values()) if (next != side) draw(level, pos.relative(next), next.getOpposite(), distance - 1, seen, left);
                return;
            }
            IEmberCapability cell = CapabilityCompat.getCapability(entity, EmbersCapabilities.EMBER_CAPABILITY, side).orElse(null);
            if (cell != null && cell.getEmber() > 0) left[0] -= cell.removeAmount(Math.min(left[0], cell.getEmber()), true);
        }

        static double give(BlockEntity entity, double amount, boolean real) {
            IEmberCapability cell = CapabilityCompat.getCapability(EmberLinks.last(entity), EmbersCapabilities.EMBER_CAPABILITY).orElse(null);
            return cell == null ? 0 : cell.addAmount(amount, real);
        }

        static DamageSource scorch(ServerLevel level, Vec3 from) {
            return new DamageEmber(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(EmbersDamageTypes.EMBER_KEY), from);
        }

        static void sparkle(Level level, Vec3 at, float size) {
            level.addParticle(new StarParticleOptions(EmbersColors.EMBER_ID, size), at.x, at.y, at.z, 0, 1.0E-6, 0);
        }

        static void playBeam(ServerLevel level, Vec3 at, float pitch) {
            level.playSound(null, at.x, at.y, at.z, EmbersSounds.BEAM_CANNON_FIRE.get(), SoundSource.BLOCKS, 0.7F, pitch);
        }
    }
}
