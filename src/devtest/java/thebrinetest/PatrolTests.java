package thebrinetest;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.create.FearMode;
import io.github.ashrielv.thebrine.compat.create.PatrolNotes;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.pet.Pylon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import static thebrinetest.Sea.YARD;

/** The pylon of a bronze blaze, which everybody is afraid of, and its patrol. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class PatrolTests {
    private PatrolTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void patrolScares(GameTestHelper helper) {
        Inside.scares(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1300)
    public static void patrolWalks(GameTestHelper helper) {
        Inside.walks(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 300)
    public static void patrolComplains(GameTestHelper helper) {
        Inside.complains(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void patrolSails(GameTestHelper helper) {
        Inside.sails(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void patrolPlans(GameTestHelper helper) {
        Inside.plans(helper);
    }

    /** Nobody lures its guards away for good, and those that are stuck somewhere are replaced. */
    @GameTest(template = "pad", timeoutTicks = 2200)
    public static void patrolComesBack(GameTestHelper helper) {
        Inside.comesBack(helper);
    }

    static final class Inside {
        private static double away(Sea sea, Entity one) {
            return one.position().distanceTo(sea.origin.add(0.5, YARD, 0.5));
        }

        private static Patrol patrol(Sea sea, BlockPos pos) {
            return (Patrol) Pylon.at(sea.level, pos).job();
        }

        static void scares(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 18, 60);
            ServerPlayer player = sea.player(0, YARD, 50);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.BRONZE, 0, 0);
            Mob[] mobs = new Mob[4];
            sea.run(600, tick -> {
                if (tick == 5) {
                    mobs[0] = sea.add(EntityType.HUSK, 6, YARD, 3);
                    mobs[1] = sea.add(EntityType.COW, -6, YARD, 3);
                    mobs[2] = sea.add(EntityType.VILLAGER, 3, YARD, -6);
                    mobs[3] = sea.add(EntityType.WOLF, -3, YARD, -6);
                    ((net.minecraft.world.entity.animal.Wolf) mobs[3]).tame(player);
                    ((net.minecraft.world.entity.animal.Wolf) mobs[3]).setOrderedToSit(true);
                }
                if (tick == 200) {
                    DevTest.LOG.info("PATROL scares: husk {}, cow {}, villager {}, wolf {}", away(sea, mobs[0]), away(sea, mobs[1]), away(sea, mobs[2]), away(sea, mobs[3]));
                    helper.assertTrue(away(sea, mobs[0]) > 20 && away(sea, mobs[1]) < 20, "husk at " + away(sea, mobs[0]) + ", cow at " + away(sea, mobs[1]));
                    CreateTests.Inside.set(sea, pos, FearMode.ALL);
                    mobs[1].moveTo(sea.origin.add(-6, YARD, 3));
                    mobs[2].moveTo(sea.origin.add(3, YARD, -6));
                }
                if (tick < 420) return false;
                DevTest.LOG.info("PATROL scares all: husk {}, cow {}, villager {}, wolf {}", away(sea, mobs[0]), away(sea, mobs[1]), away(sea, mobs[2]), away(sea, mobs[3]));
                helper.assertTrue(away(sea, mobs[1]) > 18 && away(sea, mobs[2]) > 18 && away(sea, mobs[3]) < 12, "cow at " + away(sea, mobs[1]) + ", villager at " + away(sea, mobs[2]) + ", wolf at " + away(sea, mobs[3]));
                return true;
            });
        }

        static List<BlockPos> square(BlockPos middle, int half) {
            return List.of(middle.offset(-half, 0, -half), middle.offset(half, 0, -half), middle.offset(half, 0, half), middle.offset(-half, 0, half));
        }

        /** How far the guards are from each other: the closest two. */
        private static double apart(List<BoneBlaze> guards) {
            double apart = 99;
            for (Entity one : guards) for (Entity other : guards) if (one != other) apart = Math.min(apart, one.distanceTo(other));
            return apart;
        }

        /** How far the one that is the furthest away from the square around this place is. */
        private static double off(List<BoneBlaze> guards, Vec3 middle, double half) {
            return guards.stream().map(guard -> guard.position().subtract(middle)).mapToDouble(at -> Math.abs(Math.max(Math.abs(at.x), Math.abs(at.z)) - half)).max().orElse(99);
        }

        static void walks(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 19, 60);
            ServerPlayer player = sea.player(0, YARD, 50);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.BRONZE, 0, 0);
            Vec3 middle = Vec3.atBottomCenterOf(pos);
            // Too far apart, and one that does not lead back.
            ArmPlacement.assignBurners(sea.level, pos, square(pos, 8));
            helper.assertTrue(patrol(sea, pos).route().isEmpty(), "16 blocks are too far");
            says(sea, pos, true, "open");
            ArmPlacement.assignBurners(sea.level, pos, List.of(pos.offset(-14, 0, 0), pos.offset(-4, 0, 3), pos.offset(8, 0, 3)));
            helper.assertTrue(patrol(sea, pos).route().isEmpty(), "this one is open");
            ArmPlacement.assignBurners(sea.level, pos, square(pos.offset(200, 0, 0), 7));
            says(sea, pos, true, "away");
            ArmPlacement.assignBurners(sea.level, pos, List.of());
            says(sea, pos, true, "no_route");
            ArmPlacement.assignBurners(sea.level, pos, square(pos, 7));
            Mob[] foe = {null};
            List<BoneBlaze> all = new ArrayList<>();
            Vec3[] before = {null};
            double[] walked = {0};
            sea.run(1200, tick -> {
                Patrol patrol = patrol(sea, pos);
                if (tick == 60) {
                    helper.assertTrue(patrol.guards().isEmpty() && patrol.route().points().size() == 4, "guards without fuel");
                    CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("bronze"), 1000);
                }
                if (tick == 260 || tick == 420) {
                    DevTest.LOG.info("PATROL {} guards, {} apart, {} off the route", patrol.guards().size(), apart(patrol.guards()), off(patrol.guards(), middle, 7));
                    helper.assertTrue(patrol.guards().size() == Patrol.GUARDS && apart(patrol.guards()) > 2.5 && off(patrol.guards(), middle, 7) < 2, patrol.guards().size() + " guards, " + apart(patrol.guards()) + " apart, " + off(patrol.guards(), middle, 7) + " off");
                }
                if (tick >= 260 && tick < 420) {
                    Vec3 at = patrol.guards().getFirst().position();
                    if (before[0] != null) walked[0] += at.distanceTo(before[0]);
                    before[0] = at;
                }
                if (tick == 420) {
                    helper.assertTrue(walked[0] > 9 && walked[0] < 30, "walked " + walked[0]);
                    // Not afraid, as it is out of reach there.
                    foe[0] = sea.add(EntityType.HUSK, 18, YARD, 0);
                    foe[0].setNoAi(true);
                    foe[0].setHealth(9);
                }
                if (foe[0] != null && foe[0].isAlive() && tick % 40 == 0) DevTest.LOG.info("PATROL husk has {} after {}", foe[0].getHealth(), tick);
                if (tick == 780) {
                    helper.assertTrue(!foe[0].isAlive(), "the husk still has " + foe[0].getHealth());
                    all.addAll(patrol.guards());
                    all.getFirst().kill();
                }
                if (tick == 820) helper.assertTrue(patrol.guards().size() == Patrol.GUARDS - 1, "already " + patrol.guards().size());
                if (tick == 980) {
                    DevTest.LOG.info("PATROL again {} guards, {} apart, {} off the route", patrol.guards().size(), apart(patrol.guards()), off(patrol.guards(), middle, 7));
                    helper.assertTrue(patrol.guards().size() == Patrol.GUARDS && off(patrol.guards(), middle, 7) < 2, "only " + patrol.guards().size() + ", " + off(patrol.guards(), middle, 7) + " off");
                    CreateTests.Inside.signal(sea, pos, false);
                }
                if (tick < 990) return false;
                helper.assertTrue(sea.level.getEntitiesOfClass(BoneBlaze.class, new AABB(pos).inflate(40)).isEmpty(), "some are left");
                return true;
            });
        }

        /** How far the one that is the furthest away from the pylon is. */
        private static double farthest(Patrol patrol, BlockPos pos) {
            return patrol.guards().stream().mapToDouble(guard -> guard.position().distanceTo(Vec3.atBottomCenterOf(pos))).max().orElse(0);
        }

        static void comesBack(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 24, 60);
            ServerPlayer player = sea.player(0, YARD, 50);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.BRONZE, 0, 0);
            ArmPlacement.assignBurners(sea.level, pos, square(pos, 7));
            CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("bronze"), 1000);
            Mob[] lure = {null};
            BoneBlaze[] odd = new BoneBlaze[2];
            double[] far = {0};
            sea.run(2100, tick -> {
                Patrol patrol = patrol(sea, pos);
                if (tick < 260) return false;
                if (tick == 260) {
                    lure[0] = TetherTests.Inside.strong(sea.still(EntityType.HUSK, 20, YARD, 0));
                }
                // It gets away from them slowly enough that they could follow it.
                if (tick > 260 && tick <= 1000) {
                    lure[0].setPos(sea.origin.add(20 + Math.min((tick - 260) * 0.07, 38), YARD, 0));
                    far[0] = Math.max(far[0], farthest(patrol, pos));
                    if (tick % 100 == 0) DevTest.LOG.info("PATROL lured: {} guards, up to {} away, the husk is at {} and lost {}", patrol.guards().size(), farthest(patrol, pos), lure[0].getX() - sea.origin.x, PrismTests.Inside.lost(lure[0]));
                }
                if (tick == 1000) {
                    lure[0].discard();
                    DevTest.LOG.info("PATROL lured: up to {} away", far[0]);
                    helper.assertTrue(far[0] < 40, "follow it too far: " + far[0]);
                }
                if (tick == 1300) {
                    helper.assertTrue(patrol.guards().size() == Patrol.GUARDS && farthest(patrol, pos) < 13, patrol.guards().size() + " guards, up to " + farthest(patrol, pos) + " away");
                    // One is somewhere where nothing moves, and the other one has not noticed that it is out of the ground.
                    odd[0] = patrol.guards().get(3);
                    odd[1] = patrol.guards().get(6);
                    sea.level.getChunk(pos.offset(7 * 16, 0, 0));
                    odd[0].moveTo(Vec3.atBottomCenterOf(pos.offset(7 * 16, 0, 0)));
                    odd[1].setNoAi(true);
                }
                if (tick == 1320) DevTest.LOG.info("PATROL frozen: moves there {}, removed {}, still counted {}", sea.level.isPositionEntityTicking(pos.offset(7 * 16, 0, 0)), odd[0].getRemovalReason(), patrol.guards().contains(odd[0]));
                if (tick < 1900) return false;
                DevTest.LOG.info("PATROL again: {} guards, up to {} away, removed {}, without a mind {}", patrol.guards().size(), farthest(patrol, pos), odd[0].getRemovalReason(), odd[1].isNoAi());
                helper.assertTrue(patrol.guards().size() == Patrol.GUARDS && farthest(patrol, pos) < 13 && !odd[1].isNoAi(), "does not notice who is missing");
                return true;
            });
        }

        /** What goggles say about it after a moment, also after it has been saved. */
        private static void says(Sea sea, BlockPos pos, boolean fresh, String... keys) {
            Patrol patrol = patrol(sea, pos);
            if (fresh) {
                patrol.load(saved(sea, patrol), sea.level.registryAccess());
                patrol.pause(sea.level, true);
            }
            List<Component> lines = PatrolNotes.lines(patrol);
            String text = Component.Serializer.toJson(CommonComponents.joinLines(lines), sea.level.registryAccess());
            for (String key : keys) sea.helper.assertTrue(text.contains("the_brine.patrol." + key + '"'), "does not say " + key + ": " + text);
            CompoundTag shown = new CompoundTag();
            patrol.saveShown(shown, sea.level.registryAccess());
            Patrol.Report report = patrol.report();
            patrol.load(shown.merge(saved(sea, patrol)), sea.level.registryAccess());
            sea.helper.assertTrue(patrol.report().equals(report), "clients see something else");
        }

        private static CompoundTag saved(Sea sea, Patrol patrol) {
            CompoundTag tag = new CompoundTag();
            patrol.save(tag, sea.level.registryAccess());
            return tag;
        }

        /** Every reason why somebody is missing. */
        static void complains(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 54, 24);
            ServerPlayer player = sea.player(0, YARD, 10);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.BRONZE, 0, 0);
            ArmPlacement.assignBurners(sea.level, pos, square(pos, 7));
            // One side of the square is full of stone.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, 0, 6), pos.offset(8, 3, 8))) sea.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            Plan plan = new Plan();
            plan.then(10, () -> {
                says(sea, pos, false, "title", "points", "needs_fuel");
                CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("bronze"), 1000);
            });
            plan.then(110, () -> {
                DevTest.LOG.info("PATROL report {}", patrol(sea, pos).report());
                says(sea, pos, false, "guards", "blocked");
                helper.assertTrue(patrol(sea, pos).report().cramped() == 3 && patrol(sea, pos).report().guards() == patrol(sea, pos).guards().size(), "wrong: " + patrol(sea, pos).report());
                patrol(sea, pos).guards().getFirst().kill();
            });
            plan.then(40, () -> {
                says(sea, pos, false, "guards", "fallen");
                sea.level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            });
            plan.then(5, () -> {
                says(sea, pos, false, "covered");
                sea.level.removeBlock(pos.above(), false);
                CreateTests.Inside.signal(sea, pos, false);
            });
            plan.then(5, () -> says(sea, pos, false, "no_signal"));
            sea.run(290, plan::run);
        }

        /** On a raft that flies along. */
        static void sails(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 20, 70);
            ServerPlayer player = sea.player(0, YARD, 40);
            BlockPos first = CreateTests.Inside.at(sea, -40, -9).above(6), middle = first.offset(9, 1, 9);
            for (int x = 0; x < 19; x++) for (int z = 0; z < 19; z++) sea.level.setBlockAndUpdate(first.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(middle.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.BRONZE), middle.below());
            ArmPlacement.assignBurners(sea.level, middle, square(middle, 7));
            CreateTests.Inside.fill(sea, middle, CreateTests.Inside.molten("bronze"), 1000);
            BlockPos[] ship = {null, null};
            Mob[] mob = {null};
            sea.run(800, tick -> {
                if (tick == 4) {
                    ship[0] = CreateTests.Inside.assemble(sea, first, first.offset(18, 1, 18));
                    for (BlockPos pos : BlockPos.betweenClosed(ship[0].offset(-20, -5, -20), ship[0].offset(20, 5, 20))) if (Pylon.at(sea.level, pos) != null) ship[1] = pos.immutable();
                    helper.assertTrue(ship[1] != null && patrol(sea, ship[1]).route().points().size() == 4, "lost its route");
                    mob[0] = sea.add(EntityType.HUSK, -22, YARD, 0);
                }
                if (tick < 5) return false;
                RigidBodyHandle handle = RigidBodyHandle.of((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, ship[1]));
                double pace = tick > 400 ? 5 : tick > 220 ? 2 : 0;
                handle.addLinearAndAngularVelocity(new Vector3d(pace, 0.55, 0).sub(handle.getLinearVelocity(new Vector3d())), handle.getAngularVelocity(new Vector3d()).negate());
                List<BoneBlaze> guards = patrol(sea, ship[1]).guards();
                Vec3 center = SubLevels.outside(sea.level, ship[1], Vec3.atBottomCenterOf(ship[1]));
                if (tick % 60 == 0) DevTest.LOG.info("PATROL at sea after {}: raft at {}, {} guards, {} apart, {} off the route, heights {}, husk {} away", tick, center.subtract(sea.origin), guards.size(), apart(guards), off(guards, center, 7),
                        guards.stream().map(guard -> String.format("%.1f", guard.getY() - center.y)).toList(), mob[0].position().distanceTo(center));
                if (tick < 540) return false;
                helper.assertTrue(guards.size() == Patrol.GUARDS && off(guards, center, 7) < 2 && apart(guards) > 2, guards.size() + " guards, " + off(guards, center, 7) + " off, " + apart(guards) + " apart");
                return true;
            });
        }

        /** Whoever does not sneak only plans, and whoever does puts it down. */
        static void plans(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 21, 20);
            ServerPlayer player = sea.player(0, YARD, 5);
            ItemStack full = CreateTests.Inside.packed(sea, player, Metal.BRONZE);
            BlockPos pos = CreateTests.Inside.at(sea, 0, 0);
            player.setItemInHand(InteractionHand.MAIN_HAND, full);
            PylonTests.useOn(player, full, pos.below(), Direction.UP);
            sea.run(100, tick -> {
                if (tick == 5) {
                    helper.assertTrue(Pylon.at(sea.level, pos) == null && !player.getMainHandItem().isEmpty(), "put down without sneaking");
                    player.setShiftKeyDown(true);
                    PylonTests.useOn(player, full, pos.below(), Direction.UP);
                    helper.assertTrue(Pylon.at(sea.level, pos) != null, "not put down");
                    ItemStack other = CreateTests.Inside.packed(sea, player, Metal.BRONZE);
                    player.setItemInHand(InteractionHand.MAIN_HAND, other);
                    player.setXRot(-60);
                    player.gameMode.useItem(player, sea.level, other, InteractionHand.MAIN_HAND);
                }
                if (tick < 10) return false;
                helper.assertTrue(sea.level.getEntitiesOfClass(io.github.ashrielv.thebrine.metal.BronzeBlaze.class, new AABB(pos).inflate(20)).size() == 1, "not let out");
                return true;
            });
        }
    }
}
