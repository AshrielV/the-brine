package thebrinetest;

import com.google.gson.JsonObject;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.OxidizedPile;
import io.github.ashrielv.thebrine.metal.Pipework;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.BrisingrHeart;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Outfit;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.use;
import static thebrinetest.Sea.YARD;

/** What tame blazes wear, the hearts of those with a totem, and the pylons that carry them. */
@GameTestHolder("the_brine_pylons")
@PrefixGameTestTemplate(false)
public final class PylonTests {
    /** The tests have it in the tag of wrenches. */
    private static final Item WRENCH = Items.BREEZE_ROD;

    private static final int SIZE = 12;

    private PylonTests() {
    }

    static <T extends Mob> T give(ServerPlayer owner, T pet) {
        pet.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.STAY, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    private static Sea sea(GameTestHelper helper, int index, int pool) {
        Sea sea = new Sea(helper, index);
        sea.yard(SIZE, 0, 0, pool, pool == 0 ? 0 : 2);
        return sea;
    }

    private static List<ItemEntity> items(Sea sea, Item item) {
        return sea.level.getEntitiesOfClass(ItemEntity.class, around(sea), entity -> entity.isAlive() && entity.getItem().is(item));
    }

    private static <T extends Blaze> List<T> blazes(Sea sea, Class<T> type) {
        return sea.level.getEntitiesOfClass(type, around(sea), Blaze::isAlive);
    }

    /** Anything for the head goes on, protects, and comes off again, but only for the owner. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void hats(GameTestHelper helper) {
        Sea sea = sea(helper, 0, 0);
        ServerPlayer owner = sea.player(3, YARD, 0), other = sea.player(3, YARD, 1);
        Map<Blaze, Integer> armor = new HashMap<>();
        for (Blaze blaze : List.of(blaze(sea, Metal.IRON, 0, 0), sea.add(EntityType.BLAZE, 0, YARD, 2), blaze(sea, Metal.SILVER, 0, -2))) {
            blaze.setNoAi(true);
            use(owner, blaze, Items.DIAMOND_HELMET);
            helper.assertTrue(blaze.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a wild one wears it");
            give(owner, blaze);
            use(other, blaze, Items.DIAMOND_HELMET);
            helper.assertTrue(blaze.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "took it from somebody else");
            int bare = blaze.getArmorValue();
            helper.assertTrue(use(owner, blaze, Items.DIAMOND_HELMET).isEmpty(), "the helmet is still in the hand");
            helper.assertTrue(blaze.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "does not wear it");
            helper.assertTrue(use(owner, blaze, Items.CARVED_PUMPKIN).is(Items.DIAMOND_HELMET), "did not give it back");
            helper.assertTrue(use(owner, blaze, Items.SKELETON_SKULL).is(Items.CARVED_PUMPKIN), "did not give the pumpkin back");
            helper.assertTrue(use(owner, blaze, Items.DIAMOND_CHESTPLATE).is(Items.DIAMOND_CHESTPLATE) && use(owner, blaze, Items.STICK).is(Items.STICK), "took something else");
            helper.assertTrue(blaze.getItemBySlot(EquipmentSlot.HEAD).is(Items.SKELETON_SKULL), "lost the skull");
            // The tests put feathers into the hat slot of Curios.
            helper.assertTrue(use(owner, blaze, Items.FEATHER).is(Items.SKELETON_SKULL) && blaze.getItemBySlot(EquipmentSlot.HEAD).is(Items.FEATHER) && use(owner, blaze, Items.SKELETON_SKULL).is(Items.FEATHER), "does not wear what Curios would");
            Bond.Order order = Bond.of(blaze).order();
            helper.assertTrue(use(owner, blaze, Items.SHEARS).getDamageValue() == 1, "the shears are as new");
            helper.assertTrue(blaze.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && Bond.of(blaze).order() == order, "still has it on, or changed its mind");
            use(owner, blaze, Items.DIAMOND_HELMET);
            armor.put(blaze, bare);
        }
        sea.run(60, tick -> {
            if (tick < 5) return false;
            armor.forEach((blaze, bare) -> helper.assertTrue(blaze.getArmorValue() == bare + 3, blaze.getType() + " has armor " + blaze.getArmorValue() + " instead of 3 more than " + bare));
            helper.assertTrue(items(sea, Items.SKELETON_SKULL).size() == 3, "skulls " + items(sea, Items.SKELETON_SKULL).size());
            return true;
        });
    }

    /** A leather cap keeps the frost away, an iron one does not. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void capsKeepWarm(GameTestHelper helper) {
        Sea sea = sea(helper, 1, 0);
        ServerPlayer owner = sea.player(6, YARD, 6);
        for (int i = 0; i < 3; i++) {
            Blaze blaze = give(owner, blaze(sea, Metal.LEAD, i * 3 - 3, 0));
            blaze.setNoAi(true);
            if (i > 0) use(owner, blaze, i == 1 ? Items.IRON_HELMET : Items.LEATHER_HELMET);
            blaze.setTicksFrozen(300);
        }
        sea.run(200, tick -> {
            for (Blaze blaze : blazes(sea, Blaze.class)) {
                ItemStack hat = blaze.getItemBySlot(EquipmentSlot.HEAD);
                if (hat.is(Items.LEATHER_HELMET)) helper.assertTrue(tick < 2 || blaze.getTicksFrozen() == 0, "frozen with a cap, " + blaze.getTicksFrozen());
                else if (tick == 3) helper.assertTrue(blaze.getTicksFrozen() > 100, "thawed at once with " + hat);
            }
            return tick > 60;
        });
    }

    /** A heart holds everything, and neither fire nor explosions harm it. Only its own metal brings it back, with all it had. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void heartComesBack(GameTestHelper helper) {
        Sea sea = sea(helper, 2, 3);
        ServerPlayer owner = sea.player(8, YARD, 8);
        MetalBlaze blaze = give(owner, blaze(sea, Metal.COPPER, 7, 0));
        blaze.setCustomName(Component.literal("Ember"));
        use(owner, blaze, Items.GOLDEN_HELMET);
        helper.assertTrue(use(owner, blaze, Items.TOTEM_OF_UNDYING).isEmpty() && Outfit.isBlessed(blaze), "no totem");
        helper.assertTrue(use(owner, blaze, Items.TOTEM_OF_UNDYING).is(Items.TOTEM_OF_UNDYING), "took a second one");
        UUID id = blaze.getUUID();
        blaze.hurt(sea.level.damageSources().playerAttack(owner), 10000);
        helper.assertTrue(!blaze.isAlive(), "the totem saved it");
        List<ItemEntity> hearts = items(sea, Content.BRISINGR_HEART.get());
        helper.assertTrue(hearts.size() == 1 && items(sea, Items.GOLDEN_HELMET).isEmpty(), "hearts " + hearts.size() + " helmets " + items(sea, Items.GOLDEN_HELMET).size());
        ItemEntity heart = hearts.get(0);
        List<Component> lines = heart.getItem().getTooltipLines(Item.TooltipContext.of(sea.level), null, net.minecraft.world.item.TooltipFlag.NORMAL);
        helper.assertTrue(lines.size() > 1 && lines.get(1).getString().equals("Ember"), "tooltip " + lines);
        heart.hurt(sea.level.damageSources().explosion(null, null), 1000);
        heart.hurt(sea.level.damageSources().lava(), 1000);
        helper.assertTrue(heart.isAlive(), "the heart is gone");
        Runnable toPool = () -> {
            heart.setPos(sea.origin.add(0, YARD - 0.5, 0));
            heart.setDeltaMovement(Vec3.ZERO);
        };
        toPool.run();
        int[] back = {0};
        sea.run(500, tick -> {
            if (tick == 100) {
                helper.assertTrue(heart.isAlive() && blazes(sea, Blaze.class).isEmpty(), "came back out of the wrong fluid");
                fill(sea);
                toPool.run();
            }
            if (tick < 100 || blazes(sea, MetalBlaze.class).isEmpty()) return false;
            if (back[0] == 0) back[0] = tick;
            if (tick < back[0] + 10) return false;
            MetalBlaze again = blazes(sea, MetalBlaze.class).get(0);
            DevTest.LOG.info("PYLONS the heart took {} ticks", back[0] - 100);
            helper.assertTrue(back[0] - 100 >= BrisingrHeart.REVIVAL - 2, "too fast");
            helper.assertTrue(blazes(sea, Blaze.class).size() == 1 && !heart.isAlive(), "more than one, or the heart is still there");
            helper.assertTrue(again.metal() == Metal.COPPER && again.getUUID().equals(id) && again.getCustomName().getString().equals("Ember") && Bond.owner(again) == owner, "somebody else: " + again + " " + Bond.of(again));
            helper.assertTrue(again.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET) && again.getHealth() == again.getMaxHealth() && !Outfit.isBlessed(again), "helmet " + again.getItemBySlot(EquipmentSlot.HEAD) + " health " + again.getHealth());
            helper.assertTrue(items(sea, Content.BRISINGR_HEART.get()).isEmpty(), "still a heart");
            return true;
        });
    }

    /** Molten copper instead of the lava in there. */
    private static void fill(Sea sea) {
        BlockPos middle = BlockPos.containing(sea.origin.add(0, YARD - 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -1, -3), middle.offset(3, 0, 3))) if (sea.level.getBlockState(pos).is(Blocks.LAVA)) sea.level.setBlock(pos, DevTest.COPPER_BLOCK.get().defaultBlockState(), 2);
    }

    /** An ordinary one comes back out of lava. Without a totem there is no heart, but the helmet drops. A Flicker or a pile has no use for either. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void ordinaryHeart(GameTestHelper helper) {
        Sea sea = sea(helper, 3, 3);
        ServerPlayer owner = sea.player(8, YARD, 8);
        Blaze blaze = give(owner, sea.add(EntityType.BLAZE, 7, YARD, 0));
        use(owner, blaze, Items.TOTEM_OF_UNDYING);
        blaze.hurt(sea.level.damageSources().generic(), 10000);
        ItemEntity heart = items(sea, Content.BRISINGR_HEART.get()).get(0);
        heart.setPos(sea.origin.add(0, YARD - 0.5, 0));
        heart.setDeltaMovement(Vec3.ZERO);
        Blaze plain = give(owner, blaze(sea, Metal.TIN, 7, 4));
        use(owner, plain, Items.IRON_HELMET);
        plain.hurt(sea.level.damageSources().generic(), 10000);
        helper.assertTrue(items(sea, Content.BRISINGR_HEART.get()).size() == 1 && items(sea, Items.IRON_HELMET).size() == 1, "one without a totem left " + items(sea, Items.IRON_HELMET).size() + " helmets");
        // Back to a Flicker.
        Blaze shrinking = give(owner, blaze(sea, Metal.ZINC, 7, -4));
        shrinking.setNoAi(true);
        use(owner, shrinking, Items.TURTLE_HELMET);
        use(owner, shrinking, Items.TOTEM_OF_UNDYING);
        for (int i = 0; i < 8 && shrinking.isAlive(); i++) use(owner, shrinking, Items.WATER_BUCKET);
        helper.assertTrue(!shrinking.isAlive() && !sea.level.getEntitiesOfClass(Flicker.class, around(sea)).isEmpty(), "did not shrink");
        helper.assertTrue(items(sea, Items.TURTLE_HELMET).size() == 1 && items(sea, Items.TOTEM_OF_UNDYING).size() == 1, "lost its things as it shrank");
        // A pile of copper.
        CopperBlaze copper = give(owner, blaze(sea, Metal.COPPER, -7, 0));
        use(owner, copper, Items.CHAINMAIL_HELMET);
        helper.assertTrue(OxidizedPile.leave(sea.level, copper), "no pile");
        copper.discard();
        helper.assertTrue(items(sea, Items.CHAINMAIL_HELMET).size() == 1, "the pile took the helmet along");
        // One that blows itself up.
        UraniumBlaze uranium = give(owner, blaze(sea, Metal.URANIUM, -7, 6));
        use(owner, uranium, Items.TOTEM_OF_UNDYING);
        Outfit.perish(sea.level, uranium);
        uranium.discard();
        helper.assertTrue(items(sea, Content.BRISINGR_HEART.get()).size() == 2, "no heart of uranium");
        sea.run(300, tick -> {
            List<Blaze> all = blazes(sea, Blaze.class);
            if (all.isEmpty()) return false;
            helper.assertTrue(all.get(0).getType() == EntityType.BLAZE && Bond.owner(all.get(0)) == owner, "somebody else: " + all);
            return true;
        });
    }

    /** In creative mode a spawn egg decides who is in there. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void eggsChangePylons(GameTestHelper helper) {
        Sea sea = sea(helper, 11, 0);
        ServerPlayer owner = sea.player(4, YARD, 0);
        BlockPos pos = BlockPos.containing(sea.origin.add(0, YARD, 0));
        java.util.function.Function<EntityType<?>, ItemStack> egg = type -> new ItemStack(java.util.Objects.requireNonNull(net.neoforged.neoforge.common.DeferredSpawnEggItem.byId(type)));
        java.util.function.Supplier<EntityType<?>> who = () -> Pylon.at(sea.level, pos) == null || Pylon.at(sea.level, pos).soul() == null ? null : Pylon.at(sea.level, pos).soul().metal() == null ? EntityType.BLAZE : Content.blaze(Pylon.at(sea.level, pos).soul().metal());
        place(owner, new ItemStack(Content.BLAZE_PYLON_ITEM.get()), pos.below());
        sea.run(100, tick -> {
            if (tick == 5) {
                helper.assertTrue(who.get() == null, "somebody is in there already");
                useOn(owner, egg.apply(EntityType.BLAZE), pos, Direction.NORTH);
                helper.assertTrue(who.get() == null, "works in survival as well");
                owner.getInventory().clearContent();
                blazes(sea, Blaze.class).forEach(net.minecraft.world.entity.Entity::discard);
                owner.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                for (Metal metal : Metal.values()) {
                    ItemStack one = egg.apply(Content.blaze(metal));
                    useOn(owner, one, pos, Direction.NORTH);
                    helper.assertTrue(who.get() == Content.blaze(metal) && one.getCount() == 1 && sea.level.getBlockState(pos).getValue(io.github.ashrielv.thebrine.pet.BlazePylon.OCCUPIED), metal + " does not work, there is " + who.get());
                }
                ItemStack named = egg.apply(EntityType.BLAZE);
                named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Penny"));
                useOn(owner, named, pos, Direction.NORTH);
                helper.assertTrue(who.get() == EntityType.BLAZE && Pylon.at(sea.level, pos).soul().name(sea.level.registryAccess()).getString().equals("Penny"), "there is " + who.get());
                // Nobody else gets in there.
                useOn(owner, egg.apply(EntityType.PIG), pos, Direction.NORTH);
                helper.assertTrue(who.get() == EntityType.BLAZE, "there is " + who.get());
                owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            }
            if (tick < 20) return false;
            helper.assertTrue(who.get() == EntityType.BLAZE && blazes(sea, Blaze.class).isEmpty(), "somebody is outside: " + blazes(sea, Blaze.class));
            return true;
        });
    }

    /** Into a pylon and out of it, by hand, as a block, as an item, and in creative mode, and nothing is missing at the end. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void pylonKeepsAll(GameTestHelper helper) {
        Sea sea = sea(helper, 4, 0);
        ServerPlayer owner = sea.player(4, YARD, 0), other = sea.player(4, YARD, 3);
        CopperBlaze blaze = give(owner, blaze(sea, Metal.COPPER, 0, 0));
        blaze.setNoAi(false);
        blaze.setCustomName(Component.literal("Penny"));
        use(owner, blaze, Items.LEATHER_HELMET);
        use(owner, blaze, Items.TOTEM_OF_UNDYING);
        blaze.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 5000));
        blaze.setHealth(11);
        UUID id = blaze.getUUID();
        Item pylon = Content.BLAZE_PYLON_ITEM.get();
        helper.assertTrue(!use(other, blaze, pylon).has(Content.SOUL.get()) && blaze.isAlive(), "somebody else took it");
        ItemStack full = use(owner, blaze, pylon);
        helper.assertTrue(full.has(Content.SOUL.get()) && blaze.isRemoved(), "not in there");
        helper.assertTrue(full.get(Content.SOUL.get()).name(sea.level.registryAccess()).getString().equals("Penny") && full.get(Content.SOUL.get()).metal() == Metal.COPPER, "the name is wrong");
        helper.assertTrue(items(sea, Items.LEATHER_HELMET).isEmpty(), "dropped its cap");
        Soul soul = full.get(Content.SOUL.get());
        // A second blaze does not fit.
        Blaze second = give(owner, sea.add(EntityType.BLAZE, 0, YARD, 4));
        owner.setItemInHand(InteractionHand.MAIN_HAND, full);
        owner.interactOn(second, InteractionHand.MAIN_HAND);
        helper.assertTrue(second.isAlive() && owner.getMainHandItem().get(Content.SOUL.get()).equals(soul), "swallowed another one");
        second.discard();
        // There may be more of them in the hand.
        Blaze third = give(owner, sea.add(EntityType.BLAZE, 0, YARD, 4));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pylon, 3));
        owner.interactOn(third, InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.getMainHandItem().getCount() == 2 && !owner.getMainHandItem().has(Content.SOUL.get()) && owner.getInventory().items.stream().anyMatch(stack -> stack.has(Content.SOUL.get())), "wrong with a stack");
        owner.getInventory().clearContent();
        // Neither Flickers nor bones.
        for (Mob mob : List.of(give(owner, sea.add(Content.FLICKER.get(), 0, YARD, -4)), sea.add(Content.BONE_BLAZE.get(), 0, YARD, -6))) {
            helper.assertTrue(!use(owner, mob, pylon).has(Content.SOUL.get()) && mob.isAlive(), mob + " is in there");
            mob.discard();
        }
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above();
        place(owner, full.copy(), floor);
        helper.assertTrue(cell(sea, pos).soul().equals(soul) && sea.level.getBlockState(pos).getValue(BlazePylon.OCCUPIED), "not in the block: " + sea.level.getBlockState(pos));
        helper.assertTrue(sea.level.getBlockState(pos).getLightEmission(sea.level, pos) == BlazePylon.LIGHT, "dark");
        // Broken, blown up, and in creative mode: it always comes along.
        for (int way = 0; way < 3; way++) {
            if (way == 2) owner.setGameMode(GameType.CREATIVE);
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            if (way == 1) sea.level.destroyBlock(pos, true);
            else helper.assertTrue(owner.gameMode.destroyBlock(pos), "cannot break it");
            owner.setGameMode(GameType.SURVIVAL);
            List<ItemEntity> dropped = items(sea, pylon);
            helper.assertTrue(dropped.size() == 1 && dropped.get(0).getItem().getCount() == 1 && soul.equals(dropped.get(0).getItem().get(Content.SOUL.get())), "way " + way + " dropped " + dropped.stream().map(ItemEntity::getItem).toList());
            dropped.get(0).hurt(sea.level.damageSources().explosion(null, null), 100);
            helper.assertTrue(dropped.get(0).isAlive(), "gone in an explosion");
            ItemStack again = dropped.get(0).getItem().copy();
            dropped.get(0).discard();
            place(owner, again, floor);
            helper.assertTrue(cell(sea, pos).soul().equals(soul), "lost on way " + way);
        }
        // Clicks on the block do not let it out, neither with an empty hand nor with something in it.
        for (ItemStack stack : List.of(ItemStack.EMPTY, new ItemStack(Items.STICK), new ItemStack(WRENCH))) click(owner, pos, stack);
        helper.assertTrue(soul.equals(cell(sea, pos).soul()) && blazes(sea, CopperBlaze.class).isEmpty(), "a click lets it out");
        // In creative mode as well, a wrench takes it along.
        for (GameType mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
            owner.setGameMode(mode);
            ItemStack taken = unscrew(owner, pos);
            helper.assertTrue(soul.equals(taken.get(Content.SOUL.get())) && items(sea, pylon).isEmpty(), "the wrench has got " + taken + " in " + mode);
            owner.setGameMode(GameType.SURVIVAL);
            place(owner, taken, floor);
        }
        ItemStack left = letOut(owner, pos);
        List<CopperBlaze> out = blazes(sea, CopperBlaze.class);
        helper.assertTrue(out.size() == 1 && out.get(0).blockPosition().equals(pos) && ItemStack.isSameItemSameComponents(left, new ItemStack(pylon)) && left.getCount() == 1, "not out, and left " + left + " " + left.getComponentsPatch());
        CopperBlaze free = out.get(0);
        helper.assertTrue(free.getUUID().equals(id) && free.getHealth() == 11 && free.getCustomName().getString().equals("Penny") && Bond.owner(free) == owner && Outfit.isBlessed(free) && free.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                && free.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET), "lost something: " + free + " health " + free.getHealth() + " " + Bond.of(free) + " " + free.getItemBySlot(EquipmentSlot.HEAD));
        helper.assertTrue(Bond.of(free).post().distManhattan(free.blockPosition()) < 2, "wants to stay at " + Bond.of(free).post());
        // An empty one drops as such, and stacks with new ones. In creative mode a wrench only takes it away.
        free.moveTo(free.getX(), free.getY(), free.getZ() - 5);
        place(owner, left, floor);
        helper.assertTrue(cell(sea, pos).soul() == null && ItemStack.isSameItemSameComponents(unscrew(owner, pos), new ItemStack(pylon)), "the wrench does not take an empty one");
        place(owner, new ItemStack(pylon), floor);
        owner.setGameMode(GameType.CREATIVE);
        helper.assertTrue(unscrew(owner, pos).isEmpty(), "got one in creative mode");
        owner.setGameMode(GameType.SURVIVAL);
        place(owner, new ItemStack(pylon), floor);
        owner.gameMode.destroyBlock(pos);
        helper.assertTrue(items(sea, pylon).size() == 1 && ItemStack.isSameItemSameComponents(items(sea, pylon).get(0).getItem(), new ItemStack(pylon)), "an empty one is different: " + items(sea, pylon).get(0).getItem().getComponentsPatch());
        // Two of the same, as in creative mode, do not share their id.
        for (int i = 0; i < 2; i++) {
            release(owner, full.copy(), pos.offset(6, -1, i * 3 - 3), Direction.UP);
        }
        sea.run(60, tick -> {
            if (tick < 5) return false;
            List<CopperBlaze> all = blazes(sea, CopperBlaze.class);
            helper.assertTrue(all.size() == 3 && all.stream().map(Mob::getUUID).distinct().count() == 3, "there are " + all);
            return true;
        });
    }

    /** Wild ones can be caught as well, and get out where there is room for them. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void wildAndCramped(GameTestHelper helper) {
        Sea sea = sea(helper, 5, 0);
        ServerPlayer player = sea.player(4, YARD, 0);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above();
        ItemStack full = use(player, blaze(sea, Metal.LEAD, 0, 0), Content.BLAZE_PYLON_ITEM.get());
        helper.assertTrue(full.has(Content.SOUL.get()), "a wild one does not fit");
        // Clicking on a wall puts it in front of that. With a ceiling above it leaves further down.
        BlockPos wall = pos.offset(0, 0, -2);
        for (int y = 0; y < 3; y++) sea.level.setBlockAndUpdate(wall.above(y), Blocks.STONE.defaultBlockState());
        sea.level.setBlockAndUpdate(wall.south().above(2), Blocks.STONE.defaultBlockState());
        release(player, full, wall.above(), Direction.SOUTH);
        Blaze blaze = blazes(sea, Blaze.class).get(0);
        helper.assertTrue(sea.level.noCollision(blaze) && blaze.blockPosition().equals(wall.south()), "in a wall at " + blaze.position() + " instead of in front of " + wall);
        // A state that does not match who is in there is put right.
        sea.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        sea.level.setBlockAndUpdate(pos, Content.BLAZE_PYLON.get().defaultBlockState().setValue(BlazePylon.OCCUPIED, true));
        sea.run(100, tick -> tick > 5 && !sea.level.getBlockState(pos).getValue(BlazePylon.OCCUPIED));
    }

    /** Without Create they only sit there: the cage is open, no fluid goes in, and nobody gets hurt. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void nothingWithoutCreate(GameTestHelper helper) {
        Sea sea = sea(helper, 6, 0);
        ServerPlayer player = sea.player(6, YARD, 6);
        List<BlockPos> all = new java.util.ArrayList<>();
        for (Metal metal : List.of(Metal.LEAD, Metal.PLATINUM, Metal.NICKEL)) {
            BlockPos floor = BlockPos.containing(sea.origin.add(all.size() * 4 - 4, YARD - 1, 0));
            place(player, use(player, blaze(sea, metal, 0, 4), Content.BLAZE_PYLON_ITEM.get()), floor);
            all.add(floor.above());
        }
        Mob husk = MetalTests.dummy(sea, -4, 1.6, 100);
        husk.setNoAi(true);
        sea.run(200, tick -> {
            if (tick < 5) return false;
            for (BlockPos pos : all) {
                helper.assertTrue(cell(sea, pos).soul() != null && cell(sea, pos).job() == null && sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), "does something at " + pos);
                helper.assertTrue(sea.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, Direction.DOWN) == null, "has a tank");
            }
            helper.assertTrue(husk.getHealth() == 100, "hurt somebody");
            if (tick == 60) {
                // An empty hand shuts it and opens it again, and it remembers that.
                BlockPos pos = all.get(0);
                click(player, pos, ItemStack.EMPTY);
                helper.assertTrue(!sea.level.getBlockState(pos).getValue(BlazePylon.OPEN) && !cell(sea, pos).isKeptOpen(), "does not shut");
                var entity = sea.level.getBlockEntity(pos);
                entity.loadWithComponents(entity.saveWithFullMetadata(sea.level.registryAccess()), sea.level.registryAccess());
                click(player, pos, new ItemStack(Items.STICK));
                helper.assertTrue(!cell(sea, pos).isKeptOpen(), "forgot that, or a stick opens it");
                click(player, pos, ItemStack.EMPTY);
            }
            return tick > 120;
        });
    }

    /** An empty one opens and shuts by hand, and takes a fire, which can turn blue and be put out again. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void fires(GameTestHelper helper) {
        lights(helper, sea(helper, 9, 0));
    }

    /** What other mods see in it is only checked if they are there. */
    static void lights(GameTestHelper helper, Sea sea) {
        ServerPlayer player = sea.player(4, YARD, 4);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above();
        place(player, new ItemStack(Content.BLAZE_PYLON_ITEM.get()), floor);
        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL), shovel = new ItemStack(Items.IRON_SHOVEL), sand = new ItemStack(Items.SOUL_SAND);
        java.util.function.Supplier<net.minecraft.world.level.block.state.BlockState> state = () -> sea.level.getBlockState(pos);
        java.util.function.BiConsumer<net.minecraft.world.level.block.Block, Boolean> is = (block, open) -> helper.assertTrue(state.get().is(block) && state.get().getValue(BlazePylon.OPEN) == open && !state.get().getValue(BlazePylon.OCCUPIED), "is " + state.get() + " instead of " + block + (open ? ", open" : ", shut"));
        sea.run(150, tick -> {
            if (tick == 3) {
                is.accept(Content.BLAZE_PYLON.get(), true);
                click(player, pos, ItemStack.EMPTY);
                is.accept(Content.BLAZE_PYLON.get(), false);
                click(player, pos, new ItemStack(Items.SOUL_SAND));
                is.accept(Content.BLAZE_PYLON.get(), false);
                sea.level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            } else if (tick == 10) {
                // Something on top of it comes and goes, which makes no difference.
                sea.level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            } else if (tick == 14) {
                sea.level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            } else if (tick == 20) {
                is.accept(Content.BLAZE_PYLON.get(), false);
                click(player, pos, flint);
                is.accept(Content.LIT_PYLON.get(), false);
                helper.assertTrue(flint.getDamageValue() == 1 && sea.level.getMaxLocalRawBrightness(pos.above()) >= 0 && state.get().getLightEmission() == 13, "the flint is as new, or it is dark");
                cooks(helper, sea, pos, true);
                click(player, pos, ItemStack.EMPTY);
                is.accept(Content.LIT_PYLON.get(), true);
                cooks(helper, sea, pos, true);
                breathes(helper, sea, pos, false);
            } else if (tick == 30) {
                is.accept(Content.LIT_PYLON.get(), true);
                int before = sand.getCount();
                click(player, pos, sand);
                is.accept(Content.SOUL_LIT_PYLON.get(), true);
                helper.assertTrue(sand.getCount() == before && state.get().getLightEmission() == 10, "used up the sand");
                cooks(helper, sea, pos, true);
                breathes(helper, sea, pos, true);
                click(player, pos, ItemStack.EMPTY);
                is.accept(Content.SOUL_LIT_PYLON.get(), false);
                cooks(helper, sea, pos, true);
                breathes(helper, sea, pos, true);
                helper.assertTrue(cell(sea, pos) != null && cell(sea, pos).soul() == null, "somebody is in there");
                click(player, pos, flint);
                is.accept(Content.SOUL_LIT_PYLON.get(), false);
                sea.level.getEntitiesOfClass(ItemEntity.class, around(sea)).forEach(ItemEntity::discard);
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) if (sea.level.getBlockState(near).is(Blocks.FIRE) || sea.level.getBlockState(near).is(Blocks.SOUL_SAND)) sea.level.removeBlock(near, false);
            } else if (tick == 40) {
                click(player, pos, shovel);
                is.accept(Content.BLAZE_PYLON.get(), false);
                helper.assertTrue(shovel.getDamageValue() == 1, "the shovel is as new");
                cooks(helper, sea, pos, false);
                breathes(helper, sea, pos, false);
                ItemStack charge = new ItemStack(Items.FIRE_CHARGE, 2);
                player.setGameMode(GameType.SURVIVAL);
                click(player, pos, charge);
                is.accept(Content.LIT_PYLON.get(), false);
                helper.assertTrue(charge.getCount() == 1, "charges " + charge.getCount());
                ItemStack down = unscrew(player, pos);
                helper.assertTrue(down.is(Content.BLAZE_PYLON_ITEM.get()) && !down.has(Content.SOUL.get()), "the wrench gives " + down);
                place(player, down, floor);
                click(player, pos, flint);
                click(player, pos, sand);
                sea.level.destroyBlock(pos, true, player);
            } else if (tick == 42) {
                helper.assertTrue(items(sea, Content.BLAZE_PYLON_ITEM.get()).size() == 1, "drops " + items(sea, Content.BLAZE_PYLON_ITEM.get()).size());
                breathes(helper, sea, pos, false);
            }
            return tick > 45;
        });
    }

    private static net.minecraft.resources.ResourceLocation id(String mod, String name) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(mod, name);
    }

    /** Whether the cooking pot of Farmer's Delight gets warm on top of it. */
    private static void cooks(GameTestHelper helper, Sea sea, BlockPos pos, boolean warm) {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id("farmersdelight", "tray_heat_sources"));
        helper.assertTrue(sea.level.getBlockState(pos).is(tag) == warm, "wrong tag for heat on " + sea.level.getBlockState(pos));
        if (!net.neoforged.fml.ModList.get().isLoaded("farmersdelight")) return;
        try {
            sea.level.setBlockAndUpdate(pos.above(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id("farmersdelight", "cooking_pot")).defaultBlockState());
            var pot = sea.level.getBlockEntity(pos.above());
            helper.assertTrue((boolean) pot.getClass().getMethod("isHeated").invoke(pot) == warm, "the pot is wrong about " + sea.level.getBlockState(pos));
            sea.level.removeBlock(pos.above(), false);
            DevTest.LOG.info("PYLONS a cooking pot on {}: {}", sea.level.getBlockState(pos), warm);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether there is the blue air of Thick Air around it. */
    private static void breathes(GameTestHelper helper, Sea sea, BlockPos pos, boolean blue) {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id("thick_air", "blue_air_providers"));
        helper.assertTrue(sea.level.getBlockState(pos).is(tag) == blue, "wrong tag for air on " + sea.level.getBlockState(pos));
        if (!net.neoforged.fml.ModList.get().isLoaded("thick_air")) return;
        try {
            Object air = Class.forName("com.leclowndu93150.thick_air.api.AirQualityHelper").getMethod("getAirQualityAtLocation", net.minecraft.world.level.Level.class, Vec3.class).invoke(null, sea.level, Vec3.atCenterOf(pos.above(2)));
            helper.assertTrue(air.toString().equals("BLUE") == blue, "the air is " + air + " over " + sea.level.getBlockState(pos));
            DevTest.LOG.info("PYLONS the air over {}: {}", sea.level.getBlockState(pos), air);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** It does not go under a block. If there is one later, its cage shuts, and whoever is in there gets upset. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void underBlock(GameTestHelper helper) {
        Sea sea = sea(helper, 7, 0);
        ServerPlayer player = sea.player(6, YARD, 6);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above(), lid = pos.above();
        ItemStack full = use(player, blaze(sea, Metal.ZINC, 0, 4), Content.BLAZE_PYLON_ITEM.get());
        sea.level.setBlockAndUpdate(lid, Blocks.STONE.defaultBlockState());
        for (ItemStack stack : List.of(full, new ItemStack(Content.BLAZE_PYLON_ITEM.get()))) {
            for (Direction side : List.of(Direction.UP, Direction.DOWN)) {
                useOn(player, stack, side == Direction.UP ? floor : lid, side);
                helper.assertTrue(sea.level.getBlockState(pos).isAir() && player.getMainHandItem() == stack && stack.getCount() == 1, "fits under a block");
            }
        }
        // Next to it there is room.
        useOn(player, new ItemStack(Content.BLAZE_PYLON_ITEM.get()), floor.east(3), Direction.UP);
        helper.assertTrue(sea.level.getBlockState(pos.east(3)).is(Content.BLAZE_PYLON.get()), "does not fit where there is room");
        sea.level.removeBlock(lid, false);
        place(player, full, floor);
        helper.assertTrue(sea.level.getBlockState(pos).is(Content.BLAZE_PYLON.get()), "does not fit after the block is gone");
        sea.run(330, tick -> {
            boolean open = sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), upset = cell(sea, pos).isUpset(sea.level);
            if (tick == 20) {
                helper.assertTrue(open && !upset, "is shut or upset without a reason");
                sea.level.setBlockAndUpdate(lid, Blocks.STONE.defaultBlockState());
                sea.level.setBlockAndUpdate(lid.east(3), Blocks.STONE.defaultBlockState());
            }
            if (tick == 24) helper.assertTrue(!open && upset && cell(sea, pos).fit(0) < Pylon.FIT, "does not mind the block on top of it: " + open + upset);
            if (tick == 24) helper.assertTrue(!cell(sea, pos.east(3)).isUpset(sea.level), "somebody in an empty one is upset");
            if (tick == 100) {
                helper.assertTrue(!open && !upset, "does not calm down, or gets out");
                // Any other change next to it is nothing new, and neither is being loaded.
                sea.level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
                sea.level.setBlockAndUpdate(lid, Blocks.GLASS.defaultBlockState());
                var entity = sea.level.getBlockEntity(pos);
                entity.loadWithComponents(entity.saveWithFullMetadata(sea.level.registryAccess()), sea.level.registryAccess());
            }
            if (tick == 110) {
                helper.assertTrue(!open && !upset, "is upset again");
                // Shut, and then open: it cannot do that.
                click(player, pos, ItemStack.EMPTY);
                helper.assertTrue(!cell(sea, pos).isUpset(sea.level), "is upset about being shut in");
                click(player, pos, ItemStack.EMPTY);
                helper.assertTrue(cell(sea, pos).isKeptOpen() && cell(sea, pos).isUpset(sea.level) && !sea.level.getBlockState(pos).getValue(BlazePylon.OPEN), "opens under a block, or does not mind");
            }
            if (tick == 180) sea.level.removeBlock(lid, false);
            if (tick < 185) return false;
            helper.assertTrue(open && !upset, "does not open without the block");
            return true;
        });
    }

    /** Its base is on whatever has been clicked, and the block at the top of its cage is the one that is in the way. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void allSides(GameTestHelper helper) {
        Sea sea = sea(helper, 8, 0);
        ServerPlayer player = sea.player(0, YARD, -8);
        // Looks to the south.
        player.setYRot(0);
        BlockPos middle = BlockPos.containing(sea.origin.add(0.5, YARD + 4, 0.5));
        Map<Direction, BlockPos> all = new java.util.EnumMap<>(Direction.class);
        sea.level.setBlockAndUpdate(middle, Blocks.STONE.defaultBlockState());
        for (Direction top : Direction.values()) {
            BlockPos pos = middle.relative(top), lid = pos.relative(top);
            ItemStack full = use(player, blaze(sea, Metal.ZINC, 5, 5), Content.BLAZE_PYLON_ITEM.get());
            sea.level.setBlockAndUpdate(lid, Blocks.STONE.defaultBlockState());
            useOn(player, full, middle, top);
            helper.assertTrue(sea.level.getBlockState(pos).isAir(), "fits between two blocks, " + top);
            sea.level.removeBlock(lid, false);
            // Whatever is next to it does not matter.
            Direction next = top.getAxis().isVertical() ? Direction.WEST : Direction.UP;
            sea.level.setBlockAndUpdate(pos.relative(next), Blocks.STONE.defaultBlockState());
            useOn(player, full, middle, top);
            var state = sea.level.getBlockState(pos);
            helper.assertTrue(state.is(Content.BLAZE_PYLON.get()), "does not fit there, " + top);
            Mount mount = Mount.of(state);
            helper.assertTrue(mount.top() == top && state.getValue(BlazePylon.FACING) == (top.getAxis().isVertical() ? Direction.NORTH : top), "points to " + mount.top() + " instead of " + top + " and looks to " + state.getValue(BlazePylon.FACING));
            var shape = state.getCollisionShape(sea.level, pos);
            double end = top.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(top.getAxis()) : 1 - shape.min(top.getAxis());
            helper.assertTrue(state.isFaceSturdy(sea.level, pos, top.getOpposite()) && !state.isFaceSturdy(sea.level, pos, top) && Math.abs(end - 13 / 16.0) < 0.001, "has another shape, " + top + " " + shape.bounds());
            Vec3 some = new Vec3(0.1, 0.9, 0.3);
            helper.assertTrue(mount.placeBack(mount.place(some)).distanceTo(some) < 0.0001 && mount.place(new Vec3(0.5, 1.5, 0.5)).distanceTo(Vec3.atCenterOf(BlockPos.ZERO.relative(top))) < 0.0001, "turns places in a wrong way, " + top);
            var turned = mount.turn().transform(some.toVector3f());
            helper.assertTrue(new Vec3(turned).distanceTo(mount.way(some)) < 0.0001, "turns pictures in another way than places, " + top);
            all.put(top, pos);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sea.run(150, tick -> {
            for (var one : all.entrySet()) {
                boolean open = sea.level.getBlockState(one.getValue()).getValue(BlazePylon.OPEN), upset = cell(sea, one.getValue()).isUpset(sea.level);
                if (tick == 20) helper.assertTrue(open && !upset, "is shut or upset without a reason, " + one.getKey());
                if (tick == 25) sea.level.setBlockAndUpdate(one.getValue().relative(one.getKey()), Blocks.STONE.defaultBlockState());
                if (tick == 30) helper.assertTrue(!open && upset, "does not mind a block at its top, " + one.getKey());
                if (tick == 100) sea.level.removeBlock(one.getValue().relative(one.getKey()), false);
                if (tick == 105) helper.assertTrue(open && !upset, "does not open again, " + one.getKey());
            }
            return tick > 105;
        });
    }

    /** Every kind of pylon has something to say behind the shift key. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void summaries(GameTestHelper helper) {
        JsonObject lang;
        try (Reader file = new InputStreamReader(Pylon.class.getResourceAsStream("/assets/the_brine/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = GsonHelper.parse(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<String> kinds = new ArrayList<>(List.of("empty", "ordinary"));
        for (Metal metal : Metal.values()) kinds.add(metal.getSerializedName());
        List<String> keys = new ArrayList<>(List.of("the_brine.prism.summary.summary"));
        for (int i = 1; i <= 2; i++) keys.addAll(List.of("the_brine.prism.summary.condition" + i, "the_brine.prism.summary.behaviour" + i));
        for (String kind : kinds) for (String part : List.of("summary", "condition1", "behaviour1", "condition2", "behaviour2")) keys.add("the_brine.pylon.summary." + kind + "." + part);
        for (String key : keys) {
            helper.assertTrue(lang.has(key), "there is no " + key);
            helper.assertTrue(lang.get(key).getAsString().chars().filter(letter -> letter == '_').count() % 2 == 0, "a highlight never ends in " + key);
        }
        helper.succeed();
    }

    /** What the clicks with a copper pylon in the hand come to. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void pipework(GameTestHelper helper) {
        BlockPos[] at = new BlockPos[9];
        for (int i = 0; i < at.length; i++) at[i] = new BlockPos(i, 0, 0);
        // The digits are clicks on containers, and what comes of them is input>outputs for each input.
        Map<String, String> all = new java.util.LinkedHashMap<>();
        all.put("0", "0>");
        all.put("0123", "0>123");
        // Twice in a row: an input. All that comes after that belongs to it.
        all.put("0122", "0>1 2>");
        all.put("0122345", "0>1 2>345");
        // Also with a click elsewhere in between, as long as it is the output of the last input.
        all.put("01213", "0>2 1>3");
        // The outputs of another input get another source, and twice in a row that is a new input as well.
        all.put("012231", "0>1 2>31");
        all.put("0122311", "2>3 1>");
        all.put("01233411", "0>2 3>4 1>");
        // One output becomes an input, and right after it the next one: the first of them is dropped.
        all.put("0123233", "0>1 3>");
        all.put("0122334", "0>1 3>4");
        // Once more turns it back, with all that it was before.
        all.put("01211", "0>12");
        all.put("01222", "0>12");
        // The very first one can move on.
        all.put("011", "1>");
        all.put("0112", "1>2");
        // No more than three.
        all.put("011223344556", "5>6");
        all.put("0122344566", "0>1 2>3 4>56");
        // Back to an earlier input.
        all.put("01223404", "0>14 2>34");
        all.put("0122303", "0>13 2>3");
        all.forEach((clicks, wanted) -> {
            Pipework pipes = new Pipework();
            for (char digit : clicks.toCharArray()) pipes.click(at[digit - '0']);
            helper.assertTrue(text(pipes).equals(wanted), clicks + " makes " + text(pipes) + " instead of " + wanted);
            helper.assertTrue(text(Pipework.load(pipes.save())).equals(wanted), clicks + " is saved as " + text(Pipework.load(pipes.save())));
        });
        Pipework full = new Pipework();
        for (int i : new int[]{0, 1, 2, 2, 3, 4, 4, 5, 6}) full.click(at[i]);
        helper.assertTrue(full.click(at[6]) == Pipework.Click.FULL && text(full).equals("0>1 2>3 4>56"), "a fourth input: " + text(full));
        helper.assertTrue(full.click(at[1]) == Pipework.Click.SHARED && full.remove(at[2]) && text(full).equals("0>1 4>561") && !full.remove(at[8]), "removed the wrong ones: " + text(full));
        full.click(at[7]);
        full.click(at[7]);
        full.tidy(at[1]::equals);
        helper.assertTrue(text(full).equals("0>1 4>561 7>"), "drops an input that a pylon gets something from: " + text(full));
        full.tidy(at[8]::equals);
        helper.assertTrue(text(full).equals("0>1 4>561"), "keeps an input that goes nowhere: " + text(full));
        helper.succeed();
    }

    private static String text(Pipework pipes) {
        return String.join(" ", pipes.routes().stream().map(route -> route.input().getX() + ">" + String.join("", route.outputs().stream().map(pos -> "" + pos.getX()).toList())).toList());
    }

    /** A prism does not shut a pylon, and without Create the blaze only sits in there below it. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void prismWithoutCreate(GameTestHelper helper) {
        Sea sea = sea(helper, 10, 0);
        ServerPlayer player = sea.player(6, YARD, 6);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above();
        sea.level.setBlockAndUpdate(floor, Blocks.REDSTONE_BLOCK.defaultBlockState());
        place(player, use(player, blaze(sea, Metal.IRON, 0, 4), Content.BLAZE_PYLON_ITEM.get()), floor);
        useOn(player, new ItemStack(Content.BLAZE_PRISM_ITEM.get()), pos, Direction.NORTH);
        helper.assertTrue(io.github.ashrielv.thebrine.prism.BlazePrism.on(sea.level, pos, sea.level.getBlockState(pos)) != null, "no prism");
        ItemStack rod = new ItemStack(Content.FLICKERING_ROD.get()), bars = new ItemStack(Items.IRON_BARS), iron = new ItemStack(Items.IRON_INGOT), glass = new ItemStack(Items.GLASS);
        CraftingInput grid = CraftingInput.of(3, 3, NonNullList.of(ItemStack.EMPTY, bars, new ItemStack(Items.AMETHYST_CLUSTER), bars, iron, rod, iron, glass, iron, glass));
        var found = helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, helper.getLevel());
        helper.assertTrue(found.size() == 1 && found.getFirst().value().assemble(grid, helper.getLevel().registryAccess()).is(Content.BLAZE_PRISM_ITEM.get()), "recipes: " + found);
        sea.run(150, tick -> {
            if (tick < 100) return false;
            helper.assertTrue(cell(sea, pos).soul() != null && !BlazePylon.isCovered(sea.level, pos, sea.level.getBlockState(pos)) && sea.level.getBlockState(pos).getValue(BlazePylon.OPEN) && !cell(sea, pos).ascent().isAway(), "not just sitting there: " + sea.level.getBlockState(pos));
            sea.level.destroyBlock(pos.above(), true);
            helper.assertTrue(sea.level.getBlockState(pos.above(2)).isAir() && items(sea, Content.BLAZE_PRISM_ITEM.get()).size() == 1, "does not come off in one piece");
            return true;
        });
    }

    /** Hoods and pipes are there without Create, and connect, but nobody goes anywhere. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void hoodWithoutCreate(GameTestHelper helper) {
        Sea sea = sea(helper, 16, 0);
        ServerPlayer player = sea.player(6, YARD, 6);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0)), pos = floor.above();
        sea.level.setBlockAndUpdate(floor, Blocks.REDSTONE_BLOCK.defaultBlockState());
        place(player, use(player, blaze(sea, Metal.IRON, 0, 4), Content.BLAZE_PYLON_ITEM.get()), floor);
        useOn(player, new ItemStack(Content.BLAZE_HOOD_ITEM.get()), pos, Direction.NORTH);
        useOn(player, new ItemStack(Content.CAGED_PIPE_ITEM.get()), pos.above(), Direction.UP);
        useOn(player, new ItemStack(Content.BLAZE_PRISM_ITEM.get()), pos.above(2), Direction.UP);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var hood = io.github.ashrielv.thebrine.hood.BlazeHood.at(sea.level, pos, sea.level.getBlockState(pos));
        helper.assertTrue(hood != null && hood.network() != null, "no network without Create");
        // There are no tether links, so this does it.
        useOn(player, new ItemStack(Content.BLAZE_HOOD_ITEM.get()), pos.above(), Direction.NORTH);
        useOn(player, player.getMainHandItem(), pos.above(3), Direction.NORTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ItemStack iron = new ItemStack(Items.IRON_INGOT), glass = new ItemStack(Items.TINTED_GLASS), gold = new ItemStack(Items.GOLD_INGOT), no = ItemStack.EMPTY;
        for (var grid : java.util.List.of(CraftingInput.of(3, 3, NonNullList.of(no, iron, glass, iron, gold, no, gold, iron, glass, iron)), CraftingInput.of(3, 3, NonNullList.of(no, iron, glass, iron, gold, new ItemStack(Items.SOUL_SAND), gold, iron, new ItemStack(Items.FURNACE), iron)))) {
            var found = helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, helper.getLevel());
            ItemStack made = found.size() == 1 ? found.getFirst().value().assemble(grid, helper.getLevel().registryAccess()) : no;
            helper.assertTrue(made.is(Content.BLAZE_HOOD_ITEM.get()) && made.getCount() == 1 || made.is(Content.CAGED_PIPE_ITEM.get()) && made.getCount() == 10, "makes " + made);
        }
        CraftingInput coil = CraftingInput.of(2, 1, java.util.List.of(new ItemStack(Content.CAGED_PIPE_ITEM.get()), gold));
        helper.assertTrue(helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, coil, helper.getLevel()).stream().filter(recipe -> recipe.value().assemble(coil, helper.getLevel().registryAccess()).is(Content.COILED_PIPE_ITEM.get())).count() == 1, "no coiled pipe out of that");
        sea.run(150, tick -> {
            if (tick < 80) return false;
            helper.assertTrue(hood.status() == io.github.ashrielv.thebrine.hood.HoodEntity.Status.LINKED && cell(sea, pos).soul() != null && !cell(sea, pos).ascent().isAway(), "not just sitting there: " + hood.status());
            return true;
        });
    }

    /** Without Create, Embers and Better Respawn it is made of gold and netherite. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void recipe(GameTestHelper helper) {
        crafts(helper, Items.GOLD_INGOT, Items.NETHERITE_INGOT);
        helper.succeed();
    }

    static void crafts(GameTestHelper helper, Item plate, Item core) {
        ItemStack rod = new ItemStack(Content.FLICKERING_ROD.get()), b = new ItemStack(plate), c = new ItemStack(core);
        CraftingInput grid = CraftingInput.of(3, 3, NonNullList.of(ItemStack.EMPTY, rod, b, rod, b, c, b, rod, b, rod));
        var found = helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, helper.getLevel());
        helper.assertTrue(found.size() == 1 && found.get(0).value().assemble(grid, helper.getLevel().registryAccess()).is(Content.BLAZE_PYLON_ITEM.get()), "recipes: " + found);
        long all = helper.getLevel().getRecipeManager().getRecipes().stream().filter(recipe -> recipe.value().getResultItem(helper.getLevel().registryAccess()).is(Content.BLAZE_PYLON_ITEM.get())).count();
        helper.assertTrue(all == 1, "there are " + all + " recipes");
    }

    static Pylon cell(Sea sea, BlockPos pos) {
        return Pylon.at(sea.level, pos);
    }

    static void place(ServerPlayer player, ItemStack stack, BlockPos floor) {
        // A bronze one is only for planning its patrol otherwise.
        boolean sneaks = io.github.ashrielv.thebrine.compat.CreateMod.isPlacedSneaking(stack);
        if (sneaks) player.setShiftKeyDown(true);
        useOn(player, stack, floor, Direction.UP);
        if (sneaks) player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** While sneaking, because otherwise that would put it down. Returns what is in their hand after that. */
    static ItemStack release(ServerPlayer player, ItemStack full, BlockPos floor, Direction side) {
        player.setShiftKeyDown(true);
        useOn(player, full, floor, side);
        player.setShiftKeyDown(false);
        ItemStack left = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return left;
    }

    /** Takes a pylon down, and lets out whoever is in there right where it was. */
    static ItemStack letOut(ServerPlayer player, BlockPos pos) {
        return release(player, unscrew(player, pos), pos.below(), Direction.UP);
    }

    /** Takes a pylon down with a wrench. Returns the item. */
    static ItemStack unscrew(ServerPlayer player, BlockPos pos) {
        player.getInventory().clearContent();
        player.setShiftKeyDown(true);
        useOn(player, new ItemStack(WRENCH), pos, Direction.UP);
        player.setShiftKeyDown(false);
        if (!player.level().getBlockState(pos).isAir()) throw new IllegalStateException("The wrench does not take it down");
        ItemStack taken = player.getInventory().items.stream().filter(stack -> stack.is(Content.BLAZE_PYLON_ITEM.get())).findFirst().orElse(ItemStack.EMPTY).copy();
        player.getInventory().clearContent();
        return taken;
    }

    static void click(ServerPlayer player, BlockPos pos, ItemStack stack) {
        useOn(player, stack, pos, Direction.UP);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    static void useOn(ServerPlayer player, ItemStack stack, BlockPos pos, Direction side) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false));
    }
}
