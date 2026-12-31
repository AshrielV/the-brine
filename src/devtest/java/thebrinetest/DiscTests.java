package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.create.PlayMode;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.DiscGifts;
import io.github.ashrielv.thebrine.metal.DiscPlayer;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.Optional;

import static thebrinetest.Sea.YARD;

/** The pylon of a brass blaze, which plays music discs. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class DiscTests {
    private DiscTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 100)
    public static void discGifts(GameTestHelper helper) {
        List<Holder.Reference<MobEffect>> good = BuiltInRegistries.MOB_EFFECT.holders().filter(effect -> effect.value().getCategory() == MobEffectCategory.BENEFICIAL).toList();
        List<Item> discs = BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(DataComponents.JUKEBOX_PLAYABLE)).toList();
        StringBuilder all = new StringBuilder();
        for (Item disc : discs) all.append(disc).append("=").append(DiscGifts.of(new ItemStack(disc)).getRegisteredName()).append(" ");
        DevTest.LOG.info("DISC {} effects, {} discs: {}", good.size(), discs.size(), all);
        helper.assertTrue(DiscGifts.of(new ItemStack(Items.MUSIC_DISC_13)).is(MobEffects.MOVEMENT_SPEED) && DiscGifts.of(new ItemStack(Items.MUSIC_DISC_CAT)).is(MobEffects.DIG_SPEED), "wrong gifts");
        for (int i = 0; i < discs.size(); i++) helper.assertTrue(DiscGifts.of(new ItemStack(discs.get(i))).value() == good.get(i % good.size()).value(), "wrong gift of " + discs.get(i));
        helper.succeed();
    }

    @GameTest(template = "pad", timeoutTicks = 2600)
    public static void playsDiscs(GameTestHelper helper) {
        Inside.plays(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void instantDiscs(GameTestHelper helper) {
        Inside.instant(helper);
    }

    /** Those that patrol for whoever has put it there, but not those of somebody else, or other mobs. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void cheersSkeletonBlazes(GameTestHelper helper) {
        Inside.guards(helper);
    }

    private static final class Inside {
        static DiscPlayer player(Sea sea, BlockPos pos) {
            return (DiscPlayer) Pylon.at(sea.level, pos).job();
        }

        static void click(Sea sea, ServerPlayer player, BlockPos pos, ItemStack held) {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            player.gameMode.useItemOn(player, sea.level, held, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.4, 0), Direction.UP, pos, false));
        }

        static void plays(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 12, 40);
            ServerPlayer near = sea.player(3, YARD, 3), far = sea.player(0, YARD, 25), away = sea.player(0, YARD, -36);
            BlockPos pylon = CreateTests.Inside.pylon(sea, near, Metal.BRASS, 0, 0);
            IItemHandler slot = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, pylon, Direction.UP);
            click(sea, near, pylon, new ItemStack(Items.MUSIC_DISC_13));
            helper.assertTrue(near.getMainHandItem().isEmpty() && player(sea, pylon).disc().is(Items.MUSIC_DISC_13), "does not take the disc");
            click(sea, near, pylon, new ItemStack(Items.MUSIC_DISC_CAT));
            helper.assertTrue(player(sea, pylon).disc().is(Items.MUSIC_DISC_CAT) && near.getInventory().contains(new ItemStack(Items.MUSIC_DISC_13)), "does not swap discs");
            click(sea, near, pylon, ItemStack.EMPTY);
            helper.assertTrue(player(sea, pylon).disc().isEmpty() && near.getMainHandItem().is(Items.MUSIC_DISC_CAT), "does not give the disc back");
            click(sea, near, pylon, new ItemStack(Items.MUSIC_DISC_11));
            int[] ended = {0};
            Holder<MobEffect> gift = DiscGifts.of(new ItemStack(Items.MUSIC_DISC_11));
            sea.run(2400, tick -> {
                MobEffectInstance has = near.getEffect(gift), other = far.getEffect(gift);
                helper.assertTrue(away.getEffect(gift) == null, "reaches too far");
                if (tick == 200) {
                    DevTest.LOG.info("DISC 11 gives {}, further away {}", has, other);
                    helper.assertTrue(has != null && has.getAmplifier() == 0 && has.getDuration() <= 160 && has.getDuration() > 50 && other == null, "wrong effect " + has);
                    helper.assertTrue(CreateTests.Inside.isOpen(sea, pylon) && slot.extractItem(0, 1, true).isEmpty(), "gives the disc away while it plays");
                    CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("brass"), 1000);
                }
                if (tick == 260) {
                    DevTest.LOG.info("DISC 11 with fuel gives {}, further away {}", has, other);
                    helper.assertTrue(has != null && has.getAmplifier() == 1 && has.getDuration() > 1600 && has.getDuration() <= 1800 && other != null && other.getAmplifier() == 1, "wrong effect with fuel " + has);
                    CreateTests.Inside.set(sea, pylon, PlayMode.ONCE);
                }
                if (tick > 260 && ended[0] == 0 && !slot.extractItem(0, 1, true).isEmpty()) {
                    ended[0] = tick;
                    DevTest.LOG.info("DISC 11 ends after {}", tick);
                    helper.assertTrue(tick > 1430 && tick < 1450, "ends at " + tick);
                }
                if (ended[0] > 0 && tick == ended[0] + 60) {
                    helper.assertTrue(!slot.extractItem(0, 1, true).isEmpty(), "plays again");
                    CreateTests.Inside.set(sea, pylon, PlayMode.LOOP);
                }
                if (ended[0] > 0 && tick == ended[0] + 70) {
                    helper.assertTrue(slot.extractItem(0, 1, true).isEmpty(), "does not play again");
                    CreateTests.Inside.signal(sea, pylon, false);
                }
                if (ended[0] == 0 || tick < ended[0] + 80) return false;
                helper.assertTrue(!slot.extractItem(0, 1, true).isEmpty(), "plays without a signal");
                sea.level.setBlockAndUpdate(pylon, Blocks.AIR.defaultBlockState());
                helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(pylon).inflate(2), item -> item.getItem().is(Items.MUSIC_DISC_11)).size() == 1, "loses the disc");
                return true;
            });
        }

        static void guards(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 23, 28);
            ServerPlayer owner = sea.player(3, YARD, 3), stranger = sea.player(-20, YARD, 3);
            BlockPos disc = CreateTests.Inside.pylon(sea, owner, Metal.BRASS, 4, 0);
            BlockPos bronze = CreateTests.Inside.pylon(sea, owner, Metal.BRONZE, 0, -6);
            ArmPlacement.assignBurners(sea.level, bronze, PatrolTests.Inside.square(bronze, 3));
            CreateTests.Inside.fill(sea, bronze, CreateTests.Inside.molten("bronze"), 1000);
            // Neither one of somebody else, nor one that is on nobody's side, and out of sight, so that they do not fight.
            BoneBlaze[] others = new BoneBlaze[2];
            for (int i = 0; i < 2; i++) {
                others[i] = sea.still(Content.BONE_BLAZE.get(), 9, YARD + 3, i * 3);
                others[i].setInvulnerable(true);
            }
            others[0].setData(Content.BOND, new Bond(stranger.getUUID(), Bond.Order.STAY, others[0].blockPosition(), 0, Optional.empty()));
            Mob villager = sea.still(EntityType.VILLAGER, 6, YARD, 3);
            Holder<MobEffect> gift = DiscGifts.of(new ItemStack(Items.MUSIC_DISC_11));
            sea.run(460, tick -> {
                if (tick == 200) click(sea, owner, disc, new ItemStack(Items.MUSIC_DISC_11));
                if (tick < 260) return false;
                List<BoneBlaze> guards = ((Patrol) Pylon.at(sea.level, bronze).job()).guards();
                long cheered = guards.stream().filter(one -> one.hasEffect(gift)).count();
                DevTest.LOG.info("DISC 11 for skeleton blazes: {} of {}, others {} and {}, {}", cheered, guards.size(), others[0].hasEffect(gift), others[1].hasEffect(gift), guards.getFirst().getEffect(gift));
                helper.assertTrue(guards.size() > 7 && cheered == guards.size(), "leaves out its own");
                helper.assertTrue(!others[0].hasEffect(gift) && !others[1].hasEffect(gift) && !villager.hasEffect(gift), "is good for the others as well");
                helper.assertTrue(owner.hasEffect(gift) && stranger.hasEffect(gift) == (stranger.distanceToSqr(Vec3.atCenterOf(disc)) < 16 * 16), "forgets the players");
                return true;
            });
        }

        /** Instant health once every 8 seconds. */
        static void instant(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 13, 12);
            ServerPlayer near = sea.player(3, YARD, 3);
            BlockPos pylon = CreateTests.Inside.pylon(sea, near, Metal.BRASS, 0, 0);
            Item disc = BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(DataComponents.JUKEBOX_PLAYABLE) && DiscGifts.of(new ItemStack(item)).is(MobEffects.HEAL)).findFirst().orElseThrow();
            near.getFoodData().setFoodLevel(10);
            near.setHealth(2);
            float[] last = {2};
            List<Integer> heals = new java.util.ArrayList<>();
            click(sea, near, pylon, new ItemStack(disc));
            sea.run(500, tick -> {
                near.getFoodData().setFoodLevel(10);
                if (near.getHealth() > last[0]) heals.add(tick);
                last[0] = near.getHealth();
                if (tick < 400) return false;
                DevTest.LOG.info("DISC {} heals at {}, health {}", disc, heals, near.getHealth());
                helper.assertTrue(heals.size() == 3 && heals.get(1) - heals.get(0) == 160 && near.getHealth() == 14, "heals at " + heals);
                return true;
            });
        }
    }
}
