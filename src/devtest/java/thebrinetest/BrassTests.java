package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.client.music.MetalVoice;
import io.github.ashrielv.thebrine.client.music.Rhythm;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.GuardNote;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static thebrinetest.MetalTests.blaze;
import static thebrinetest.MetalTests.flicker;
import static thebrinetest.Sea.YARD;

/** The brass ones: hops, what each of the six instruments does and to whom, the note that takes a hit, and the ear for music. */
@GameTestHolder("the_brine_brass")
@PrefixGameTestTemplate(false)
public final class BrassTests {
    private static final int SIZE = 26;

    private BrassTests() {
    }

    private static double flat(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    private static <T extends Mob> T own(ServerPlayer owner, T mob) {
        mob.setData(Content.BOND, new Bond(owner.getUUID(), Bond.Order.WANDER, mob.blockPosition(), 0, Optional.empty()));
        return mob;
    }

    private static IronGolem foe(Sea sea, double x, double z) {
        IronGolem golem = sea.add(EntityType.IRON_GOLEM, x, YARD, z);
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        golem.setHealth(1000);
        golem.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        golem.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return golem;
    }

    /** Somebody who stays where they are, and still has a mind of their own. */
    private static <T extends Mob> T still(Sea sea, EntityType<T> type, double x, double z) {
        T mob = sea.add(type, x, YARD, z);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.setPersistenceRequired();
        return mob;
    }

    private static boolean has(LivingEntity mob, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance instance = mob.getEffect(effect);
        return instance != null && instance.getAmplifier() == amplifier;
    }

    private static List<LivingEntity> near(Sea sea, Mob mob) {
        return sea.level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(15), other -> other != mob);
    }

    // The Flicker

    /** Never takes a step: a few hops, a break, and a few more, and it gets where it wants to be. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void hops(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(SIZE, 60, 60, 0, 0);
        // Up a step on its way.
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(sea.origin.add(-1, YARD, -8)), BlockPos.containing(sea.origin.add(3, YARD, 8)))) sea.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        BrassFlicker flicker = flicker(sea, Metal.BRASS, 14, 0);
        flicker.goalSelector.removeAllGoals(goal -> true);
        Vec3 goal = sea.origin.add(-14, YARD, 0);
        int[] hops = {0}, breaks = {0};
        double[] walked = {0}, last = {14};
        boolean[] was = {true};
        sea.run(380, tick -> {
            if (tick < 20) return false;
            if (tick % 20 == 0) flicker.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            boolean grounded = flicker.onGround();
            double x = sea.offset(flicker).x;
            if (grounded && was[0]) {
                walked[0] += Math.abs(x - last[0]);
                breaks[0]++;
            }
            if (was[0] && !grounded) hops[0]++;
            was[0] = grounded;
            last[0] = x;
            if (flicker.position().distanceTo(goal) > 2) return false;
            DevTest.LOG.info("{} hops and {} ticks on the ground in {} ticks, {} blocks on foot", hops[0], breaks[0], tick - 20, String.format("%.2f", walked[0]));
            helper.assertTrue(hops[0] >= 9 && hops[0] < 35, hops[0] + " hops");
            helper.assertTrue(breaks[0] > 15, "no breaks");
            helper.assertTrue(walked[0] < 2.5, "walks " + walked[0]);
            return true;
        });
    }

    /** The chime speeds up three of them and heals them, the undead as well, and the flute makes a single one strong. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void playsForFriends(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(SIZE, 60, 60, 0, 0);
        IronGolem golem = foe(sea, -10, 0);
        BrassFlicker flicker = flicker(sea, Metal.BRASS, 4, 0);
        List<Mob> friends = new ArrayList<>();
        for (int i = 0; i < 3; i++) friends.add(still(sea, EntityType.HUSK, 6, i * 3 - 6));
        for (int i = 0; i < 2; i++) friends.add(still(sea, EntityType.SPIDER, 8, i * 4 + 2));
        boolean[] healed = {false, false}, heard = {false};
        int[] most = {0, 0};
        sea.run(480, tick -> {
            flicker.setTarget(golem);
            for (Mob friend : friends) {
                friend.setTarget(golem);
                boolean undead = friend instanceof Husk;
                if (tick == 1) friend.setHealth(6);
                if (has(friend, undead ? MobEffects.POISON : MobEffects.REGENERATION, 1)) {
                    helper.assertTrue(has(friend, MobEffects.MOVEMENT_SPEED, 0), "healed, but not faster");
                    if (friend.getHealth() > 9) healed[undead ? 0 : 1] = true;
                }
                helper.assertTrue(!friend.hasEffect(undead ? MobEffects.REGENERATION : MobEffects.POISON), "the wrong cure for " + friend);
                helper.assertTrue(friend.getHealth() >= 6, "hurt by the cure");
            }
            if (flicker.moves().is(Move.CHIME)) {
                if (!heard[0]) DevTest.LOG.info("Chimes at {} for {}", tick, near(sea, flicker));
                heard[0] = true;
            }
            int faster = (int) friends.stream().filter(friend -> friend.hasEffect(MobEffects.MOVEMENT_SPEED)).count(), stronger = (int) friends.stream().filter(friend -> has(friend, MobEffects.DAMAGE_BOOST, 1)).count();
            // The next chime comes before the last one has worn off, for those who have not had it.
            if (tick < 150) most[0] = Math.max(most[0], faster);
            if (tick < 150) most[1] = Math.max(most[1], stronger);
            helper.assertTrue(golem.getHealth() > 0 && golem.getLastHurtByMob() != flicker, "attacks by itself");
            if (tick < 150 || !healed[0] || !healed[1]) return false;
            DevTest.LOG.info("{} faster and {} stronger at a time", most[0], most[1]);
            helper.assertTrue(heard[0] && most[0] == 3, most[0] + " faster ones");
            helper.assertTrue(most[1] == 1, most[1] + " stronger ones");
            return true;
        });
    }

    /** Without friends it runs, and whistles all the way. That withers or blinds those who come after it, and does nothing else to them. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void fleesAndWhistles(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(SIZE, 60, 60, 0, 0);
        BrassFlicker flicker = flicker(sea, Metal.BRASS, 3, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        int[] whistles = {0}, seen = {-1};
        double[] far = {0};
        boolean[] withered = {false}, blind = {false};
        sea.run(480, tick -> {
            flicker.setTarget(player);
            // Whoever wants to hear more has to come along.
            if (tick % 60 == 59) {
                far[0] = Math.max(far[0], flat(flicker, player));
                Vec3 near = sea.offset(flicker);
                sea.put(player, Math.max(-20, Math.min(20, near.x + 4)), YARD, near.z);
            }
            if (flicker.moves().is(Move.WHISTLE) && flicker.moves().count() != seen[0]) {
                seen[0] = flicker.moves().count();
                whistles[0]++;
            }
            helper.assertTrue(!flicker.moves().is(Move.CHIME) && !flicker.moves().is(Move.FLUTE), "plays for nobody but " + near(sea, flicker));
            MobEffectInstance wither = player.getEffect(MobEffects.WITHER), dark = player.getEffect(MobEffects.BLINDNESS);
            if (wither != null) {
                withered[0] = true;
                helper.assertTrue(wither.getDuration() <= 160, "withers for " + wither.getDuration());
            }
            if (dark != null) {
                blind[0] = true;
                helper.assertTrue(dark.getDuration() <= 80, "blind for " + dark.getDuration());
            }
            helper.assertTrue(player.getLastHurtByMob() != flicker, "hurts by itself");
            if (tick < 400) return false;
            DevTest.LOG.info("{} whistles, up to {} away", whistles[0], String.format("%.1f", far[0]));
            helper.assertTrue(whistles[0] >= 6, "only " + whistles[0] + " whistles");
            helper.assertTrue(withered[0] && blind[0], "withered " + withered[0] + ", blind " + blind[0]);
            helper.assertTrue(far[0] > 9, "does not run");
            return true;
        });
    }

    /** A tame one plays for its owner and their pets, and whistles at monsters, which wither. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void playsForItsOwner(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        sea.yard(SIZE, 60, 60, 0, 0);
        ServerPlayer owner = sea.player(0, YARD, 0);
        BrassFlicker flicker = own(owner, flicker(sea, Metal.BRASS, 2, 2));
        Creeper creeper = still(sea, EntityType.CREEPER, 9, 0);
        creeper.setNoAi(true);
        creeper.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        creeper.setHealth(200);
        boolean[] got = {false, false, false};
        sea.run(480, tick -> {
            flicker.setTarget(creeper);
            got[0] |= has(owner, MobEffects.REGENERATION, 1) && has(owner, MobEffects.MOVEMENT_SPEED, 0);
            got[1] |= has(owner, MobEffects.DAMAGE_BOOST, 1);
            got[2] |= creeper.hasEffect(MobEffects.WITHER);
            helper.assertTrue(!owner.hasEffect(MobEffects.WITHER) && !creeper.hasEffect(MobEffects.REGENERATION), "mixes them up");
            if (tick == 479) DevTest.LOG.info("chime {}, flute {}, whistle {}", got[0], got[1], got[2]);
            return got[0] && got[1] && got[2];
        });
    }

    // The blaze

    /** Everybody who has nothing better to do comes from far away, and all of them are faster and heal. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void ringsTheAlarm(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        sea.yard(SIZE, 60, 60, 0, 0);
        IronGolem golem = foe(sea, -12, 0), other = foe(sea, 20, 20);
        BrassBlaze blaze = blaze(sea, Metal.BRASS, 0, 0);
        Husk near = still(sea, EntityType.HUSK, 3, 6), far = still(sea, EntityType.HUSK, 24, -22), busy = still(sea, EntityType.HUSK, 18, 14);
        Spider spider = still(sea, EntityType.SPIDER, 22, 0);
        ServerPlayer stranger = sea.player(24, YARD, -8);
        Wolf dog = sea.add(EntityType.WOLF, 20, YARD, -10);
        dog.tame(stranger);
        stranger.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        for (Mob mob : List.of(near, far, busy, spider)) {
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.goalSelector.removeAllGoals(goal -> true);
        }
        sea.run(480, tick -> {
            blaze.setTarget(golem);
            busy.setTarget(other);
            if (!Stream.of(near, far, busy, spider).allMatch(mob -> mob.hasEffect(MobEffects.MOVEMENT_SPEED))) {
                helper.assertTrue(tick < 200, "nobody hears the alarm");
                if (tick < 20) for (Mob mob : List.of(near, far, spider)) helper.assertTrue(mob.getTarget() == null, "has a target already");
                return false;
            }
            for (Mob mob : List.of(near, far, spider)) helper.assertTrue(mob.getTarget() == golem, mob + " goes for " + mob.getTarget());
            helper.assertTrue(busy.getTarget() == other, "forgets whom it was after");
            helper.assertTrue(dog.getTarget() == null && !dog.hasEffect(MobEffects.MOVEMENT_SPEED), "the dog of somebody else comes as well");
            helper.assertTrue(has(near, MobEffects.MOVEMENT_SPEED, 1) && has(near, MobEffects.DIG_SPEED, 0) && has(near, MobEffects.POISON, 1), "not empowered: " + near.getActiveEffects());
            helper.assertTrue(has(spider, MobEffects.MOVEMENT_SPEED, 1) && has(spider, MobEffects.REGENERATION, 1), "not empowered: " + spider.getActiveEffects());
            DevTest.LOG.info("The alarm reached somebody {} blocks away after {} ticks", String.format("%.0f", flat(blaze, far)), tick);
            return true;
        });
    }

    /** Six of its friends get a note, and that takes one hit for them, whatever it is, but not a burn or a fall. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void harpProtects(GameTestHelper helper) {
        Sea sea = new Sea(helper, 5);
        sea.yard(SIZE, 60, 60, 0, 0);
        IronGolem golem = foe(sea, -14, 0);
        BrassBlaze blaze = blaze(sea, Metal.BRASS, 4, 0);
        List<Husk> husks = new ArrayList<>();
        for (int i = 0; i < 8; i++) husks.add(still(sea, EntityType.HUSK, 6 + i % 2 * 3, i * 2 - 8));
        int[] since = {-1};
        Husk[] kept = {null};
        sea.run(580, tick -> {
            blaze.setTarget(golem);
            for (Husk husk : husks) {
                husk.setTarget(golem);
                husk.removeEffect(MobEffects.POISON);
            }
            List<Husk> safe = husks.stream().filter(husk -> GuardNote.of(husk) != null).toList();
            helper.assertTrue(safe.size() <= 6, safe.size() + " notes");
            if (since[0] < 0) {
                if (safe.size() == 6 && blaze.moves().idle()) {
                    since[0] = tick;
                    kept[0] = safe.get(0);
                }
                helper.assertTrue(tick < 300, "only " + safe.size() + " notes");
                return false;
            }
            Husk husk = kept[0];
            switch (tick - since[0]) {
                case 1 -> {
                    float before = husk.getHealth();
                    husk.hurt(husk.damageSources().fall(), 3);
                    helper.assertTrue(husk.getHealth() < before && GuardNote.of(husk) != null, "a fall used up the note");
                }
                case 30 -> {
                    float before = husk.getHealth();
                    helper.assertTrue(!husk.hurt(golem.damageSources().mobAttack(golem), 500) && husk.getHealth() == before && husk.isAlive(), "the hit came through");
                    helper.assertTrue(husk.getDeltaMovement().horizontalDistance() < 0.01, "pushed away by a hit that it ignores");
                    helper.assertTrue(GuardNote.of(husk) == null, "the note is still there");
                }
                case 31 -> {
                    float before = husk.getHealth();
                    husk.hurt(golem.damageSources().mobAttack(golem), 3);
                    helper.assertTrue(husk.getHealth() < before, "takes nothing from the second hit either");
                }
                case 60 -> {
                    Husk last = safe.get(safe.size() - 1);
                    long left = GuardNote.of(last).until() - sea.level.getGameTime();
                    helper.assertTrue(left > 1000 && left < 1200, left + " ticks left");
                    last.setData(Content.GUARD_NOTE, new GuardNote(sea.level.getGameTime() + 5 - GuardNote.LASTS, sea.level.getGameTime() + 5, 1));
                    kept[0] = last;
                }
                case 80 -> {
                    helper.assertTrue(GuardNote.of(husk) == null, "the note stays for good");
                    return true;
                }
                default -> {
                }
            }
            return false;
        });
    }

    /** For up to eight seconds nobody can stand it, and as soon as it stops, or they get behind a wall, they are fine again. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void thrums(GameTestHelper helper) {
        Sea sea = new Sea(helper, 6);
        sea.yard(SIZE, 60, 60, 0, 0);
        BrassBlaze blaze = blaze(sea, Metal.BRASS, 8, 0);
        ServerPlayer player = sea.player(0, YARD, 0), other = sea.player(0, YARD, 4);
        blaze.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(100);
        int[] began = {-1, -1}, held = {0};
        float[] health = {100, 0};
        boolean[] walled = {false};
        sea.run(880, tick -> {
            blaze.setTarget(player);
            // They eat well, and heal in between.
            health[1] += Math.max(0, health[0] - player.getHealth());
            health[0] = player.getHealth();
            boolean hums = blaze.moves().is(Move.THRUM) && blaze.moves().phase() == 1;
            helper.assertTrue(other.getActiveEffects().isEmpty(), "somebody else suffers too");
            boolean suffers = has(player, MobEffects.MOVEMENT_SLOWDOWN, 3) && has(player, MobEffects.BLINDNESS, 0) && has(player, MobEffects.WITHER, 0);
            if (!walled[0]) {
                if (hums) {
                    if (began[0] < 0) began[0] = tick;
                    helper.assertTrue(blaze.victim() == player, "hums at " + blaze.victim());
                    if (blaze.moves().ticks() > 2) helper.assertTrue(suffers, "it does nothing after " + blaze.moves().ticks() + ": " + player.getActiveEffects());
                    held[0]++;
                    return false;
                }
                if (began[0] < 0) {
                    helper.assertTrue(tick < 200, "does not hum");
                    return false;
                }
                helper.assertTrue(player.getActiveEffects().isEmpty(), "not over: " + player.getActiveEffects());
                float lost = health[1];
                DevTest.LOG.info("Hummed for {} ticks, which cost {} health", held[0], lost);
                helper.assertTrue(held[0] >= 155 && held[0] <= 163, held[0] + " ticks");
                helper.assertTrue(lost >= 3 && lost <= 5, "lost " + lost);
                walled[0] = true;
                return false;
            }
            // The second time there is a wall in between.
            if (began[1] < 0) {
                if (hums && blaze.moves().ticks() == 30) {
                    began[1] = tick;
                    for (int y = 0; y < 5; y++) for (int z = -6; z <= 6; z++) sea.level.setBlock(BlockPos.containing(sea.origin.add(4, YARD + y, z)), Blocks.STONE.defaultBlockState(), 2);
                }
                return false;
            }
            if (tick < began[1] + 25) return false;
            helper.assertTrue(!hums && player.getActiveEffects().isEmpty(), "goes on behind the wall: " + player.getActiveEffects());
            return true;
        });
    }

    /** Whether it hums already or only winds up for it, a hit is the end of that. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void hitStopsHum(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        sea.yard(SIZE, 60, 60, 0, 0);
        BrassBlaze blaze = blaze(sea, Metal.BRASS, 8, 0);
        ServerPlayer player = sea.player(0, YARD, 0);
        blaze.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(100);
        int[] hit = {-1, -1};
        sea.run(480, tick -> {
            blaze.setTarget(player);
            int part = hit[0] < 0 ? 0 : 1;
            if (hit[part] < 0) {
                boolean due = blaze.moves().is(Move.THRUM) && blaze.moves().phase() == 1 - part && blaze.moves().ticks() == (part == 0 ? 40 : 8);
                if (!due) return false;
                // Its own fire does not count, somebody does.
                blaze.hurt(sea.level.damageSources().magic(), 0.5F);
                helper.assertTrue(blaze.moves().is(Move.THRUM) && blaze.moves().phase() == 1 - part, "minds poison");
                blaze.invulnerableTime = 0;
                sea.hit(player, blaze);
                helper.assertTrue(blaze.moves().phase() == 2 && blaze.victim() == null || !blaze.moves().is(Move.THRUM), "goes on in phase " + blaze.moves().phase());
                hit[part] = tick;
                return false;
            }
            if (tick < hit[part] + 4) return false;
            helper.assertTrue(player.getActiveEffects().isEmpty(), "still suffers: " + player.getActiveEffects());
            helper.assertTrue(!blaze.moves().is(Move.THRUM) || blaze.moves().phase() == 2, "began again at once");
            return part == 1 && tick > hit[1] + 6;
        });
    }

    // Music

    /** Finds the beat of something that clicks in between other noises, and sings it without going silent or getting out of hand. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void hearsTheBeat(GameTestHelper helper) {
        float rate = 44100;
        for (double tempo : new double[]{84, 112, 150}) {
            double period = 60 / tempo;
            float[] music = new float[(int) (rate * 30)];
            for (int i = 0; i < music.length; i++) {
                double time = i / rate, since = (time - 0.2) % period, half = (time - 0.2) % (period / 2);
                music[i] = (float) (0.1 * Math.sin(time * 440 * Math.PI * 2) + (since > 0 ? 0.6 * Math.exp(-since * 30) * Math.sin(since * 90 * Math.PI * 2) : 0) + (half > 0 ? 0.08 * Math.exp(-half * 60) * Math.sin(half * 5000 * Math.PI * 2) : 0));
            }
            Rhythm rhythm = Rhythm.of(music, rate);
            double[] beats = rhythm.beats();
            double measured = (beats[beats.length - 3] - beats[2]) / (beats.length - 5), off = 0;
            for (double beat : beats) {
                double late = ((beat - 0.2) % period + period) % period;
                off = Math.max(off, Math.min(late, period - late));
            }
            DevTest.LOG.info("{} beats per minute sound like {}, at most {} ms off", tempo, String.format("%.1f", 60 / measured), Math.round(off * 1000));
            helper.assertTrue(Math.abs(measured - period) < 0.01, "every " + measured + " s instead of " + period);
            helper.assertTrue(off < 0.06, off + " s off");
            helper.assertTrue(Math.abs(rhythm.length() - 30) < 0.01 && rhythm.beat(15.1) > rhythm.beat(15), "gets the time wrong");
            float[] sung = music.clone();
            new MetalVoice(rate, 1).sing(sung, 0, sung.length);
            double before = 0, after = 0, most = 0;
            for (int i = 0; i < sung.length; i++) {
                before += music[i] * music[i];
                after += sung[i] * sung[i];
                most = Math.max(most, Math.abs(sung[i]));
            }
            helper.assertTrue(most <= 1 && after > before * 0.3 && after < before * 4, "sings from " + before + " to " + after + ", at most " + most);
        }
        helper.succeed();
    }
}
