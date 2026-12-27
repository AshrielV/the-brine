package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Blows;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Whose side a wandering Brine is on. It joins a player it sees fighting guardians, and goes after the guardians that
 * player has hit and no others. That lasts until the player leaves the ocean monument, or hits the Brine twice in a row.
 */
public final class Allegiance {
    /** How far away a Brine notices a fight with a guardian. */
    private static final double SIGHT = 32;
    /** How far from the player it goes to fight. */
    private static final double LEASH = 32;
    /** Room around a monument that still counts as being there, and for how long a player can step out of it. */
    private static final int MONUMENT_MARGIN = 12, PATIENCE = 100;
    private static final int CHECK_INTERVAL = 10;

    private final Brine brine;
    @Nullable
    private UUID aided;
    /** The guardians the player has hit, latest last. */
    private final Set<UUID> quarry = new LinkedHashSet<>();
    private boolean forgaveHit;
    private int ticksAway;
    @Nullable
    private BoundingBox monument;

    Allegiance(Brine brine) {
        this.brine = brine;
    }

    public static void listen(IEventBus bus) {
        Blows.after(Allegiance::onDamage);
        bus.addListener(EventPriority.LOWEST, Allegiance::onDeath);
    }

    private static void onDamage(Blows.Dealt blow) {
        if (!(blow.victim() instanceof Guardian guardian) || !(guardian.level() instanceof ServerLevel level)) return;
        if (!(blow.source().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        for (Brine brine : level.getEntitiesOfClass(Brine.class, guardian.getBoundingBox().inflate(SIGHT * 2))) {
            brine.allegiance().witness(player, guardian);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ElderGuardian elder) || !(elder.level() instanceof ServerLevel level)) return;
        Entity killer = event.getSource().getEntity();
        // The same rule that decides who gets the experience: a player who hit it in the last five seconds.
        LivingEntity credited = elder.getKillCredit();
        for (Brine brine : level.getEntitiesOfClass(Brine.class, elder.getBoundingBox().inflate(SIGHT * 2))) {
            Player friend = brine.allegiance().player();
            if (friend != null && (friend == killer || friend == credited || brine == killer)) {
                brine.allegiance().end();
                brine.collapse();
            }
        }
    }

    public boolean isAiding() {
        return this.aided != null;
    }

    /** The player it is helping, if they are around. */
    @Nullable
    public Player player() {
        return this.aided == null ? null : this.brine.level().getPlayerByUUID(this.aided);
    }

    public boolean hunts(Guardian guardian) {
        return this.quarry.contains(guardian.getUUID());
    }

    private void witness(ServerPlayer player, Guardian guardian) {
        if (this.aided == null) {
            if (this.brine.isGuarding() || this.brine.isCollapsing() || this.brine.isNoAi() || !this.brine.isAlive()) return;
            if (this.brine.getTarget() instanceof Player) return;
            if (!this.sees(player) && !this.sees(guardian)) return;
            this.aided = player.getUUID();
        }
        if (!player.getUUID().equals(this.aided)) return;
        this.forgaveHit = false;
        this.ticksAway = 0;
        this.quarry.remove(guardian.getUUID());
        this.quarry.add(guardian.getUUID());
        LivingEntity target = this.brine.getTarget();
        if (guardian.isAlive() && (target == null || target instanceof Guardian)) this.brine.setTarget(guardian);
    }

    private boolean sees(LivingEntity entity) {
        return this.brine.distanceToSqr(entity) < SIGHT * SIGHT && this.brine.hasLineOfSight(entity);
    }

    /** Called when something hurts the Brine. One stray hit from the player it helps is fine, until they hit a guardian again. */
    boolean forgives(LivingEntity attacker) {
        if (this.aided == null || !attacker.getUUID().equals(this.aided)) return false;
        if (!this.forgaveHit) {
            this.forgaveHit = true;
            return true;
        }
        this.end();
        return false;
    }

    void end() {
        this.aided = null;
        this.quarry.clear();
        this.forgaveHit = false;
        this.ticksAway = 0;
        this.monument = null;
        if (this.brine.getTarget() instanceof Guardian) this.brine.setTarget(null);
    }

    void tick() {
        if (this.aided == null || this.brine.tickCount % CHECK_INTERVAL != 0) return;
        Player player = this.player();
        if (player == null || !player.isAlive() || player.isSpectator()) {
            this.end();
            return;
        }
        this.ticksAway = this.isAtMonument(player) ? 0 : this.ticksAway + CHECK_INTERVAL;
        if (this.ticksAway > PATIENCE) {
            this.end();
            return;
        }
        if (this.brine.getTarget() instanceof Guardian guardian && guardian.distanceToSqr(player) > LEASH * LEASH) this.brine.setTarget(null);
        if (this.brine.getTarget() == null) this.brine.setTarget(this.nextQuarry(player));
    }

    @Nullable
    private Guardian nextQuarry(Player player) {
        Guardian next = null;
        for (Iterator<UUID> ids = this.quarry.iterator(); ids.hasNext(); ) {
            if (!(((ServerLevel) this.brine.level()).getEntity(ids.next()) instanceof Guardian guardian) || !guardian.isAlive()) ids.remove();
            else if (guardian.distanceToSqr(player) < LEASH * LEASH) next = guardian;
        }
        return next;
    }

    private boolean isAtMonument(Player player) {
        if (this.monument == null || !this.monument.isInside(player.blockPosition())) this.monument = findMonument(player);
        return this.monument != null;
    }

    @Nullable
    private static BoundingBox findMonument(Player player) {
        ServerLevel level = (ServerLevel) player.level();
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkPos center = player.chunkPosition();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(center.x + x, center.z + z),
                        structure -> structures.wrapAsHolder(structure).is(Content.OCEAN_MONUMENTS))) {
                    BoundingBox box = start.getBoundingBox().inflatedBy(MONUMENT_MARGIN);
                    if (box.isInside(player.blockPosition())) return box;
                }
            }
        }
        return null;
    }
}
