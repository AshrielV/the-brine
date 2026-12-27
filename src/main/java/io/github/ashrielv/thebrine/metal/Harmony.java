package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/** What the music of the brass ones does to others, and the notes that are still on their way to them. */
final class Harmony {
    /** How long what they get from it lasts for those of zinc, which carry it to others: a minute and a half. */
    static final int FOR_ZINC = 1800;
    /** True while an undead one is given what the game would keep from it. */
    private static boolean mending;

    private static final class Note {
        private final LivingEntity to;
        private final Consumer<LivingEntity> gift;
        private int ticks;

        private Note(LivingEntity to, int ticks, Consumer<LivingEntity> gift) {
            this.to = to;
            this.ticks = ticks;
            this.gift = gift;
        }
    }

    private final Mob player;
    private final List<Note> notes = new ArrayList<>();

    Harmony(Mob player) {
        this.player = player;
    }

    // Whom it plays for

    /** Its friends around it, without those that want nothing from anybody. Music goes through walls. */
    List<LivingEntity> friends(double range) {
        return this.player.level().getEntitiesOfClass(LivingEntity.class, this.player.getBoundingBox().inflate(range), other ->
                this.player.distanceTo(other) < range && Allies.isFriend(this.player, other) && !(other instanceof Mob mob && mob.isNoAi()) && !this.isStranger(other));
    }

    /** For a wild one: monsters that belong to somebody, and those that have not been provoked. */
    private boolean isStranger(LivingEntity other) {
        return Bond.of(this.player) == null && (Bond.of(other) != null || other instanceof NeutralMob && other instanceof Mob mob && mob.getTarget() == null);
    }

    // Notes on their way

    /** Sends a note to somebody, who gets something from it once it is there. */
    void send(ServerLevel level, Vec3 from, LivingEntity to, double pace, Consumer<LivingEntity> gift) {
        this.send(level, from, to, pace, false, gift);
    }

    /** @param copper whether it comes from somebody of copper that plays along */
    void send(ServerLevel level, Vec3 from, LivingEntity to, double pace, boolean copper, Consumer<LivingEntity> gift) {
        int ticks = Mth.clamp((int) (to.position().distanceTo(from) / pace), 7, 30);
        this.notes.add(new Note(to, ticks, gift));
        level.getServer().getPlayerList().broadcast(null, from.x, from.y, from.z, 64, level.dimension(),
                new ClientboundLevelParticlesPacket(new Tune(to.getId(), ticks, copper), true, from.x, from.y, from.z, 0, 0, 0, 0, 1));
    }

    /** The same without anything to see. */
    void whisper(LivingEntity to, int ticks, Consumer<LivingEntity> gift) {
        this.notes.add(new Note(to, ticks, gift));
    }

    boolean isAwaited(LivingEntity by) {
        return this.notes.stream().anyMatch(note -> note.to == by);
    }

    void tick() {
        for (Iterator<Note> all = this.notes.iterator(); all.hasNext(); ) {
            Note note = all.next();
            if (--note.ticks > 0) continue;
            all.remove();
            if (note.to.isAlive() && note.to.level() == this.player.level()) note.gift.accept(note.to);
        }
    }

    // What they do

    /** Regeneration, or the poison that does the same for the undead. */
    static Holder<MobEffect> cure(LivingEntity friend) {
        return friend.isInvertedHealAndHarm() ? MobEffects.POISON : MobEffects.REGENERATION;
    }

    static int time(LivingEntity friend, int ticks) {
        return friend instanceof MetalMob mob && mob.metal() == Metal.ZINC ? Math.max(ticks, FOR_ZINC) : ticks;
    }

    static void bless(LivingEntity friend, Holder<MobEffect> effect, int ticks, int amplifier, Entity from) {
        friend.addEffect(new MobEffectInstance(effect, time(friend, ticks), amplifier), from);
    }

    static void mend(LivingEntity friend, int ticks, int amplifier, Entity from) {
        force(friend, new MobEffectInstance(cure(friend), time(friend, ticks), amplifier), from);
    }

    /** Gives them an effect, even if the game thinks that the undead have no use for it. */
    static boolean force(LivingEntity friend, MobEffectInstance effect, @Nullable Entity from) {
        mending = friend.isInvertedHealAndHarm();
        try {
            return friend.addEffect(effect, from);
        } finally {
            mending = false;
        }
    }

    static void sparkle(ServerLevel level, LivingEntity at) {
        level.sendParticles(Glint.glow(Metal.BRASS, 0.8F), at.getX(), at.getY(0.6), at.getZ(), 8, at.getBbWidth() * 0.4, at.getBbHeight() * 0.25, at.getBbWidth() * 0.4, 0.03);
    }

    static void listen(IEventBus bus) {
        bus.addListener((MobEffectEvent.Applicable event) -> {
            if (mending && event.getEffectInstance() != null && event.getEffectInstance().is(MobEffects.POISON)) event.setResult(MobEffectEvent.Applicable.Result.APPLY);
        });
    }
}
