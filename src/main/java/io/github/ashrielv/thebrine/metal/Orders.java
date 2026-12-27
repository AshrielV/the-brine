package io.github.ashrielv.thebrine.metal;

import net.minecraftforge.eventbus.api.EventPriority;
import io.github.ashrielv.thebrine.data.Blows;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;

/**
 * On a mob that a bronze blaze commands. A flame burns above its head, and it cannot be hurt by others with such a flame.
 *
 * @param commander the number of the blaze
 * @param flash     when the flame last turned white because it kept somebody safe
 */
public record Orders(int commander, long flash) {
    public static final Codec<Orders> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.INT.fieldOf("commander").forGetter(Orders::commander), Codec.LONG.fieldOf("flash").forGetter(Orders::flash)).apply(fields, Orders::new));
    /** Ticks for which the flame stays white, and in which nothing is heard again. */
    public static final int FLASH = 9;
    private static final int QUIET = 4;

    @Nullable
    public static Orders of(Entity entity) {
        return Content.ORDERS.peek(entity);
    }

    static void give(Mob mob, BronzeBlaze commander) {
        Orders old = of(mob);
        if (old == null || old.commander != commander.getId()) Content.ORDERS.set(mob, new Orders(commander.getId(), -100));
    }

    /** Whether the two of them must not hurt each other. */
    private static boolean areTogether(Entity one, Entity other) {
        return one != other && isIncluded(one) && isIncluded(other) && (Bond.of(one) == null ? Bond.of(other) == null : Bond.befriends(one, other));
    }

    private static boolean isIncluded(Entity entity) {
        return of(entity) != null || entity instanceof BronzeBlaze blaze && blaze.isCommanding();
    }

    /** Makes it go for somebody, whatever it had in mind. */
    static void direct(Mob mob, LivingEntity target) {
        if (mob == target || !mob.canAttack(target) || Bond.protects(mob, target)) return;
        if (mob.getTarget() != target) mob.setTarget(target);
        Brain<?> brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
    }

    private static void ward(ServerLevel level, LivingEntity victim) {
        long now = level.getGameTime();
        Orders orders = of(victim);
        if (orders != null && now - orders.flash < QUIET) return;
        if (orders != null) Content.ORDERS.set(victim, new Orders(orders.commander, now));
        level.playSound(null, victim, Content.BRONZE_WARD.get(), victim.getSoundSource(), 1, 0.95F + level.random.nextFloat() * 0.1F);
        level.sendParticles(Glint.glow(0xFFFFFF, 0xFFFFFF, 1.1F), victim.getX(), victim.getY() + victim.getBbHeight() + 0.4, victim.getZ(), 5, 0.1, 0.1, 0.1, 0.06);
    }

    public static void listen(IEventBus bus) {
        Blows.before(bus, EventPriority.NORMAL, (event, amount) -> {
            Entity attacker = event.getSource().getEntity();
            if (attacker == null || !(event.getEntity().level() instanceof ServerLevel level) || !areTogether(attacker, event.getEntity())) return;
            event.setCanceled(true);
            if (amount > 0 && event.getEntity().isAlive()) ward(level, event.getEntity());
        });
        bus.addListener((LivingChangeTargetEvent event) -> {
            LivingEntity target = event.getNewTarget();
            if (target != null && (areTogether(event.getEntity(), target) || Fear.isAfraid(event.getEntity()))) event.setCanceled(true);
        });
        // Without the one who gave them there are no orders.
        bus.addListener((LivingEvent.LivingTickEvent event) -> {
            if (event.getEntity().tickCount % 20 != 0 || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
            Orders orders = of(mob);
            if (orders == null || mob.level().getEntity(orders.commander) instanceof BronzeBlaze blaze && blaze.isAlive()) return;
            Content.ORDERS.remove(mob);
            if (Raised.is(mob)) Raised.crumble(mob);
        });
    }
}
