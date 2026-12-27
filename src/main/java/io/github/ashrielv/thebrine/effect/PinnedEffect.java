package io.github.ashrielv.thebrine.effect;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Nailed to a wall: cannot walk, jump or fall. Clients also ignore the movement keys, see TheBrineClient. */
public class PinnedEffect extends MobEffect {
    private static final String ID = Game.id("pinned").toString();

    public PinnedEffect() {
        super(MobEffectCategory.HARMFUL, 0x8A76A6);
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, ID, -1, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(ForgeMod.ENTITY_GRAVITY.get(), ID, -1, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LivingEvent.LivingJumpEvent event) -> {
            LivingEntity entity = event.getEntity();
            if (entity.hasEffect(Content.PINNED.get())) entity.setDeltaMovement(Vec3.ZERO);
        });
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
    }
}
