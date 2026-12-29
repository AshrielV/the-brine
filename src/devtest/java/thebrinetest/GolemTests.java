package thebrinetest;

import io.github.ashrielv.thebrine.compat.Golems;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Golems of Modular Golems that join the patrol of a bronze pylon. */
@GameTestHolder("the_brine_golem")
@PrefixGameTestTemplate(false)
public final class GolemTests {
    private GolemTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void golemsPatrol(GameTestHelper helper) {
        Inside.golems(helper, false);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void golemsSail(GameTestHelper helper) {
        Inside.golems(helper, true);
    }

    private static final class Inside {
        static void golems(GameTestHelper helper, boolean aboard) {
            Sea sea = CreateTests.Inside.sea(helper, aboard ? 1 : 0, 50);
            ServerPlayer player = sea.player(0, Sea.YARD, 20);
            BlockPos built = CreateTests.Inside.at(sea, 0, 0).above(aboard ? 4 : 0);
            if (aboard) for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) sea.level.setBlockAndUpdate(built.offset(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(built.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.BRONZE), built.below());
            ArmPlacement.assignBurners(sea.level, built, PatrolTests.Inside.square(built, 6));
            BlockPos[] at = {built};
            ItemStack card = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("modulargolems:white_config_card")));
            helper.assertTrue(Golems.isCard(card), "no card: " + card);
            Mob[] golem = {null};
            boolean[] seen = new boolean[4];
            sea.run(800, tick -> {
                if (tick == 2 && aboard) {
                    BlockPos ship = CreateTests.Inside.assemble(sea, built.offset(-9, -1, -9), built.offset(9, 0, 9));
                    for (BlockPos pos : BlockPos.betweenClosed(ship.offset(-20, -5, -20), ship.offset(20, 5, 20))) if (Pylon.at(sea.level, pos) != null) at[0] = pos.immutable();
                    helper.assertTrue(at[0] != built, "no ship");
                }
                BlockPos pos = at[0];
                if (tick == (aboard ? 60 : 5)) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, card);
                    PylonTests.useOn(player, card, pos, Direction.UP);
                    golem[0] = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("modulargolems:humanoid_golem")).create(sea.level);
                    golem[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                    golem[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.3);
                    golem[0].setHealth(100);
                    Vec3 there = SubLevels.outside(sea.level, pos, Vec3.atBottomCenterOf(pos).add(3, 0.3, 0));
                    golem[0].moveTo(there);
                    sea.level.addFreshEntity(golem[0]);
                    try {
                        golem[0].getClass().getMethod("setConfigCard", java.util.UUID.class, int.class).invoke(golem[0], player.getUUID(), 0);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
                if (golem[0] == null) return false;
                List<BlockPos> route = PatrolTests.Inside.square(pos, 6);
                for (int i = 0; i < 4; i++) if (golem[0].position().distanceTo(SubLevels.outside(sea.level, pos, Vec3.atBottomCenterOf(route.get(i)))) < 1.6) seen[i] = true;
                if (tick % 60 == 0) DevTest.LOG.info("PATROL golem at {}, {} {} {} {}", sea.offset(golem[0]), seen[0], seen[1], seen[2], seen[3]);
                helper.assertTrue(tick < 700, "golem does not walk");
                return seen[0] && seen[1] && seen[2] && seen[3];
            });
        }
    }
}
