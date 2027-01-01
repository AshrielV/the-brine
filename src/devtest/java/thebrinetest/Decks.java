package thebrinetest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.deck.BubblePylon;
import io.github.ashrielv.thebrine.deck.FlickeringHelm;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/** What test pictures need of the blocks for ships. */
final class Decks {
    private Decks() {
    }

    /** As if whoever takes the pictures was at this helm, although they are a spectator. Only clients believe that. */
    /** Links the network of a hood to this prism. */
    static void join(ServerLevel level, BlockPos hood, BlockPos prism) {
        if (level.getBlockEntity(hood) instanceof io.github.ashrielv.thebrine.hood.HoodEntity one && level.getBlockEntity(prism) instanceof io.github.ashrielv.thebrine.prism.PrismEntity goal && one.network() != null) io.github.ashrielv.thebrine.hood.HoodNetworks.of(level).link(one.network(), goal.id());
        else DevTest.LOG.info("HOOD cannot be linked: {} {}", level.getBlockEntity(hood), level.getBlockEntity(prism));
    }

    /** The same for a hood or a combinerator, and for whatever it should lead to. */
    static void link(ServerLevel level, BlockPos from, BlockPos to) {
        if (level.getBlockEntity(from) instanceof io.github.ashrielv.thebrine.hood.Member one && level.getBlockEntity(to) instanceof io.github.ashrielv.thebrine.hood.Port goal && one.network() != null) io.github.ashrielv.thebrine.hood.HoodNetworks.of(level).link(one.network(), goal.id());
        else DevTest.LOG.info("HOOD cannot be linked: {} {}", level.getBlockEntity(from), level.getBlockEntity(to));
    }

    static void steer(ServerLevel level, BlockPos pos) {
        Player player = level.players().getFirst();
        Minecraft.getInstance().execute(() -> {
            Level client = Minecraft.getInstance().level;
            client.setBlock(pos, client.getBlockState(pos).setValue(FlickeringHelm.RAISED, true), 0);
            CompoundTag tag = level.getBlockEntity(pos).getUpdateTag(level.registryAccess());
            tag.putUUID("Pilot", player.getUUID());
            client.getBlockEntity(pos).loadWithComponents(tag, client.registryAccess());
        });
    }

    /** A bubble pylon with this setting, as if somebody belonged to it. */
    static void lean(ServerLevel level, BlockPos pos, int tight) {
        Minecraft.getInstance().execute(() -> {
            Level client = Minecraft.getInstance().level;
            client.setBlock(pos, client.getBlockState(pos).setValue(BubblePylon.LIT, true), 0);
            CompoundTag tag = level.getBlockEntity(pos).getUpdateTag(level.registryAccess());
            tag.putInt("Tight", tight);
            client.getBlockEntity(pos).loadWithComponents(tag, client.registryAccess());
        });
    }

    static void hit(ServerLevel level, BlockPos pos) {
        level.explode(null, null, null, pos.getX() + 0.4, pos.getY() + 0.7, pos.getZ() - 0.3, 0.1F, false, Level.ExplosionInteraction.NONE, net.minecraft.core.particles.ParticleTypes.BUBBLE, net.minecraft.core.particles.ParticleTypes.BUBBLE, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE);
    }

    /** Only with Sable. */
    static void sail(ServerLevel level, BlockPos first, BlockPos last) {
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos.betweenClosed(first, last).forEach(pos -> blocks.add(pos.immutable()));
        SubLevelAssemblyHelper.assembleBlocks(level, first, blocks, new BoundingBox3i(first, last)).setName("Old Mackerel");
    }

    /** Uses the wand on whatever is there: a core that runs, or a bubble. */
    static void wave(ServerLevel level) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            BoundingBox3ic box = ship.getPlot().getBoundingBox();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.getBlockState(pos).is(Content.BUBBLE_CORE.get()) && !level.getBlockState(pos).is(Content.ENCHANTED_BUBBLE.get())) continue;
                level.players().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.SEAFARERS_WAND.get()));
                Content.SEAFARERS_WAND.get().useOn(new UseOnContext(level.players().getFirst(), InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos.immutable(), false)));
                return;
            }
        }
    }
}
