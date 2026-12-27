package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Needs Alex's Caves and Citadel in run/alexscaves-tests/mods. */
@GameTestHolder("the_brine_alexscaves")
@PrefixGameTestTemplate(false)
public final class AlexsCavesTests {
    private AlexsCavesTests() {
    }

    private static void shoot(Brine brine, LivingEntity target) {
        WaterBolt bolt = Content.WATER_BOLT.get().create(brine.level());
        CompoundTag bubbling = new CompoundTag();
        bubbling.putBoolean("Bubbling", true);
        bolt.load(bubbling);
        bolt.setOwner(brine);
        bolt.moveTo(target.getX() - 3, target.getY() + 1, target.getZ());
        bolt.shoot(1, 0, 0, 0.6F, 0);
        brine.level().addFreshEntity(bolt);
    }

    private static void checkBubble(GameTestHelper helper, LivingEntity entity) {
        String name = entity.getType().toShortString();
        helper.assertTrue(entity.hasEffect(Content.ALEXS_BUBBLED.get()), name + " does not have the effect of Alex's Caves");
        helper.assertTrue(!entity.hasEffect(Content.BUBBLED.get()), name + " has the Brine's own effect");
        helper.assertTrue(Content.IN_BUBBLE.has(entity), "nobody can see the bubble of the " + name);
    }

    /** The waves of a uranium Flicker irradiate, natives of the Toxic Caves do not mind, and neither does somebody in a hazmat suit. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void irradiates(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(20, 60, 60, 0, 0);
        UraniumFlicker flicker = MetalTests.flicker(sea, Metal.URANIUM, 0, 0);
        flicker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ServerPlayer bare = sea.player(5, Sea.YARD, 0), half = sea.player(-5, Sea.YARD, 0), suited = sea.player(0, Sea.YARD, 5);
        Mob native1 = (Mob) BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("alexscaves:gammaroach")).create(sea.level);
        native1.moveTo(sea.origin.add(3, Sea.YARD, -3));
        native1.goalSelector.removeAllGoals(goal -> true);
        native1.targetSelector.removeAllGoals(goal -> true);
        sea.level.addFreshEntity(native1);
        List<EquipmentSlot> slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        List<String> pieces = List.of("mask", "chestplate", "leggings", "boots");
        for (int i = 0; i < 4; i++) {
            Item piece = BuiltInRegistries.ITEM.get(new ResourceLocation("alexscaves:hazmat_" + pieces.get(i)));
            helper.assertTrue(piece != Items.AIR, "there is no " + pieces.get(i));
            suited.setItemSlot(slots.get(i), new ItemStack(piece));
            if (i < 2) half.setItemSlot(slots.get(i), new ItemStack(piece));
        }
        double[] first = {0};
        sea.run(380, tick -> {
            if (tick < 70) {
                for (ServerPlayer player : List.of(bare, half, suited)) {
                    player.setHealth(20);
                    player.removeAllEffects();
                }
                return false;
            }
            flicker.setTarget(bare);
            if (tick == 110) first[0] = half.getHealth();
            if (tick < 300) return false;
            DevTest.LOG.info("ALEX radiation: bare {}, half {}, suited {}, native {}", bare.getHealth(), half.getHealth(), suited.getHealth(), native1.getHealth());
            helper.assertTrue(bare.hasEffect(Content.IRRADIATED.get()) && half.hasEffect(Content.IRRADIATED.get()), "nobody is irradiated");
            helper.assertTrue(!bare.hasEffect(MobEffects.POISON), "poisoned as well");
            helper.assertTrue(!suited.hasEffect(Content.IRRADIATED.get()) && suited.getHealth() == 20, "the suit does not help");
            helper.assertTrue(bare.getHealth() < half.getHealth() && half.getHealth() < 20, "half a suit does not help half: " + bare.getHealth() + ", " + half.getHealth());
            helper.assertTrue(!native1.hasEffect(Content.IRRADIATED.get()) && native1.getHealth() == native1.getMaxHealth(), "the native got hurt");
            helper.assertTrue(native1.goalSelector.getAvailableGoals().isEmpty(), "the native is afraid");
            return true;
        });
    }

    /** Its meltdown sets off sirens far away, and is the real bomb in the end. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void nuclearSirens(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(20, 60, 60, 0, 0);
        UraniumBlaze blaze = MetalTests.blaze(sea, Metal.URANIUM, 0, 0);
        BlockPos at = BlockPos.containing(sea.origin.add(60, Sea.YARD, 20));
        Block siren = BuiltInRegistries.BLOCK.get(new ResourceLocation("alexscaves:nuclear_siren"));
        helper.assertTrue(siren != Blocks.AIR, "there is no siren");
        sea.level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
        sea.level.setBlockAndUpdate(at, siren.defaultBlockState());
        boolean[] howls = {false};
        int[] gone = {-1};
        sea.run(480, tick -> {
            boolean on = isHowling(sea, at);
            if (tick <= 40) helper.assertTrue(!on, "howls for no reason");
            if (tick == 40) blaze.setHealth(3);
            howls[0] |= on;
            if (blaze.isAlive()) return false;
            if (gone[0] < 0) {
                gone[0] = tick;
                helper.assertTrue(howls[0], "the siren does not howl");
            }
            if (tick < gone[0] + 5) return false;
            if (tick == gone[0] + 5) {
                List<String> there = sea.level.getEntitiesOfClass(Entity.class, MetalTests.around(sea)).stream().map(entity -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()).toList();
                helper.assertTrue(there.contains("alexscaves:nuclear_explosion") && !there.contains("the_brine:nuclear_blast"), "blew up as " + there);
            }
            if (tick < gone[0] + 60) return false;
            BlockPos floor = BlockPos.containing(sea.origin).above(Sea.YARD - 1);
            int holes = 0;
            for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-20, 0, -20), floor.offset(20, 0, 20))) if (!sea.level.getBlockState(pos).is(Blocks.STONE)) holes++;
            DevTest.LOG.info("ALEX blast: {} holes", holes);
            helper.assertTrue(holes > 330 && holes < 720, holes + " holes");
            helper.assertTrue(!isHowling(sea, at), "still howls");
            return true;
        });
    }

    private static boolean isHowling(Sea sea, BlockPos at) {
        BlockEntity siren = sea.level.getBlockEntity(at);
        try {
            return (boolean) siren.getClass().getMethod("isActivated", BlockState.class).invoke(siren, sea.level.getBlockState(at));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A copper blaze drinks its acid like anything else, and whoever gets hit by that has been in acid, with all that comes of it. */
    @GameTest(template = "pad", timeoutTicks = 2500, batch = "acid")
    public static void acidStream(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(26, 60, 60, 0, 0);
        Fluid fluid = BuiltInRegistries.FLUID.get(new ResourceLocation("alexscaves", "acid"));
        BlockPos source = BlockPos.containing(sea.origin.add(-6, Sea.YARD - 1, 0));
        sea.level.setBlock(source, fluid.defaultFluidState().createLegacyBlock(), 2 | 16);
        CopperBlaze blaze = MetalTests.blaze(sea, Metal.COPPER, -8, 0);
        Husk[] husk = {null};
        int[] began = {-1};
        sea.run(2400, tick -> {
            if (husk[0] == null) {
                if (blaze.fullness() == 0) return false;
                helper.assertTrue(blaze.fluid() == fluid && fluid != Fluids.EMPTY && sea.level.getBlockState(source).isAir(), "drank " + blaze.fluid());
                CopperTests.fill(blaze, fluid, 10);
                husk[0] = MetalTests.dummy(sea, 4, 0, 900);
                husk[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                blaze.hurt(sea.level.damageSources().mobAttack(husk[0]), 1);
                return false;
            }
            if (blaze.fullness() < 0.2) CopperTests.fill(blaze, fluid, 10);
            if (began[0] < 0 && blaze.moves().is(Move.JET) && blaze.moves().phase() == 1) began[0] = tick;
            if (!blaze.moves().is(Move.JET) && tick % 20 == 0) blaze.hurt(sea.level.damageSources().mobAttack(husk[0]), 0.01F);
            DamageSource last = husk[0].getLastDamageSource();
            if (last == null || !last.typeHolder().is(new ResourceLocation("alexscaves", "acid"))) return false;
            DevTest.LOG.info("ACID: hurt by {} after {} ticks of the stream, {} health left of 900", last, tick - began[0], husk[0].getHealth());
            helper.assertTrue(began[0] >= 0, "nobody has even aimed at it");
            return true;
        });
    }

    /** Its bolts give the effect of Alex's Caves, which drowns, runs out and washes off as it does there. */
    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void usesTheOriginalEffect(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.divingGear = false;
        sea.platform(-6, 6, -12, 12, Sea.SURFACE);
        double top = Sea.SURFACE + 1 - sea.origin.y;
        ServerPlayer player = sea.player(0, top, -8);
        Villager villager = sea.still(EntityType.VILLAGER, 0, top, 8);
        Brine brine = sea.still(Content.BRINE.get(), 0, top, 0);
        float[] healthBefore = {0};
        sea.run(600, tick -> {
            if (tick == 5) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(Content.bubbled());
                helper.assertTrue(id.toString().equals("alexscaves:bubbled"), "uses " + id);
            }
            if (tick == 70) {
                shoot(brine, player);
                shoot(brine, villager);
            }
            if (tick == 90) {
                checkBubble(helper, player);
                checkBubble(helper, villager);
                healthBefore[0] = player.getHealth();
                brine.addEffect(new MobEffectInstance(Content.ALEXS_BUBBLED.get(), 100));
            }
            if (tick == 100) helper.assertTrue(!brine.isInWater(), "a bubbled Brine on land believes that it is in water");
            if (tick == 265) {
                DevTest.LOG.info("ALEX health {} to {}, air {}", healthBefore[0], player.getHealth(), player.getAirSupply());
                helper.assertTrue(player.getHealth() < healthBefore[0], "does not drown, air " + player.getAirSupply());
            }
            if (tick == 300) {
                helper.assertTrue(!player.hasEffect(Content.ALEXS_BUBBLED.get()) && !Content.IN_BUBBLE.has(player), "the player's bubble never pops");
                helper.assertTrue(!villager.hasEffect(Content.ALEXS_BUBBLED.get()) && !Content.IN_BUBBLE.has(villager), "the villager's bubble never pops");
                player.setHealth(20);
                shoot(brine, player);
            }
            if (tick == 320) {
                checkBubble(helper, player);
                sea.put(player, 20, 0, 0);
            }
            if (tick < 340) return false;
            helper.assertTrue(!player.hasEffect(Content.ALEXS_BUBBLED.get()) && !Content.IN_BUBBLE.has(player), "water does not wash the bubble off");
            return true;
        });
    }
}
