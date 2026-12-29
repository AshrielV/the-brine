package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The face of a bronze blaze on a config card of Modular Golems, see Golems. */
public class PatrolCard extends Item {
    /**
     * Where the patrol of a pylon goes.
     *
     * @param points the free places above the ground. On a sub-level of Sable they are where its blocks are.
     */
    public record Rounds(ResourceKey<Level> dimension, List<BlockPos> points) {
        public static final Codec<Rounds> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Rounds::dimension), BlockPos.CODEC.listOf().fieldOf("points").forGetter(Rounds::points)).apply(fields, Rounds::new));
        public static final StreamCodec<ByteBuf, Rounds> STREAM_CODEC = StreamCodec.composite(
                ResourceKey.streamCodec(Registries.DIMENSION), Rounds::dimension, BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Rounds::points, Rounds::new);

        public Rounds {
            points = List.copyOf(points);
        }
    }

    public PatrolCard(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Rounds rounds = stack.get(Content.ROUNDS.get());
        if (rounds != null) lines.add(Component.translatable("the_brine.patrol.points", rounds.points().size()).withStyle(ChatFormatting.GRAY));
    }
}
