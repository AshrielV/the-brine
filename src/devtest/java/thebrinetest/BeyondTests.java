package thebrinetest;

import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.TreeSet;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.dummy;
import static thebrinetest.Sea.YARD;

/** With The Beyond, whose fluid does something to those inside of it that no other fluid does. The mod knows nothing about it. */
@GameTestHolder("the_brine_beyond")
@PrefixGameTestTemplate(false)
public final class BeyondTests {
    private BeyondTests() {
    }

    private static Fluid gellidVoid() {
        Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse("the_beyond:gellid_void"));
        if (fluid == Fluids.EMPTY) throw new IllegalStateException("The Beyond is missing");
        return fluid;
    }

    /** Drinks it, and it lifts whoever gets hit by it and gives them the effect that it gives to swimmers. */
    @GameTest(template = "pad", timeoutTicks = 2500)
    public static void gellidVoidStream(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(26, 60, 60, 0, 0);
        Fluid fluid = gellidVoid();
        BlockPos source = BlockPos.containing(sea.origin.add(-6, YARD - 1, 0));
        sea.level.setBlock(source, fluid.defaultFluidState().createLegacyBlock(), 2 | 16);
        CopperBlaze blaze = blaze(sea, Metal.COPPER, -8, 0);
        Husk[] husk = {null, null};
        int[] began = {-1}, times = {0};
        double[] rise = {0, 0};
        Set<String> effects = new TreeSet<>();
        sea.run(2400, tick -> {
            if (husk[0] == null) {
                if (blaze.fullness() == 0) return false;
                helper.assertTrue(blaze.fluid() == fluid && sea.level.getBlockState(source).isAir(), "drank " + blaze.fluid());
                CopperTests.fill(blaze, fluid, 10);
                husk[0] = dummy(sea, 4, 0, 900);
                husk[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                blaze.hurt(sea.level.damageSources().mobAttack(husk[0]), 1);
                return false;
            }
            if (blaze.fullness() < 0.2) CopperTests.fill(blaze, fluid, 10);
            // Always in the same place, so that only what the fluid does to its speed is left to see.
            double up = husk[0].getDeltaMovement().y;
            if (blaze.moves().is(Move.JET) && blaze.moves().phase() == 1) {
                if (began[0] < 0) began[0] = tick;
                if (tick > began[0] + 10) rise[0] = Math.max(rise[0], up);
            }
            if (husk[0].distanceTo(blaze) > 13 || husk[0].getY() > sea.origin.y + YARD + 3) {
                times[0]++;
                husk[0].moveTo(sea.origin.add(4, YARD, 0));
                husk[0].setDeltaMovement(0, 0, 0);
            }
            if (!blaze.moves().is(Move.JET) && tick % 20 == 0) blaze.hurt(sea.level.damageSources().mobAttack(husk[0]), 0.01F);
            for (MobEffectInstance effect : husk[0].getActiveEffects()) effects.add(effect.getEffect().getRegisteredName());
            if (effects.isEmpty()) return false;
            DevTest.LOG.info("BEYOND: after {} ticks of the stream {}, rose with up to {} per tick, {} times to the top", tick - began[0], effects, rise[0], times[0]);
            helper.assertTrue(effects.stream().allMatch(name -> name.startsWith("the_beyond:")) && rise[0] > 0.02, effects + ", rose " + rise[0]);
            return true;
        });
    }
}
