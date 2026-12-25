package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
        helper.assertTrue(entity.hasEffect(Content.ALEXS_BUBBLED), name + " does not have the effect of Alex's Caves");
        helper.assertTrue(!entity.hasEffect(Content.BUBBLED), name + " has the Brine's own effect");
        helper.assertTrue(entity.hasData(Content.IN_BUBBLE), "nobody can see the bubble of the " + name);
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
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(Content.bubbled().value());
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
                brine.addEffect(new MobEffectInstance(Content.ALEXS_BUBBLED, 100));
            }
            if (tick == 100) helper.assertTrue(!brine.isInWater(), "a bubbled Brine on land believes that it is in water");
            if (tick == 265) {
                DevTest.LOG.info("ALEX health {} to {}, air {}", healthBefore[0], player.getHealth(), player.getAirSupply());
                helper.assertTrue(player.getHealth() < healthBefore[0], "does not drown, air " + player.getAirSupply());
            }
            if (tick == 300) {
                helper.assertTrue(!player.hasEffect(Content.ALEXS_BUBBLED) && !player.hasData(Content.IN_BUBBLE), "the player's bubble never pops");
                helper.assertTrue(!villager.hasEffect(Content.ALEXS_BUBBLED) && !villager.hasData(Content.IN_BUBBLE), "the villager's bubble never pops");
                player.setHealth(20);
                shoot(brine, player);
            }
            if (tick == 320) {
                checkBubble(helper, player);
                sea.put(player, 20, 0, 0);
            }
            if (tick < 340) return false;
            helper.assertTrue(!player.hasEffect(Content.ALEXS_BUBBLED) && !player.hasData(Content.IN_BUBBLE), "water does not wash the bubble off");
            return true;
        });
    }
}
