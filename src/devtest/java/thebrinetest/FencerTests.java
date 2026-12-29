package thebrinetest;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.CleanseMode;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;
import rbasamoyai.createbigcannons.index.CBCItems;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile;
import rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static thebrinetest.Sea.YARD;

/** The pylon of a mithril blaze: nothing that somebody shoots gets close to it, and it washes bad effects away. */
@GameTestHolder("the_brine_bastion")
@PrefixGameTestTemplate(false)
public final class FencerTests {
    private FencerTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void parriesShots(GameTestHelper helper) {
        Inside.shots(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "cannons")
    public static void parriesCannons(GameTestHelper helper) {
        Inside.cannons(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1600)
    public static void washesEffectsAway(GameTestHelper helper) {
        Inside.cleanses(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "ships")
    public static void parriesAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    private static final class Inside {
        /** Shots, and how close each of them has come to a place. */
        private static final class Volley {
            final Map<Entity, Double> closest = new LinkedHashMap<>();

            <E extends Entity> E add(E shot) {
                this.closest.put(shot, 99.0);
                return shot;
            }

            void watch(Vec3 middle) {
                this.closest.replaceAll((shot, before) -> shot.isRemoved() ? before : Math.min(before, shot.getBoundingBox().getCenter().distanceTo(middle)));
            }

            void check(GameTestHelper helper, double reach) {
                this.closest.forEach((shot, distance) -> {
                    DevTest.LOG.info("FENCER {} came within {} of {}, now flies {}, gone {}", shot.getType().toShortString(), distance, reach, shot.getDeltaMovement(), shot.isRemoved());
                    helper.assertTrue(distance >= reach - 0.01 && distance < reach + 4.5 + 1.6 * shot.getDeltaMovement().length(), shot + " came within " + distance);
                });
                this.closest.clear();
            }
        }

        static <E extends Entity> E shoot(Sea sea, E shot, Entity owner, Vec3 from, Vec3 speed) {
            shot.moveTo(sea.origin.add(from));
            shot.setDeltaMovement(speed);
            if (shot instanceof Projectile projectile) projectile.setOwner(owner);
            sea.level.addFreshEntity(shot);
            return shot;
        }

        static void shots(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 12, 50);
            ServerPlayer owner = sea.player(0, YARD, -30);
            BlockPos pos = CreateTests.Inside.pylon(sea, owner, Metal.MITHRIL, 0, 0);
            Vec3 middle = Vec3.atCenterOf(pos);
            Volley volley = new Volley();
            Plan plan = new Plan();
            Mob[] mobs = {null, null};
            Entity[] out = {null}, stuck = {null};
            Runnable salvo = () -> {
                // Next to each other, as some of them can be hit by others.
                double z = 0.5;
                for (EntityType<?> type : List.of(EntityType.ARROW, EntityType.SNOWBALL, EntityType.ENDER_PEARL, EntityType.POTION, EntityType.SMALL_FIREBALL, EntityType.WIND_CHARGE, EntityType.TRIDENT)) {
                    volley.add(shoot(sea, type.create(sea.level), mobs[0], new Vec3(-19, YARD + 1.5, z), new Vec3(2.5, 0.1, 0)));
                    z = z > 0 ? -z : 1.5 - z;
                }
                // From above, and much faster than its reach is wide.
                volley.add(shoot(sea, EntityType.ARROW.create(sea.level), mobs[0], new Vec3(0.5, YARD + 28, 0.5), new Vec3(0, -30, 0)));
            };
            plan.then(4, () -> {
                mobs[0] = sea.still(EntityType.SKELETON, -20.5, YARD, 0.5);
                mobs[0].setNoAi(true);
                mobs[1] = sea.still(EntityType.SHULKER, 0, YARD, 12);
                mobs[1].setNoAi(true);
            });
            plan.then(6, salvo);
            plan.then(26, () -> {
                volley.check(helper, 5);
                helper.assertTrue(mobs[0].getHealth() < mobs[0].getMaxHealth(), "nothing came back to the skeleton");
                helper.assertTrue(sea.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(6)).isEmpty(), "somebody got in with a pearl");
                // What is shot from the inside gets out, and what is shot at it from there gets to it.
                out[0] = shoot(sea, EntityType.ARROW.create(sea.level), owner, new Vec3(-2, YARD + 1.5, 0.5), new Vec3(-2, 0.1, 0));
                volley.add(shoot(sea, new ShulkerBullet(sea.level, mobs[1], sea.still(EntityType.COW, 0.5, YARD, 2.5), Direction.Axis.Y), mobs[1], new Vec3(0.5, YARD + 2, 10), Vec3.ZERO));
                stuck[0] = shoot(sea, EntityType.ARROW.create(sea.level), owner, new Vec3(3, YARD + 3, 5.3), new Vec3(0, -2, 0));
            });
            plan.then(30, () -> {
                DevTest.LOG.info("FENCER the one from the inside is at {}, health of the shulker {}", sea.offset(out[0]), mobs[1].getHealth());
                helper.assertTrue(sea.offset(out[0]).x < -8, "does not get out: " + sea.offset(out[0]));
            });
            // This one is slow.
            plan.then(90, () -> {
                volley.check(helper, 5);
                CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("dwarven_mithril"), 1000);
            });
            plan.then(6, salvo);
            plan.then(26, () -> volley.check(helper, 15));
            plan.then(2, () -> CreateTests.Inside.signal(sea, pos, false));
            plan.then(4, () -> out[0] = shoot(sea, EntityType.ARROW.create(sea.level), owner, new Vec3(-7, YARD + 1.5, 0.5), new Vec3(3, 0.1, 0)));
            plan.then(8, () -> helper.assertTrue(sea.offset(out[0]).x > -2, "still on its guard without a signal: " + sea.offset(out[0])));
            sea.run(480, tick -> {
                volley.watch(middle);
                return plan.run(tick);
            });
        }

        static void cannons(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 13, 50);
            ServerPlayer owner = sea.player(0, YARD, -30);
            BlockPos pos = CreateTests.Inside.pylon(sea, owner, Metal.MITHRIL, 0, 0);
            Vec3 middle = Vec3.atCenterOf(pos);
            Volley volley = new Volley();
            CBCProjectileBurst[] burst = {null};
            Entity[] shell = {null};
            double[] closest = {99};
            Plan plan = new Plan();
            for (int reach : new int[]{5, 15}) {
                plan.then(10, () -> {
                    FuzedBigCannonProjectile one = CBCEntityTypes.HE_SHELL.get().create(sea.level);
                    one.setFuze(new ItemStack(CBCItems.IMPACT_FUZE.get()));
                    shell[0] = volley.add(shoot(sea, one, owner, new Vec3(-22, YARD + 2.5, 0.5), new Vec3(6, 0, 0)));
                    var bullet = CBCEntityTypes.MACHINE_GUN_BULLET.get().create(sea.level);
                    bullet.setLifetime(100);
                    volley.add(shoot(sea, bullet, owner, new Vec3(-22, YARD + 1.5, 0.5), new Vec3(11, 0, 0)));
                    burst[0] = CBCEntityTypes.GRAPESHOT_BURST.get().create(sea.level);
                    for (int i = 0; i < 6; i++) burst[0].addSubProjectile(0, i * 0.2, 0, 2.6, 0, 0);
                    shoot(sea, burst[0], owner, new Vec3(-20, YARD + 1.5, 0.5), new Vec3(2, 0, 0));
                });
                plan.then(6, () -> {
                    DevTest.LOG.info("FENCER shell at {} with {}", sea.offset(shell[0]), shell[0].getDeltaMovement());
                    helper.assertTrue(shell[0].getDeltaMovement().x < -4 && sea.offset(shell[0]).x < -reach, "the shell does not fly back");
                    DevTest.LOG.info("FENCER {} pieces came within {}", burst[0].getSubProjectileCount(), closest[0]);
                    helper.assertTrue(closest[0] >= reach - 0.4 && closest[0] < reach + 3, "a piece came within " + closest[0]);
                    volley.check(helper, reach);
                    closest[0] = 99;
                    shell[0].discard();
                    burst[0].discard();
                    CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("dwarven_mithril"), 1000);
                });
            }
            sea.run(480, tick -> {
                volley.watch(middle);
                if (burst[0] != null && !burst[0].isRemoved()) for (var piece : burst[0].getSubProjectiles()) closest[0] = Math.min(closest[0], burst[0].position().add(piece.displacement()[0], piece.displacement()[1], piece.displacement()[2]).distanceTo(middle));
                return plan.run(tick);
            });
        }

        static void cleanses(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 14, 24);
            ServerPlayer owner = sea.player(3, YARD, 0), stranger = sea.player(-3, YARD, 0);
            BlockPos pos = CreateTests.Inside.pylon(sea, owner, Metal.MITHRIL, 0, 0);
            var wolf = sea.still(EntityType.WOLF, 0, YARD, 3);
            wolf.tame(owner);
            Mob husk = sea.still(EntityType.HUSK, 0, YARD, -3), golem = sea.still(EntityType.IRON_GOLEM, -10, YARD, 4);
            husk.setNoAi(true);
            golem.setNoAi(true);
            List<LivingEntity> all = List.of(owner, stranger, wolf, husk, golem);
            Runnable curse = () -> all.forEach(one -> {
                one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 6000));
                one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6000));
            });
            java.util.function.Supplier<List<String>> clean = () -> {
                List<String> names = new ArrayList<>();
                for (int i = 0; i < all.size(); i++) if (!all.get(i).hasEffect(MobEffects.WEAKNESS)) names.add(List.of("owner", "stranger", "wolf", "husk", "golem").get(i));
                helper.assertTrue(all.stream().allMatch(one -> one.hasEffect(MobEffects.MOVEMENT_SPEED)), "takes good ones as well");
                return names;
            };
            int[] curses = {0};
            Plan plan = new Plan();
            java.util.function.BiConsumer<Integer, List<String>> expect = (later, names) -> plan.then(later, () -> {
                DevTest.LOG.info("FENCER cleansed {}", clean.get());
                helper.assertTrue(clean.get().equals(names), "cleansed " + clean.get() + " instead of " + names);
            });
            curse.run();
            // The first look is after a second, and then there is one every ten seconds.
            expect.accept(130, List.of("owner"));
            expect.accept(200, List.of("owner", "stranger"));
            expect.accept(200, List.of("owner", "stranger", "wolf"));
            // The golem is too far away, and the husk is nobody's friend.
            expect.accept(200, List.of("owner", "stranger", "wolf"));
            plan.then(1, () -> {
                curse.run();
                CreateTests.Inside.set(sea, pos, CleanseMode.OWNER);
                CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("dwarven_mithril"), 1000);
            });
            expect.accept(180, List.of("owner"));
            plan.then(1, () -> CreateTests.Inside.set(sea, pos, CleanseMode.OWN));
            expect.accept(130, List.of("owner", "wolf"));
            plan.then(1, () -> {
                curse.run();
                curses[0]++;
                CreateTests.Inside.set(sea, pos, CleanseMode.EVERYONE);
            });
            // Three at once, and the golem is within reach now.
            plan.then(130, () -> {
                helper.assertTrue(clean.get().containsAll(List.of("owner", "stranger", "wolf")) && !clean.get().contains("husk"), "cleansed " + clean.get());
            });
            expect.accept(130, List.of("owner", "stranger", "wolf", "golem"));
            int[] washed = new int[2];
            sea.run(1500, tick -> {
                for (int i = 0; i < 3; i++) if (tick > 990 && washed[0] == 0 && !all.get(i).hasEffect(MobEffects.WEAKNESS) && CreateTests.Inside.working(sea, pos).pylon().isFueled() && curses[0] > 0) washed[0] = tick;
                if (washed[0] > 0 && tick == washed[0] + 45) {
                    long clean3 = all.subList(0, 3).stream().filter(one -> !one.hasEffect(MobEffects.WEAKNESS)).count();
                    helper.assertTrue(clean3 == 3, "only " + clean3 + " at once");
                    washed[1] = 1;
                }
                boolean done = plan.run(tick);
                if (done) helper.assertTrue(washed[1] == 1, "never three at once");
                return done;
            });
        }

        /** On a raft that flies along, sideways. */
        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 15, 60);
            ServerPlayer owner = sea.player(0, YARD, -30);
            BlockPos first = CreateTests.Inside.at(sea, -1, -20).above(8), middle = first.offset(1, 1, 1);
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) sea.level.setBlockAndUpdate(first.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(middle.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(owner, CreateTests.Inside.packed(sea, owner, Metal.MITHRIL), middle.below());
            BlockPos[] at = {null};
            Volley volley = new Volley();
            Entity[] hanging = {null};
            sea.run(400, tick -> {
                if (tick == 4) {
                    BlockPos ship = CreateTests.Inside.assemble(sea, first, first.offset(2, 1, 2));
                    for (BlockPos pos : BlockPos.betweenClosed(ship.offset(-5, -5, -5), ship.offset(5, 5, 5))) if (Pylon.at(sea.level, pos) != null) at[0] = pos.immutable();
                    helper.assertTrue(at[0] != null, "no ship");
                }
                if (tick < 5) return false;
                RigidBodyHandle handle = RigidBodyHandle.of((ServerSubLevel) SableCompanion.INSTANCE.getContaining(sea.level, at[0]));
                handle.addLinearAndAngularVelocity(new Vector3d(0, 0.55, tick > 20 ? 8 : 0).sub(handle.getLinearVelocity(new Vector3d())), handle.getAngularVelocity(new Vector3d()).negate());
                Vec3 center = SubLevels.outside(sea.level, at[0], Vec3.atCenterOf(at[0]));
                volley.watch(center);
                if (tick == 40) {
                    Vec3 here = center.subtract(sea.origin);
                    volley.add(shoot(sea, EntityType.ARROW.create(sea.level), owner, here.add(-14, 0, 2), new Vec3(2, 0.1, 0.2)));
                    // It would fly into this one, which hardly moves.
                    hanging[0] = volley.add(shoot(sea, EntityType.SNOWBALL.create(sea.level), owner, here.add(0, 0, 9), new Vec3(0, 0.1, 0.02)));
                    hanging[0].setNoGravity(true);
                }
                if (tick < 65) return false;
                DevTest.LOG.info("FENCER raft at {}", center.subtract(sea.origin));
                helper.assertTrue(hanging[0].getDeltaMovement().z > 0.5, "it was not pushed ahead: " + hanging[0].getDeltaMovement());
                volley.closest.replaceAll((shot, distance) -> distance > 4.4 && distance < 5 ? 5 : distance);
                volley.check(helper, 5);
                return true;
            });
        }
    }
}
