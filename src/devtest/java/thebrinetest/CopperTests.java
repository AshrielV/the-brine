package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.OxidizedPile;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import static thebrinetest.MetalTests.around;
import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.MetalTests.use;
import static thebrinetest.Sea.YARD;

/** The copper ones: kicks, water, drinks, streams, and what is left of them. */
@GameTestHolder("the_brine_copper")
@PrefixGameTestTemplate(false)
public final class CopperTests {
    private static final int YARD_SIZE = 26;

    private CopperTests() {
    }

    static <T extends Entity> T edit(T entity, Consumer<CompoundTag> change) {
        CompoundTag tag = entity.saveWithoutId(new CompoundTag());
        change.accept(tag);
        entity.load(tag);
        return entity;
    }

    static CopperBlaze fill(CopperBlaze blaze, Fluid fluid, int buckets) {
        return edit(blaze, tag -> {
            tag.putString("Fluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
            tag.putInt("FluidAmount", buckets * 40);
        });
    }

    private static <T extends Mob> T give(ServerPlayer owner, T pet) {
        pet.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.FOLLOW, pet.blockPosition(), 0, Optional.empty()));
        return pet;
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    /** Hardly hurts anybody, from more than three blocks away, and sends them flying. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void flickerKicks(GameTestHelper helper) {
        kicks(helper, 0, false);
    }

    /** Kicks from every ring in turn, and much more often. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void blazeKicks(GameTestHelper helper) {
        kicks(helper, 1, true);
    }

    private static void kicks(GameTestHelper helper, int place, boolean isBlaze) {
        Sea sea = new Sea(helper, place);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        Mob mob = isBlaze ? blaze(sea, Metal.COPPER, 0, 0) : flicker(sea, Metal.COPPER, 0, 0);
        io.github.ashrielv.thebrine.metal.MetalMob metal = (io.github.ashrielv.thebrine.metal.MetalMob) mob;
        Husk light = dummy(sea, 7, 0, 100);
        List<Integer> kicks = new ArrayList<>();
        Set<Integer> rings = new TreeSet<>();
        int[] serial = {0}, hitAt = {-1};
        double[] from = {0, 0, 0};
        Husk[] heavy = {null};
        sea.run(650, tick -> {
            LivingEntity target = heavy[0] != null ? heavy[0] : light;
            mob.setTarget(target);
            if (metal.moves().is(Move.KICK) && metal.moves().serial() != serial[0]) {
                kicks.add(tick);
                if (mob instanceof CopperBlaze blaze) rings.add(blaze.activeRod() / 4);
            }
            serial[0] = metal.moves().serial();
            if (heavy[0] == null) {
                if (hitAt[0] < 0 && light.getHealth() < 100) {
                    hitAt[0] = tick;
                    from[0] = flat(mob, light);
                    from[1] = 100 - light.getHealth();
                    from[2] = light.getX();
                    mob.setNoAi(true);
                }
                if (hitAt[0] < 0 || tick < hitAt[0] + 30) return false;
                double flown = light.getX() - from[2];
                DevTest.LOG.info("COPPER {}: hit from {} blocks away for {}, flew {} blocks", mob.getType(), from[0], from[1], flown);
                helper.assertTrue(from[1] <= 2.01 && from[0] > 3, "hit for " + from[1] + " from " + from[0]);
                helper.assertTrue(flown > (isBlaze ? 4 : 5) && flown < 16, "flew " + flown);
                light.discard();
                mob.setNoAi(false);
                heavy[0] = dummy(sea, sea.offset(mob).x + 4, sea.offset(mob).z, 200);
                heavy[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                kicks.clear();
                return false;
            }
            if (kicks.size() < 7) return false;
            int every = (kicks.get(6) - kicks.get(1)) / 5;
            DevTest.LOG.info("COPPER {}: kicks every {} ticks, rings {}, lost {}", mob.getType(), every, rings, 200 - heavy[0].getHealth());
            helper.assertTrue(isBlaze ? every <= 13 && rings.size() == 3 : every > 40 && every < 60, "every " + every + " ticks, rings " + rings);
            helper.assertTrue(heavy[0].getHealth() < 200 - 6 * 1.5, "only lost " + (200 - heavy[0].getHealth()));
            return true;
        });
    }

    /** Follows its owner through the water, fights down there, takes no harm, and turns slow and green. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void livesUnderWater(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        ServerPlayer player = sea.player(0, 0, 0);
        CopperFlicker flicker = give(player, sea.add(Content.flicker(Metal.COPPER), 9, -4, 0) instanceof CopperFlicker copper ? copper : null);
        CopperBlaze blaze = give(player, (CopperBlaze) sea.add(Content.blaze(Metal.COPPER), -9, -4, 0));
        LivingEntity[] foe = {null};
        double[] speed = {flicker.getAttributeValue(Attributes.MOVEMENT_SPEED)};
        double[] far = {0, 0};
        sea.run(1400, tick -> {
            helper.assertTrue(flicker.getHealth() == flicker.getMaxHealth() && blaze.getHealth() == blaze.getMaxHealth(), "hurt by water: " + flicker.getHealth() + ", " + blaze.getHealth());
            if (tick == 200) {
                DevTest.LOG.info("COPPER under water: the Flicker is {} and the blaze {} blocks from their owner", flicker.distanceTo(player), blaze.distanceTo(player));
                helper.assertTrue(flicker.distanceTo(player) < 6 && blaze.distanceTo(player) < 6, "did not follow");
                helper.assertTrue(flicker.oxidation() > 0.01 && flicker.oxidation() < 0.06, "oxidized " + flicker.oxidation());
                // Up, and to the side.
                sea.put(player, 6, 8, 6);
            }
            if (tick == 420) {
                helper.assertTrue(flicker.distanceTo(player) < 6 && blaze.distanceTo(player) < 6, "did not follow upwards: " + flicker.distanceTo(player) + ", " + blaze.distanceTo(player));
                foe[0] = sea.add(EntityType.DROWNED, 6, 8, 12);
                foe[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                foe[0].setHealth(200);
            }
            if (foe[0] != null && tick < 800) {
                far[0] = Math.max(far[0], foe[0].distanceTo(player));
                if (tick % 60 == 0) DevTest.LOG.info("COPPER drowned at {}: {} health, {} from the owner, after {}, Flicker {} after {}, blaze {} {} after {}", tick, foe[0].getHealth(), foe[0].distanceTo(player), ((Mob) foe[0]).getTarget(), flicker.distanceTo(player), flicker.getTarget(), blaze.distanceTo(player), blaze.moves().current(), blaze.getTarget());
                if (tick < 780) return false;
                helper.assertTrue(foe[0].getHealth() < 197, "only lost " + (200 - foe[0].getHealth()));
                DevTest.LOG.info("COPPER under water: the drowned lost {} by tick {}, and was up to {} away", 200 - foe[0].getHealth(), tick, far[0]);
                foe[0].discard();
                foe[0] = null;
                edit(flicker, tag -> tag.putInt("Oxidation", 3000));
                far[1] = tick;
                return false;
            }
            if (far[1] == 0 || tick < far[1] + 20) return false;
            double slow = flicker.getAttributeValue(Attributes.MOVEMENT_SPEED);
            DevTest.LOG.info("COPPER half oxidized: speed {} instead of {}", slow, speed[0]);
            helper.assertTrue(slow < speed[0] * 0.7 && slow > speed[0] * 0.6, "speed " + slow);
            return true;
        });
    }

    private static BlockPos pile(Sea sea) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin).offset(-14, -20, -14), BlockPos.containing(sea.origin).offset(14, 30, 14))) {
            if (sea.level.getBlockState(pos).is(Content.OXIDIZED_PILE)) return pos.immutable();
        }
        return null;
    }

    static net.minecraft.world.InteractionResult click(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player.gameMode.useItemOn(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
    }

    /** Green all over it falls to pieces, an axe brings it back, and lava makes an ordinary one of it. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void flickerFallsApart(GameTestHelper helper) {
        fallsApart(helper, 3, false);
    }

    /** The same, but what comes back is a Flicker. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void blazeFallsApart(GameTestHelper helper) {
        fallsApart(helper, 4, true);
    }

    private static void fallsApart(GameTestHelper helper, int place, boolean isBlaze) {
        Sea sea = new Sea(helper, place);
        ServerPlayer player = sea.player(3, -14, 0);
        Mob mob = isBlaze ? sea.add(Content.blaze(Metal.COPPER), 0, -10, 0) : sea.add(Content.flicker(Metal.COPPER), 0, -10, 0);
        give(player, mob);
        mob.setCustomName(Component.literal("Penny"));
        edit(mob, tag -> tag.putInt("Oxidation", 5960));
        BlockPos[] pile = {null};
        int[] since = {0};
        MetalFlicker[] back = {null};
        sea.run(1400, tick -> {
            if (pile[0] == null) {
                pile[0] = pile(sea);
                if (pile[0] == null) return false;
                // It lies there for a moment longer, but neither gets saved nor can be hit.
                if (!mob.isRemoved()) {
                    helper.assertTrue(!mob.shouldBeSaved() && mob.isInvulnerableTo(sea.level.damageSources().generic()), "there twice");
                    pile[0] = null;
                    return false;
                }
                BlockState state = sea.level.getBlockState(pile[0]);
                DevTest.LOG.info("COPPER {} is a pile after {} ticks: {}", mob.getType(), tick, state);
                helper.assertTrue(state.getValue(OxidizedPile.WATERLOGGED) && state.getValue(OxidizedPile.BLAZE) == isBlaze, "left " + state);
                helper.assertTrue(sea.level.getBlockState(pile[0].below()).isFaceSturdy(sea.level, pile[0].below(), Direction.UP), "floats");
                // Bare hands do nothing.
                sea.put(player, pile[0].getX() + 2 - sea.origin.x, pile[0].getY() - sea.origin.y, pile[0].getZ() + 0.5 - sea.origin.z);
                click(player, pile[0], ItemStack.EMPTY);
                helper.assertTrue(sea.level.getBlockState(pile[0]).is(Content.OXIDIZED_PILE), "a hand is enough");
                ItemStack axe = new ItemStack(Items.IRON_AXE);
                click(player, pile[0], axe);
                helper.assertTrue(axe.getDamageValue() == 1 && sea.level.getBlockState(pile[0]).is(Blocks.WATER), "not scraped: " + sea.level.getBlockState(pile[0]));
                List<MetalFlicker> all = sea.level.getEntitiesOfClass(MetalFlicker.class, around(sea).inflate(0, 40, 0));
                helper.assertTrue(all.size() == 1 && all.get(0) instanceof CopperFlicker, "woke up " + all);
                back[0] = all.get(0);
                helper.assertTrue(back[0].isDoused() && back[0].moves().is(Move.AWAKEN), "not out");
                helper.assertTrue(Bond.owner(back[0]) == player && back[0].getName().getString().equals("Penny"), "forgot who it is");
                since[0] = tick;
                return false;
            }
            if (tick == since[0] + 60) {
                helper.assertTrue(back[0].moves().idle() && ((CopperFlicker) back[0]).oxidation() < 0.02, "still busy, oxidized " + ((CopperFlicker) back[0]).oxidation());
                use(player, back[0], Items.LAVA_BUCKET);
                List<Flicker> all = sea.level.getEntitiesOfClass(Flicker.class, around(sea).inflate(0, 40, 0));
                helper.assertTrue(all.size() == 1 && all.get(0) == back[0], "lava made " + all);
                helper.assertTrue(!back[0].isDoused() && Bond.owner(back[0]) == player && Bond.of(back[0]).lava() == 0 && back[0].getName().getString().equals("Penny"), "turned into " + Bond.of(back[0]));
                return true;
            }
            return false;
        });
    }

    /** Can be carried around, and still knows whose it is. One from the creative inventory is nobody's. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void pileIsAnItem(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(3, YARD, 0);
        BlockPos floor = BlockPos.containing(sea.origin.add(0, YARD - 1, 0));
        ItemStack fresh = new ItemStack(Content.OXIDIZED_PILE_ITEM.get());
        click(player, floor, fresh);
        BlockPos pos = floor.above();
        helper.assertTrue(sea.level.getBlockState(pos).is(Content.OXIDIZED_PILE), "not placed");
        click(player, pos, new ItemStack(Items.STONE_AXE));
        List<CopperFlicker> all = sea.level.getEntitiesOfClass(CopperFlicker.class, around(sea));
        helper.assertTrue(all.size() == 1 && all.get(0).isDoused() && Bond.of(all.get(0)) == null, "woke up " + all);
        CopperFlicker flicker = give(player, all.get(0));
        flicker.setCustomName(Component.literal("Penny"));
        int[] at = {0};
        sea.run(380, tick -> {
            if (tick == 60) edit(flicker, tag -> tag.putInt("Oxidation", 6000));
            BlockPos pile = tick > 60 && at[0] == 0 && flicker.isRemoved() ? pile(sea) : null;
            if (pile != null) {
                at[0] = tick;
                sea.level.destroyBlock(pile, true, player);
                List<ItemEntity> items = sea.level.getEntitiesOfClass(ItemEntity.class, around(sea));
                helper.assertTrue(items.size() == 1 && items.get(0).getItem().has(Content.REMAINS), "dropped " + items);
                ItemStack item = items.get(0).getItem().copy();
                items.get(0).discard();
                click(player, floor.east(3).north(4), item);
                click(player, floor.east(3).north(4).above(), new ItemStack(Items.STONE_AXE));
                List<CopperFlicker> again = sea.level.getEntitiesOfClass(CopperFlicker.class, around(sea));
                helper.assertTrue(again.size() == 1 && Bond.owner(again.get(0)) == player && again.get(0).getName().getString().equals("Penny"), "forgot who it is: " + again);
            }
            return at[0] > 0 && tick > at[0] + 20;
        });
    }

    /** Goes for whoever is closest to its owner, no matter whom the owner hits, and stays close when there are many. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void bodyguard(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        CopperFlicker flicker = give(player, flicker(sea, Metal.COPPER, 1, 1));
        List<Husk> husks = new ArrayList<>();
        double[] far = {0};
        sea.run(850, tick -> {
            if (tick == 10) husks.add(dummy(sea, 9, 0, 200));
            if (tick == 30) {
                helper.assertTrue(flicker.getTarget() == husks.get(0), "ignores the only enemy: " + flicker.getTarget());
                husks.add(dummy(sea, -5, 0, 200));
                husks.get(1).getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                sea.hit(player, husks.get(0));
            }
            if (tick > 45 && tick < 200) {
                if (tick % 20 == 0) sea.hit(player, husks.get(0));
                helper.assertTrue(flicker.getTarget() == husks.get(1), "at " + tick + " after " + flicker.getTarget());
            }
            if (tick == 200) {
                helper.assertTrue(husks.get(1).getHealth() < 200, "did not hit the closest one");
                husks.forEach(Entity::discard);
                husks.clear();
                // Too many to run after them.
                for (int i = 0; i < 7; i++) husks.add(dummy(sea, 8 * Math.cos(i), 8 * Math.sin(i), 200));
            }
            if (tick > 260 && tick < 500) {
                far[0] = Math.max(far[0], flicker.distanceTo(player));
                helper.assertTrue(flicker.getTarget() == null, "goes for one of seven");
            }
            if (tick == 500) {
                DevTest.LOG.info("COPPER bodyguard: up to {} blocks away from its owner among seven enemies", far[0]);
                helper.assertTrue(far[0] < 5, "strays " + far[0]);
                husks.get(3).moveTo(player.getX() + 2, player.getY(), player.getZ() + 1);
            }
            if (tick < 530) return false;
            helper.assertTrue(husks.get(3).getHealth() < 200 || tick < 640, "lets it come close");
            return husks.get(3).getHealth() < 200;
        });
    }

    /** Runs from a Brine and does not fight it, not even for its owner. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void fearsBrines(GameTestHelper helper) {
        Sea sea = new Sea(helper, 7);
        Brine brine = sea.still(Content.BRINE.get(), 0, 0, 0);
        CopperFlicker flicker = (CopperFlicker) sea.add(Content.flicker(Metal.COPPER), 4, 0, 0);
        boolean[] scared = {false};
        sea.run(450, tick -> {
            scared[0] |= flicker.isScared();
            flicker.setTarget(brine);
            helper.assertTrue(!flicker.moves().is(Move.KICK), "kicks it");
            if (flicker.distanceTo(brine) < 10.5) return false;
            DevTest.LOG.info("COPPER is {} blocks from the Brine after {} ticks", flicker.distanceTo(brine), tick);
            helper.assertTrue(scared[0] && brine.getHealth() == brine.getMaxHealth(), "not scared");
            return true;
        });
    }

    /** Takes up one block after the other, but nothing else than what it has already. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void blazeDrinks(GameTestHelper helper) {
        Sea sea = new Sea(helper, 8);
        sea.yard(YARD_SIZE, 5, 0, 0, 1);
        BlockPos lava = BlockPos.containing(sea.origin.add(5, YARD - 1, 0));
        BlockPos other = lava.offset(-10, 0, 0);
        sea.level.setBlock(other, Blocks.WATER.defaultBlockState(), 2 | 16);
        CopperBlaze blaze = blaze(sea, Metal.COPPER, 1, 0);
        int[] began = {-1}, phase = {0}, done = {0};
        Consumer<EntityMobGriefingEvent> careful = event -> {
            if (event.getEntity() == blaze && phase[0] == 1) event.setCanGrief(false);
        };
        NeoForge.EVENT_BUS.addListener(careful);
        sea.run(1400, tick -> {
            if (began[0] < 0 && blaze.moves().is(Move.DRINK)) began[0] = tick;
            if (phase[0] == 0) {
                if (blaze.fullness() == 0) return false;
                DevTest.LOG.info("COPPER blaze: drank {} at {}, after {} ticks", blaze.fluid(), tick, tick - began[0]);
                helper.assertTrue(blaze.fluid() == Fluids.LAVA && Math.abs(blaze.fullness() - 0.1) < 0.001 && sea.level.getBlockState(lava).isAir(), "has " + blaze.fluid() + " " + blaze.fullness());
                helper.assertTrue(tick - began[0] >= CopperBlaze.LIFT - 1, "too fast");
                phase[0] = 1;
                sea.level.setBlock(lava, Blocks.LAVA.defaultBlockState(), 2 | 16);
                return false;
            }
            helper.assertTrue(blaze.fluid() == Fluids.LAVA && sea.level.getBlockState(other).is(Blocks.WATER), "mixed them");
            if (phase[0] == 1) {
                // It may not take anything away here, but still drinks.
                helper.assertTrue(sea.level.getBlockState(lava).is(Blocks.LAVA), "took it anyway");
                if (blaze.fullness() < 0.999) return false;
                DevTest.LOG.info("COPPER blaze: full at {}", tick);
                phase[0] = 2;
                done[0] = tick;
                return false;
            }
            if (tick < done[0] + 150) return false;
            helper.assertTrue(blaze.fullness() == 1 && sea.level.getBlockState(lava).is(Blocks.LAVA), "drinks more than it can hold");
            NeoForge.EVENT_BUS.unregister(careful);
            return true;
        });
    }

    /** Whoever hurts it gets pushed at least 15 blocks away by water, and is as wet as if they stood in it. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void waterStream(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        CopperBlaze blaze = fill(blaze(sea, Metal.COPPER, -8, 0), Fluids.WATER, 10);
        Husk husk = dummy(sea, -4, 0, 100);
        husk.igniteForSeconds(60);
        int[] began = {-1}, wet = {0};
        double[] farthest = {0};
        sea.run(450, tick -> {
            if (tick == 5) blaze.hurt(sea.level.damageSources().mobAttack(husk), 1);
            if (began[0] < 0) {
                if (blaze.moves().is(Move.JET) && blaze.moves().phase() == 1) began[0] = tick;
                helper.assertTrue(tick < 60, "no stream");
                return false;
            }
            if (husk.isInWater()) wet[0]++;
            farthest[0] = Math.max(farthest[0], husk.distanceTo(blaze));
            if (blaze.moves().is(Move.JET)) return false;
            float used = 400 - blaze.fullness() * 400;
            DevTest.LOG.info("COPPER water stream: {} ticks, used {} of 400, wet for {}, pushed to {}, lost {}", tick - began[0], used, wet[0], farthest[0], 100 - husk.getHealth());
            helper.assertTrue(wet[0] > 10 && !husk.isOnFire() && !husk.isInWater(), "wet for " + wet[0] + ", burns " + husk.isOnFire());
            helper.assertTrue(farthest[0] >= 14.9 && used > 10 && used < 120, "pushed to " + farthest[0] + " with " + used);
            return true;
        });
    }

    /** Lava does what lava does, to someone who hits its owner. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void lavaStream(GameTestHelper helper) {
        Sea sea = new Sea(helper, 10);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        CopperBlaze blaze = give(player, fill(blaze(sea, Metal.COPPER, -2, 0), Fluids.LAVA, 1));
        Husk husk = dummy(sea, 6, 0, 100);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Set<String> sources = new TreeSet<>();
        Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> record = event -> {
            if (event.getEntity() == husk) sources.add(event.getSource().getMsgId() + " " + event.getNewDamage());
        };
        NeoForge.EVENT_BUS.addListener(record);
        int[] began = {-1};
        sea.run(450, tick -> {
            // Away from the kicks.
            husk.moveTo(sea.origin.add(9, YARD, 0));
            // Nobody can be hurt just after they joined.
            if (tick == 80) player.hurt(sea.level.damageSources().mobAttack(husk), 1);
            helper.assertTrue(player.getRemainingFireTicks() <= 0, "burnt its owner");
            if (began[0] < 0) {
                if (blaze.moves().is(Move.JET) && blaze.moves().phase() == 1) began[0] = tick;
                helper.assertTrue(tick < 160, "no stream, " + player.getHealth());
                return false;
            }
            if (blaze.moves().is(Move.JET)) return false;
            DevTest.LOG.info("COPPER lava stream: {} ticks, {} left, damage {}", tick - began[0], blaze.fullness(), sources);
            helper.assertTrue(blaze.fullness() == 0 && blaze.fluid() == Fluids.EMPTY, "stopped with " + blaze.fullness() + " left");
            helper.assertTrue(husk.isOnFire() && sources.stream().anyMatch(source -> source.startsWith("lava")), "no lava damage: " + sources);
            NeoForge.EVENT_BUS.unregister(record);
            return true;
        });
    }

    /** Buckets fill it and empty it. Milk is nothing one could stand in, so its stream only pushes. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void buckets(GameTestHelper helper) {
        Sea sea = new Sea(helper, 11);
        sea.yard(YARD_SIZE, 60, 60, 0, 0);
        Fluid milk = NeoForgeMod.MILK.get();
        ServerPlayer player = sea.player(-8, YARD, 3);
        CopperBlaze wild = blaze(sea, Metal.COPPER, -6, 6);
        helper.assertTrue(use(player, wild, Items.LAVA_BUCKET).is(Items.BUCKET) && wild.fluid() == Fluids.LAVA && Bond.of(wild) == null, "a wild one holds " + wild.fluid());
        helper.assertTrue(use(player, wild, Items.WATER_BUCKET).is(Items.BUCKET) && wild.isRemoved(), "water did not shrink a wild one");
        sea.level.getEntitiesOfClass(Flicker.class, around(sea)).forEach(Entity::discard);

        CopperBlaze blaze = give(player, blaze(sea, Metal.COPPER, -8, 0));
        helper.assertTrue(use(player, blaze, Items.WATER_BUCKET).is(Items.BUCKET) && blaze.isAlive() && blaze.fluid() == Fluids.WATER, "did not take water");
        helper.assertTrue(use(player, blaze, Items.LAVA_BUCKET).is(Items.LAVA_BUCKET) && blaze.fluid() == Fluids.WATER, "mixed water with lava");
        helper.assertTrue(use(player, blaze, Items.BUCKET).is(Items.WATER_BUCKET) && blaze.fluid() == Fluids.EMPTY, "did not give the water back");
        for (int i = 1; i <= 10; i++) helper.assertTrue(use(player, blaze, Items.MILK_BUCKET).is(Items.BUCKET) && blaze.fluid() == milk && Math.abs(blaze.fullness() - i / 10F) < 0.001, i + " buckets of milk: " + blaze.fullness());
        helper.assertTrue(use(player, blaze, Items.MILK_BUCKET).is(Items.MILK_BUCKET) && blaze.fullness() == 1, "took too much");
        helper.assertTrue(use(player, blaze, Items.BUCKET).is(Items.MILK_BUCKET) && Math.abs(blaze.fullness() - 0.9) < 0.001, "gave no milk");
        helper.assertTrue(Bond.of(blaze).order() == Bond.Order.FOLLOW, "took a bucket for an order");

        Husk husk = dummy(sea, -4, 0, 100);
        int[] began = {-1};
        double[] farthest = {0};
        sea.run(450, tick -> {
            if (tick == 5) blaze.hurt(sea.level.damageSources().mobAttack(husk), 1);
            helper.assertTrue(!husk.hasData(Content.DRENCHED) && husk.getMaxHeightFluidType().isAir(), "stands in milk");
            if (began[0] < 0) {
                if (blaze.moves().is(Move.JET) && blaze.moves().phase() == 1) began[0] = tick;
                helper.assertTrue(tick < 60, "no stream");
                return false;
            }
            farthest[0] = Math.max(farthest[0], husk.distanceTo(blaze));
            if (blaze.moves().is(Move.JET)) return false;
            DevTest.LOG.info("COPPER milk stream: {} ticks, {} left, pushed to {}, lost {}", tick - began[0], blaze.fullness(), farthest[0], 100 - husk.getHealth());
            helper.assertTrue(farthest[0] >= 14.9 && blaze.fullness() < 0.9, "pushed to " + farthest[0] + ", " + blaze.fullness() + " left");
            player.setShiftKeyDown(true);
            helper.assertTrue(use(player, blaze, Items.WATER_BUCKET).is(Items.BUCKET) && blaze.isRemoved(), "water did not shrink it while its owner sneaks");
            return true;
        });
    }

    /** One honeycomb is enough for good, also if it is saved, grows and shrinks. Green that is there already still burns off. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void waxKeepsOutTheWater(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        ServerPlayer player = sea.player(0, 0, 0);
        CopperFlicker bare = give(player, (CopperFlicker) sea.add(Content.flicker(Metal.COPPER), 5, -4, 0)), waxed = give(player, (CopperFlicker) sea.add(Content.flicker(Metal.COPPER), -5, -4, 0));
        CopperBlaze blaze = give(player, (CopperBlaze) sea.add(Content.blaze(Metal.COPPER), 0, -4, 5));
        for (Mob mob : new Mob[]{waxed, blaze}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEYCOMB, 3));
            for (int i = 0; i < 2; i++) player.interactOn(mob, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().getCount() == 2 && ((CopperMob) mob).isWaxed(), "took " + (3 - player.getMainHandItem().getCount()) + " honeycombs");
            helper.assertTrue(Bond.of(mob).order() == Bond.Order.FOLLOW, "took it for an order");
            edit(mob, tag -> {
            });
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sea.run(600, tick -> {
            if (tick < 300) return false;
            if (tick == 300) {
                DevTest.LOG.info("COPPER waxed: bare {}, Flicker {}, blaze {}", bare.oxidation(), waxed.oxidation(), blaze.oxidation());
                helper.assertTrue(waxed.isUnderWater() && blaze.isUnderWater() && bare.oxidation() > 0.02, "not under water: " + bare.oxidation());
                helper.assertTrue(waxed.oxidation() == 0 && blaze.oxidation() == 0, "turns green: " + waxed.oxidation() + ", " + blaze.oxidation());
                Flicker small = io.github.ashrielv.thebrine.pet.Taming.shrink(sea.level, blaze);
                helper.assertTrue(small instanceof CopperFlicker copper && copper.isWaxed(), "lost its wax when it shrank");
                // Up in the air with both, one of them half green.
                edit(waxed, tag -> tag.putInt("Oxidation", 3000));
                waxed.setNoAi(false);
                sea.put(player, 0, 40, 0);
                waxed.setPos(sea.origin.add(0, 38, 0));
                return false;
            }
            waxed.setDeltaMovement(Vec3.ZERO);
            waxed.setPos(sea.origin.add(0, 38, 0));
            if (tick < 400) return false;
            DevTest.LOG.info("COPPER waxed, in the air: {}", waxed.oxidation());
            helper.assertTrue(waxed.oxidation() == 0.5F && waxed.isWaxed(), "the green does not stay: " + waxed.oxidation());
            // First the wax comes off, then a quarter at a time.
            sea.put(player, 0, 38, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            float[] left = {0.5F, 0.25F, 0};
            for (int i = 0; i < 3; i++) {
                player.interactOn(waxed, InteractionHand.MAIN_HAND);
                helper.assertTrue(!waxed.isWaxed() && Math.abs(waxed.oxidation() - left[i]) < 0.011, "after scraping %s times: %s".formatted(i + 1, waxed.oxidation()));
            }
            helper.assertTrue(player.getMainHandItem().getDamageValue() == 3 && Bond.of(waxed).order() == Bond.Order.FOLLOW, "the axe: " + player.getMainHandItem().getDamageValue());
            return true;
        });
    }
}
