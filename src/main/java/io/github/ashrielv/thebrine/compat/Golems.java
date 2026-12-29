package io.github.ashrielv.thebrine.compat;

import com.mojang.logging.LogUtils;
import dev.xkmc.modulargolems.content.capability.GolemConfigEntry;
import dev.xkmc.modulargolems.content.item.card.ConfigCard;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.PatrolCard;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Whoever clicks on a bronze pylon with a config card of Modular Golems puts the face of its blaze on it, and golems with that card walk the same route as its guards. The rest of this is in GolemPathMixin and GolemCardMixin. */
public final class Golems {
    private static final boolean LOADED = ModList.get().isLoaded("modulargolems");

    /** What is on a card besides its settings, see GolemPathMixin. */
    public interface Paths {
        ArrayList<ItemStack> the_brine$paths();
    }

    private Golems() {
    }

    public static boolean isCard(ItemStack stack) {
        return LOADED && Cards.is(stack);
    }

    /** Only if that is a card. @param route where the points are in the world of the pylon */
    public static boolean hand(Player player, ItemStack card, List<BlockPos> route) {
        if (player.level().isClientSide) return true;
        if (route.isEmpty()) say(player, 0xFF5D6C, "the_brine.patrol.no_route");
        else say(player, Metal.BRONZE.flame, Cards.put(player, card, new PatrolCard.Rounds(player.level().dimension(), route)) ? "the_brine.patrol.card" : "the_brine.patrol.card_full");
        return true;
    }

    private static void say(Player player, int color, String key) {
        player.displayClientMessage(Component.translatable(key).withColor(color), true);
    }

    /** The route on this card, or null if there is none, or if one of its own comes first. */
    @Nullable
    public static PatrolCard.Rounds rounds(List<ItemStack> paths) {
        return paths.isEmpty() ? null : paths.getFirst().get(Content.ROUNDS.get());
    }

    /** Where they really are right now. */
    public static ArrayList<BlockPos> places(Level level, PatrolCard.Rounds rounds) {
        ArrayList<BlockPos> places = new ArrayList<>();
        for (BlockPos point : rounds.points()) places.add(SubLevels.isOn(level, point) ? BlockPos.containing(SubLevels.outside(level, point, Vec3.atBottomCenterOf(point).add(0, 0.25, 0))) : point);
        return places;
    }

    /** Only ever loaded together with the mod. */
    private static final class Cards {
        static boolean is(ItemStack stack) {
            return stack.getItem() instanceof ConfigCard;
        }

        /** What is on all the cards is in a class that extends one of a library, and that library is nowhere to be had for compiling. */
        @Nullable
        private static GolemConfigEntry entry(Level level, UUID owner, int color) {
            try {
                Class<?> storage = Class.forName("dev.xkmc.modulargolems.content.capability.GolemConfigStorage");
                return (GolemConfigEntry) storage.getMethod("getStorage", UUID.class, int.class).invoke(storage.getMethod("get", Level.class).invoke(null, level), owner, color);
            } catch (ReflectiveOperationException e) {
                LogUtils.getLogger().error("Cannot read the config card of a golem", e);
                return null;
            }
        }

        static boolean put(Player player, ItemStack stack, PatrolCard.Rounds rounds) {
            // A new card belongs to whoever uses it first.
            stack.getItem().interactLivingEntity(stack, player, player, InteractionHand.MAIN_HAND);
            UUID owner = ConfigCard.getUUID(stack);
            GolemConfigEntry entry = owner == null ? null : entry(player.level(), owner, ((ConfigCard) stack.getItem()).getColor().getId());
            if (entry == null) return false;
            ArrayList<ItemStack> paths = ((Paths) entry.pathConfig).the_brine$paths();
            paths.removeIf(path -> path.has(Content.ROUNDS.get()));
            // That is how many the card can show.
            if (paths.size() >= 27) return false;
            ItemStack face = new ItemStack(Content.BRONZE_BLAZE_FACE.get());
            face.set(Content.ROUNDS.get(), rounds);
            // The first one counts.
            paths.addFirst(face);
            entry.sync(player.level());
            return true;
        }
    }
}
