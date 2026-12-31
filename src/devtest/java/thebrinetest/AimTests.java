package thebrinetest;

import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.AttackMode;
import io.github.ashrielv.thebrine.compat.tether.Lock;
import io.github.ashrielv.thebrine.compat.tether.ReachMode;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static thebrinetest.Sea.YARD;

/** What turrets go for, and what does not stop them. */
@GameTestHolder("the_brine_tether")
@PrefixGameTestTemplate(false)
public final class AimTests {
    private AimTests() {
    }

    /** Something on what the seeker holds keeps the tether from tipping over, so the seeker does that. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "panel")
    public static void leansForItsTether(GameTestHelper helper) {
        Inside.ceiling(helper);
    }

    /** One without a name stands for all players but the owner, and any other one for whoever that is, even if that is the owner. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "heads")
    public static void readsHeads(GameTestHelper helper) {
        Inside.heads(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1300, batch = "digs")
    public static void leadDigs(GameTestHelper helper) {
        Inside.digs(helper, 38, Metal.LEAD, false, Blocks.STONE);
    }

    @GameTest(template = "pad", timeoutTicks = 1300, batch = "digs")
    public static void dawnstoneDigs(GameTestHelper helper) {
        Inside.digs(helper, 39, Metal.DAWNSTONE, true, Blocks.STONE);
    }

    @GameTest(template = "pad", timeoutTicks = 1300, batch = "digs")
    public static void platinumDigs(GameTestHelper helper) {
        Inside.digs(helper, 40, Metal.PLATINUM, false, Blocks.STONE);
    }

    /** With lava its fireballs get through soft things. */
    @GameTest(template = "pad", timeoutTicks = 1300, batch = "shoots")
    public static void ordinaryOnesDig(GameTestHelper helper) {
        Inside.digs(helper, 41, null, true, Blocks.DIRT);
    }

    @GameTest(template = "pad", timeoutTicks = 1300, batch = "shoots")
    public static void uraniumDigs(GameTestHelper helper) {
        Inside.uranium(helper);
    }

    /** Those that do not break anything do not even try, and neither does lead with something that is too hard. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "shoots")
    public static void othersWait(GameTestHelper helper) {
        Inside.waits(helper, 43, Metal.SILVER, Blocks.STONE);
    }

    /** Without lava they do not. */
    @GameTest(template = "pad", timeoutTicks = 500, batch = "shoots")
    public static void smallOnesWait(GameTestHelper helper) {
        Inside.waits(helper, 47, null, Blocks.DIRT);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "shoots")
    public static void leadKnowsItsLimits(GameTestHelper helper) {
        Inside.waits(helper, 44, Metal.LEAD, Blocks.OBSIDIAN);
    }

    /** It does not shoot through the ship that it is on, no matter how many joints there are in between. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "parts")
    public static void sparesWhatHoldsIt(GameTestHelper helper) {
        Inside.spares(helper);
    }

    /** A block in the link: in the world only where it sees one, and on a ship also deep inside. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "parts")
    public static void findsParts(GameTestHelper helper) {
        Inside.parts(helper);
    }

    static final class Inside {
        static int left(Sea sea, BlockPos from, BlockPos to, Block block) {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) if (sea.level.getBlockState(pos).is(block)) count++;
            return count;
        }

        static void ceiling(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 36, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            SeekerTests.Inside.Base base = SeekerTests.Inside.base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = SeekerTests.Inside.upright(sea, player, base.pos, null);
            BlockPos stand = base.pos.above(), roof = turret.tether.above(3);
            Mob mob = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 10.5, 0.5, 400));
            mob.moveTo(sea.origin.add(10.5, YARD + 9.5, 0.5));
            Runnable log = () -> DevTest.LOG.info("AIM ceiling: {}, its tether is {}, leans over by {}, tips over by {}, lost {}", base.mood(), turret.mood(), SeekerTests.Inside.lean(sea, turret.tether), SeekerTests.Inside.tip(turret), PrismTests.Inside.lost(mob));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                // The arm is along the axis over which the platform will lean.
                PrismPowerTests.Inside.wall(sea, stand.east(), stand.east(4), Blocks.IRON_BLOCK);
                PrismPowerTests.Inside.wall(sea, stand.east(4), new BlockPos(stand.getX() + 4, roof.getY(), stand.getZ()), Blocks.IRON_BLOCK);
                PrismPowerTests.Inside.wall(sea, roof.offset(-3, 0, -3), roof.offset(4, 0, 3), Blocks.IRON_BLOCK);
                sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(stand.west()).minmax(new AABB(roof.offset(-3, 0, -3))).minmax(new AABB(roof.offset(4, 0, 3)))));
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            plan.then(PrismTests.Inside.UP + 100, () -> {
                turret.tether = base.moved(turret.tether);
                log.run();
                base.is("aimed");
                turret.is("aimed");
                double lean = SeekerTests.Inside.lean(sea, turret.tether);
                helper.assertTrue(lean > 8 && lean < 40 && PrismTests.Inside.lost(mob) > 5, "does not help it: leans over by " + lean);
                base.seeker().choose(Lock.SEEKER);
            });
            plan.then(60, () -> heal(mob));
            plan.then(100, () -> {
                log.run();
                helper.assertTrue(!turret.mood().startsWith("aimed") && SeekerTests.Inside.lean(sea, turret.tether) < 0.6 && PrismTests.Inside.lost(mob) == 0, "leans over although it is locked");
            });
            sea.run(700, plan::run);
        }

        /** So that nothing counts that has happened before. */
        static void heal(LivingEntity one) {
            one.clearFire();
            one.setHealth(400);
        }

        static ItemStack head(ServerPlayer whose) {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            if (whose != null) head.set(DataComponents.PROFILE, new ResolvableProfile(whose.getGameProfile()));
            return head;
        }

        static void heads(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 37, 26);
            ServerPlayer owner = sea.player(-14, YARD, 6), near = sea.player(10.5, YARD, 6.5), far = sea.player(16.5, YARD, -6.5);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, owner, CreateTests.Inside.at(sea, 0, 0), null, 128);
            turret.lever(Direction.EAST, true);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 8.5, 0.5, 400));
            List<LivingEntity> all = List.of(owner, near, far, husk);
            for (ServerPlayer one : List.of(owner, near, far)) one.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            boolean pvp = helper.getLevel().getServer().isPvpAllowed();
            Plan plan = new Plan();
            java.util.function.BiConsumer<String, LivingEntity> only = (what, one) -> {
                plan.then(30, () -> all.forEach(Inside::heal));
                plan.then(60, () -> {
                    DevTest.LOG.info("AIM heads, {}: {}, lost {}", what, turret.mood(), all.stream().map(some -> some.getName().getString() + " " + PrismTests.Inside.lost(some)).toList());
                    for (LivingEntity some : all) helper.assertTrue(PrismTests.Inside.lost(some) > 0 == (some == one), what + ": " + some.getName().getString() + " lost " + PrismTests.Inside.lost(some));
                });
            };
            plan.then(30, () -> {
                turret.find();
                helper.getLevel().getServer().setPvpAllowed(true);
            });
            plan.then(PrismTests.Inside.UP, () -> {
                sea.put(owner, 11.5, YARD, -0.5);
                husk.moveTo(sea.origin.add(8.5, YARD, -5.5));
                turret.link().choose(AttackMode.ALL);
                turret.filter(head(null));
            });
            only.accept("anybody", near);
            plan.then(0, () -> turret.filter(head(far)));
            only.accept("the far one", far);
            plan.then(0, () -> turret.filter(head(owner)));
            only.accept("the owner", owner);
            // The server says that players can not fight each other, but one can still do that to oneself.
            plan.then(0, () -> helper.getLevel().getServer().setPvpAllowed(false));
            only.accept("the owner without pvp", owner);
            plan.then(0, () -> turret.filter(head(far)));
            only.accept("the far one without pvp", null);
            plan.then(0, () -> {
                helper.getLevel().getServer().setPvpAllowed(true);
                turret.filter(SeekerTests.Inside.list(true, head(near), new ItemStack(Items.HUSK_SPAWN_EGG)));
            });
            only.accept("everybody but the near one and husks", far);
            // There it only is a block, and that has nothing to do with it.
            plan.then(0, () -> {
                turret.link().choose(AttackMode.HOSTILE);
                turret.filter(head(far));
            });
            only.accept("hostile", husk);
            sea.run(1300, tick -> {
                boolean done = plan.run(tick);
                if (done) helper.getLevel().getServer().setPvpAllowed(pvp);
                return done;
            });
        }

        /** Lava for an ordinary one. */
        static void fuel(Sea sea, BlockPos pylon, Metal metal) {
            if (metal != null) PrismTests.Inside.fuel(sea, pylon, metal.getSerializedName());
            else sea.helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pylon, Mount.of(sea.level.getBlockState(pylon)).top().getOpposite()).fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "takes no lava");
        }

        static void digs(GameTestHelper helper, int area, Metal metal, boolean fueled, Block block) {
            Sea sea = CreateTests.Inside.sea(helper, area, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, 0, 0), metal, 128);
            turret.lever(Direction.EAST, true);
            BlockPos from = CreateTests.Inside.at(sea, 7, -3), to = CreateTests.Inside.at(sea, 8, 3).above(4);
            PrismPowerTests.Inside.wall(sea, from, to, block);
            int whole = left(sea, from, to, block);
            // The one behind the wall is closer than the one that it sees.
            Mob behind = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 11.5, 0.5, 400)), open = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 10.5, 9.5, 400));
            Runnable log = () -> DevTest.LOG.info("AIM digs, {}: {}, fires {}, {} of {} left, the one behind it lost {}, the other one {}", metal, turret.mood(), turret.fires(), left(sea, from, to, block), whole, PrismTests.Inside.lost(behind), PrismTests.Inside.lost(open));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                if (fueled) fuel(sea, turret.pylon, metal);
                if (metal == Metal.DAWNSTONE) turret.link().choose(ReachMode.MOBS);
            });
            plan.then(PrismTests.Inside.UP + 100, () -> {
                log.run();
                turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(open) > 0 && PrismTests.Inside.lost(behind) == 0 && left(sea, from, to, block) == whole, "does not start with the one that it sees");
                open.discard();
            });
            plan.then(500, () -> {
                log.run();
                if (behind.isAlive()) turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(behind) > 0 && left(sea, from, to, block) < whole, "does not get through");
            });
            sea.run(1000, plan::run);
        }

        /** Its shots are too large for being close to them. */
        static void uranium(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 42, 48);
            ServerPlayer player = sea.player(-34, YARD, 6);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, -26, 0), Metal.URANIUM, 128);
            turret.lever(Direction.EAST, true);
            BlockPos from = CreateTests.Inside.at(sea, 4, -3), to = CreateTests.Inside.at(sea, 5, 3).above(5);
            PrismPowerTests.Inside.wall(sea, from, to, Blocks.STONE);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 26.5, 0.5, 400));
            Plan plan = new Plan();
            plan.then(30, () -> turret.find());
            // Without fuel it does not break anything.
            plan.then(PrismTests.Inside.UP + 260, () -> {
                DevTest.LOG.info("AIM uranium: {}, {} left", turret.mood(), left(sea, from, to, Blocks.STONE));
                turret.is("blocked");
                PrismTests.Inside.fuel(sea, turret.pylon, "uranium");
            });
            plan.then(300, () -> {
                DevTest.LOG.info("AIM uranium with fuel: {}, {} left, lost {}", turret.mood(), left(sea, from, to, Blocks.STONE), PrismTests.Inside.lost(husk));
                turret.is("aimed");
                helper.assertTrue(left(sea, from, to, Blocks.STONE) < 84, "does not break the wall");
            });
            sea.run(900, plan::run);
        }

        static void waits(GameTestHelper helper, int area, Metal metal, Block block) {
            Sea sea = CreateTests.Inside.sea(helper, area, 26);
            ServerPlayer player = sea.player(-14, YARD, 6);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, 0, 0), metal, 128);
            turret.lever(Direction.EAST, true);
            PrismPowerTests.Inside.wall(sea, CreateTests.Inside.at(sea, 7, -3), CreateTests.Inside.at(sea, 8, 3).above(4), block);
            PrismTests.Inside.still(PrismTests.Inside.target(sea, 11.5, 0.5, 400));
            Plan plan = new Plan();
            plan.then(30, turret::find);
            plan.then(PrismTests.Inside.UP + 100, () -> {
                turret.is("blocked");
                helper.assertTrue(!turret.fires(), "shoots at a wall");
            });
            sea.run(400, plan::run);
        }

        static void spares(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 45, 26);
            ServerPlayer player = sea.player(-10, YARD, 10);
            SeekerTests.Inside.Base base = SeekerTests.Inside.base(sea, player, CreateTests.Inside.at(sea, 0, 0), 64);
            TetherTests.Inside.Turret turret = SeekerTests.Inside.upright(sea, player, base.pos, Metal.LEAD);
            BlockPos stand = base.pos.above(), from = stand.offset(-4, 0, -6), to = stand.offset(4, 5, -6);
            Mob husk = TetherTests.Inside.strong(PrismTests.Inside.target(sea, 14.5, 2.5, 400));
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                PrismPowerTests.Inside.wall(sea, stand.north(), stand.north(6), Blocks.STONE);
                PrismPowerTests.Inside.wall(sea, from, to, Blocks.STONE);
                // Otherwise the seeker would turn so far that the turret looks past it, or lean back until it looks out below it.
                for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-3, 0, -5), stand.offset(3, 0, 0))) if (sea.level.getBlockState(pos).isAir()) sea.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                for (int side = -4; side <= 4; side += 8) PrismPowerTests.Inside.wall(sea, stand.offset(side, 0, -5), stand.offset(side, 5, 0), Blocks.STONE);
                sea.level.addFreshEntity(new SuperGlueEntity(sea.level, new AABB(stand.west()).minmax(new AABB(from)).minmax(new AABB(to)).minmax(new AABB(turret.tether))));
                base.link(player, turret.tether, Direction.EAST);
                TetherTests.Inside.click(player, base.pos);
            });
            BlockPos[] wall = new BlockPos[2];
            plan.then(PrismTests.Inside.UP + 160, () -> {
                turret.tether = base.moved(turret.tether);
                wall[0] = base.moved(from);
                wall[1] = base.moved(to);
                DevTest.LOG.info("AIM spares: {}, its tether is {}, fires {}, {} left, lost {}", base.mood(), turret.mood(), turret.fires(), left(sea, wall[0], wall[1], Blocks.STONE), PrismTests.Inside.lost(husk));
                helper.assertTrue(left(sea, wall[0], wall[1], Blocks.STONE) == 54 && !turret.fires() && PrismTests.Inside.lost(husk) == 0, "shoots at its own ship");
                for (BlockPos pos : BlockPos.betweenClosed(wall[0], wall[1])) sea.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            });
            plan.then(250, () -> {
                DevTest.LOG.info("AIM spares, without the wall: {}, its tether is {}, lost {}", base.mood(), turret.mood(), PrismTests.Inside.lost(husk));
                turret.is("aimed");
                helper.assertTrue(PrismTests.Inside.lost(husk) > 0, "does not shoot any more");
            });
            sea.run(700, plan::run);
        }

        static void parts(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 46, 40);
            ServerPlayer player = sea.player(-14, YARD, 6);
            TetherTests.Inside.Turret turret = TetherTests.Inside.turret(sea, player, CreateTests.Inside.at(sea, 0, 0), Metal.LEAD, 128);
            turret.lever(Direction.EAST, true);
            BlockPos hidden = CreateTests.Inside.at(sea, 9, -4).above(1), open = CreateTests.Inside.at(sea, 14, 6).above(2);
            PrismPowerTests.Inside.wall(sea, hidden.offset(-1, -1, -1), hidden.offset(1, 1, 1), Blocks.STONE);
            for (BlockPos pos : List.of(hidden, open)) sea.level.setBlockAndUpdate(pos, Blocks.GOLD_BLOCK.defaultBlockState());
            BlockPos plain = CreateTests.Inside.at(sea, 12, 4).above(7), full = CreateTests.Inside.at(sea, 18, -5).above(7);
            ServerSubLevel[] ships = new ServerSubLevel[2];
            BlockPos[] there = new BlockPos[2];
            Vec3 middle = Vec3.atCenterOf(full);
            Plan plan = new Plan();
            plan.then(30, () -> {
                turret.find();
                turret.filter(new ItemStack(Items.GOLD_BLOCK));
                turret.link().choose(AttackMode.BLOCKS);
            });
            plan.then(PrismTests.Inside.UP + 260, () -> {
                DevTest.LOG.info("AIM parts, in the world: {}, {} and {}", turret.mood(), sea.level.getBlockState(hidden), sea.level.getBlockState(open));
                helper.assertTrue(sea.level.getBlockState(open).isAir() && sea.level.getBlockState(hidden).is(Blocks.GOLD_BLOCK), "should break the one that it sees, and only that");
                helper.assertTrue(!turret.mood().startsWith("aimed"), "digs for the other one");
                for (int i = 0; i < 2; i++) {
                    BlockPos center = i == 0 ? plain : full;
                    PrismPowerTests.Inside.wall(sea, center.offset(-1, -1, -1), center.offset(1, 1, 1), Blocks.STONE);
                    if (i == 1) sea.level.setBlockAndUpdate(center, Blocks.GOLD_BLOCK.defaultBlockState());
                    there[i] = CreateTests.Inside.assemble(sea, center.offset(-1, -1, -1), center.offset(1, 1, 1));
                    ships[i] = PrismTests.Inside.ship(sea, there[i]);
                }
                turret.link().choose(AttackMode.SHIPS);
                helper.assertTrue(left(sea, there[1].offset(-4, -4, -4), there[1].offset(4, 4, 4), Blocks.GOLD_BLOCK) == 1, "there is no gold on it");
            });
            plan.then(30, () -> {
                Vec3 way = middle.subtract(turret.pivot()).normalize();
                DevTest.LOG.info("AIM parts, on a ship: {}, points at {}, wanted {}", turret.mood(), turret.aim().normalize(), way);
                turret.is("aimed");
                helper.assertTrue(turret.aim().normalize().dot(way) > 0.999, "does not point at the gold");
            });
            plan.then(280, () -> {
                int gold = left(sea, there[1].offset(-4, -4, -4), there[1].offset(4, 4, 4), Blocks.GOLD_BLOCK), stone = left(sea, there[0].offset(-4, -4, -4), there[0].offset(4, 4, 4), Blocks.STONE);
                DevTest.LOG.info("AIM parts, after that: {}, {} gold, {} of the other one", turret.mood(), gold, stone);
                helper.assertTrue(gold == 0 && stone == 27, "has left " + gold + " gold, and " + stone + " of the other one");
            });
            sea.run(900, tick -> {
                for (ServerSubLevel ship : ships) if (ship != null && !ship.isRemoved()) TetherTests.Inside.still(ship, 0);
                return plan.run(tick);
            });
        }
    }
}
