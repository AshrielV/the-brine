package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.HurledRod;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MoltenGlob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** How the metal ones get along with owners, walls, and those that fear them. */
@GameTestHolder("the_brine_pets")
@PrefixGameTestTemplate(false)
public final class PetTests {
    private static final int YARD_SIZE = 26;

    private PetTests() {
    }

    /** Gives a pet to someone without all the buckets. */
    private static <T extends Mob> T give(ServerPlayer owner, T pet) {
        pet.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.FOLLOW, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    /** Drowned swap their navigation all the time, and must neither stand still nor be afraid forever. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void drownedFearSilver(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        MetalFlicker flicker = sea.add(Content.flicker(Metal.SILVER), 0, YARD, 0);
        flicker.setNoAi(true);
        var drowned = sea.add(EntityType.DROWNED, 3, YARD, 0);
        drowned.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        int[] away = {0};
        sea.run(600, tick -> {
            if (away[0] == 0 && tick > 20 && drowned.distanceTo(flicker) > 8) {
                away[0] = tick;
                flicker.discard();
            }
            if (away[0] == 0 || tick < away[0] + 260) return false;
            helper.assertTrue(drowned.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.isRunning() && goal.getGoal().getClass().getSimpleName().equals("ShunSilverGoal")), "still afraid");
            DevTest.LOG.info("the drowned got away after {} ticks", away[0]);
            return true;
        });
    }

    /** What pets have shot passes their owner by, also when the pet is gone before it arrives. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void shotsRememberTheirPet(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(8, YARD, 0);
        Husk victim = dummy(sea, 10.5, 0, 200);
        MetalFlicker silver = give(owner, flicker(sea, Metal.SILVER, 0, 0));
        MetalBlaze lead = give(owner, blaze(sea, Metal.LEAD, 1, 0));
        MetalFlicker glob = give(owner, flicker(sea, Metal.LEAD, -1, 0));
        Map<Class<? extends Projectile>, Mob> pets = Map.of(SilverSpike.class, silver, HurledRod.class, lead, MoltenGlob.class, glob);
        int[] gone = {0, 0};
        sea.run(800, tick -> {
            victim.clearFire();
            pets.forEach((shot, pet) -> {
                if (pet.isRemoved()) return;
                pet.setTarget(victim);
                if (sea.level.getEntitiesOfClass(shot, around(sea)).isEmpty()) return;
                pet.discard();
                gone[0]++;
                gone[1] = tick;
            });
            helper.assertTrue(owner.getHealth() == 20 && !owner.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the owner got hurt after " + gone[0]);
            if (gone[0] < 3 || tick < gone[1] + 80) return false;
            DevTest.LOG.info("shots without their pets: the victim lost {}", 200 - victim.getHealth());
            // A tenth of its health from the spike, and most of the 6 from the rod.
            helper.assertTrue(victim.getHealth() < 200 - 25, "not everything arrived, health " + victim.getHealth());
            return true;
        });
    }

    /** Over a wall and down again. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void blazesGetOverWalls(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        for (int z = -14; z <= 14; z++) for (int y = 0; y < 5; y++) sea.level.setBlock(BlockPos.containing(sea.origin).offset(5, YARD + y, z), Blocks.STONE.defaultBlockState(), 2);
        Husk victim = dummy(sea, 10, 0, 200);
        MetalBlaze blaze = blaze(sea, Metal.LEAD, 0, 0);
        reach(sea, victim, blaze, "over the wall");
    }

    /** Through a door that is just high enough. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void blazesUseDoors(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        room(sea);
        Husk victim = dummy(sea, 10, 0, 200);
        MetalBlaze blaze = blaze(sea, Metal.IRON, 0, -6);
        reach(sea, victim, blaze, "through the door");
    }

    private static void reach(Sea sea, Husk victim, MetalBlaze blaze, String way) {
        sea.run(800, tick -> {
            victim.clearFire();
            victim.setHealth(200);
            blaze.setTarget(victim);
            if (tick % 100 == 0) DevTest.LOG.info("{}: at {} after {} ticks", way, sea.offset(blaze), tick);
            if (blaze.distanceTo(victim) > 3.5 || !blaze.hasLineOfSight(victim)) return false;
            DevTest.LOG.info("{} in {} ticks", way, tick);
            return true;
        });
    }

    /** A closed room of 5 by 5 around (10, 0) with a door towards -z. */
    private static void room(Sea sea) {
        BlockPos middle = BlockPos.containing(sea.origin).offset(10, YARD, 0);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, 0, -3), middle.offset(3, 3, 3))) {
            BlockPos at = pos.subtract(middle);
            boolean wall = Math.abs(at.getX()) == 3 || Math.abs(at.getZ()) == 3 || at.getY() == 3, door = at.getX() == 0 && at.getZ() == -3 && at.getY() < 2;
            if (wall && !door) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
    }

    /** It comes to its owner, through a door too, although it could stay with another pet. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldBlazeFollows(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        room(sea);
        ServerPlayer owner = sea.player(10, YARD, 0);
        var wolf = sea.add(EntityType.WOLF, -12, YARD, -4);
        wolf.tame(owner);
        wolf.setOrderedToSit(true);
        wolf.setHealth(4);
        GoldBlaze blaze = give(owner, blaze(sea, Metal.GOLD, -10, -4));
        sea.run(800, tick -> {
            if (tick % 100 == 0) DevTest.LOG.info("gold blaze at {} after {} ticks, tied to {}", sea.offset(blaze), tick, blaze.other());
            if (blaze.other() != owner) return false;
            DevTest.LOG.info("gold blaze is with its owner after {} ticks", tick);
            return true;
        });
    }

    /** Badly hurt or not, it has no use for a pool. Only Flickers without a metal do. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void leadFlickerFightsOn(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(YARD_SIZE, -11, 0, 2, 2);
        Husk victim = dummy(sea, 3, 0, 200);
        LeadFlicker flicker = flicker(sea, Metal.LEAD, 0, 0);
        int[] spins = {0};
        sea.run(400, tick -> {
            victim.clearFire();
            flicker.setTarget(victim);
            if (tick == 5) flicker.hurt(flicker.damageSources().generic(), flicker.getHealth() - 4);
            if (tick > 5 && flicker.moves().is(Move.SPIN)) spins[0]++;
            helper.assertTrue(!flicker.isBathing() && flicker.distanceTo(victim) < 9, "ran away to " + sea.offset(flicker));
            return tick >= 350 && spins[0] > 60;
        });
    }

    /** Killed before anyone saw it, it still shows what has died there. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void silverShowsWhenItDies(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        SilverBlaze blaze = blaze(sea, Metal.SILVER, 0, 0);
        sea.run(150, tick -> {
            if (tick < 40) return false;
            helper.assertTrue(blaze.isInvisible(), "visible from the start");
            blaze.hurt(blaze.damageSources().generic(), 1000);
            helper.assertTrue(blaze.isDeadOrDying() && !blaze.isInvisible(), "nobody sees it die");
            return true;
        });
    }

    /** Pets keep to the rules of the server while their owner is away, but strangers do not become friends by that. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void petsKnowTheRules(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer stranger = sea.player(4, YARD, 0);
        MetalFlicker pet = sea.add(Content.flicker(Metal.GOLD), 0, YARD, 0);
        pet.setData(Content.BOND, new Bond(UUID.randomUUID(), Bond.Order.STAY, pet.blockPosition(), 0, Optional.empty()));
        sea.run(100, tick -> {
            var server = sea.level.getServer();
            boolean pvp = server.isPvpAllowed();
            server.setPvpAllowed(true);
            boolean spared = Bond.protects(pet, stranger);
            server.setPvpAllowed(false);
            boolean peaceful = Bond.protects(pet, stranger), friends = Bond.befriends(pet, stranger);
            server.setPvpAllowed(pvp);
            helper.assertTrue(!spared && peaceful && !friends, "spared " + spared + ", without pvp " + peaceful + ", friends " + friends);
            return true;
        });
    }

    /** Nuggets, ingots and nothing else. */
    @GameTest(template = "pad", timeoutTicks = 60)
    public static void eatTheirMetal(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, -3);
        for (Mob pet : new Mob[]{give(owner, flicker(sea, Metal.IRON, 1, 0)), give(owner, blaze(sea, Metal.IRON, -1, 0))}) {
            pet.setNoAi(true);
            pet.setHealth(3);
            helper.assertTrue(MetalTests.use(owner, pet, Items.IRON_NUGGET).isEmpty() && pet.getHealth() == 4, "a nugget: " + pet.getHealth());
            helper.assertTrue(MetalTests.use(owner, pet, Items.IRON_INGOT).isEmpty() && pet.getHealth() == 13, "an ingot: " + pet.getHealth());
            helper.assertTrue(!MetalTests.use(owner, pet, Items.GOLD_INGOT).isEmpty() && pet.getHealth() == 13, "gold: " + pet.getHealth());
            pet.setHealth(pet.getMaxHealth());
            helper.assertTrue(!MetalTests.use(owner, pet, Items.IRON_INGOT).isEmpty(), "ate without need");
        }
        helper.succeed();
    }

    /** The ray does nothing to somebody behind a shield, but to somebody without one it does. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void shieldStopsRay(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        MetalBlaze blaze = blaze(sea, Metal.DAWNSTONE, 7, 0);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        int[] rays = {0}, open = {0};
        boolean[] ray = {false};
        sea.run(480, tick -> {
            if (tick < 65) return false;
            blaze.setTarget(player);
            boolean guards = rays[0] < 2;
            player.lookAt(EntityAnchorArgument.Anchor.EYES, blaze.getEyePosition());
            if (guards && !player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            if (!guards && player.isUsingItem()) player.stopUsingItem();
            boolean now = blaze.moves().is(Move.RAY) && blaze.moves().ticks() > 24;
            if (now && !ray[0]) (guards ? rays : open)[0]++;
            ray[0] = now;
            if (guards) helper.assertTrue(player.getHealth() == 20, "went through the shield, health " + player.getHealth());
            if (open[0] == 0) return false;
            helper.assertTrue(player.getHealth() < 20, "missed without a shield");
            return true;
        });
    }

    /** One of gold stays where it was told to, even if there is somebody to run from and somebody to help. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void goldStays(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, -12);
        MetalFlicker flicker = give(owner, flicker(sea, Metal.GOLD, 3, 0));
        MetalBlaze blaze = give(owner, blaze(sea, Metal.GOLD, -3, 0));
        MetalBlaze friend = give(owner, blaze(sea, Metal.IRON, 0, 9));
        friend.setNoAi(true);
        Husk husk = dummy(sea, 0, 4, 500);
        for (Mob pet : new Mob[]{flicker, blaze}) pet.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.STAY, pet.blockPosition(), 0, Optional.empty()));
        double[] far = {0, 0};
        sea.run(660, tick -> {
            friend.setHealth(10);
            owner.setHealth(20);
            if (tick % 100 == 50) husk.setPos(sea.origin.add(tick % 200 == 50 ? 4.5 : -4.5, YARD, 1));
            if (tick > 200) {
                flicker.setTarget(husk);
                blaze.setTarget(husk);
            }
            far[0] = Math.max(far[0], sea.offset(flicker).subtract(3, 0, 0).horizontalDistance());
            far[1] = Math.max(far[1], sea.offset(blaze).subtract(-3, 0, 0).horizontalDistance());
            if (tick < 640) return false;
            DevTest.LOG.info("gold stayed within {} and {} blocks", far[0], far[1]);
            helper.assertTrue(far[0] < 2.5 && far[1] < 2.5, "went " + far[0] + " and " + far[1] + " blocks away");
            return true;
        });
    }

    /** Once their owner is fine they look after the others, and after themselves all the time. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void goldHealsOthers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, -4);
        MetalFlicker flicker = give(owner, flicker(sea, Metal.GOLD, 3, 0));
        MetalBlaze friend = give(owner, blaze(sea, Metal.IRON, 0, 5));
        friend.setNoAi(true);
        friend.setHealth(8);
        flicker.setHealth(4);
        sea.run(880, tick -> {
            owner.setHealth(20);
            if (friend.getHealth() > 14 && flicker.getHealth() > 6) {
                DevTest.LOG.info("gold healed its friend to {} and itself to {} in {} ticks", friend.getHealth(), flicker.getHealth(), tick);
                return true;
            }
            return false;
        });
    }
}
