package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;

/** How tough and how fast each of them is. A normal Flicker has 14 health and a normal blaze 20. */
public final class Strength {
    private Strength() {
    }

    public static AttributeSupplier.Builder ofFlicker(Metal metal) {
        AttributeSupplier.Builder flicker = Flicker.createAttributes();
        return switch (metal) {
            case LEAD -> flicker.add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
            case PLATINUM -> flicker.add(Attributes.FOLLOW_RANGE, 34);
            case GOLD -> flicker.add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.31);
            case IRON -> flicker.add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 2);
            case DAWNSTONE -> flicker.add(Attributes.MAX_HEALTH, 22).add(Attributes.FOLLOW_RANGE, 24);
            case SILVER -> flicker.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 26);
            case COPPER -> flicker.add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 2);
            case TIN -> flicker.add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ATTACK_DAMAGE, 2);
            case ZINC -> flicker.add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.27);
            case ALUMINUM -> flicker.add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24);
            case ELECTRUM -> flicker.add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 24);
            case NICKEL -> flicker.add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 30);
            case BRONZE -> flicker.add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.KNOCKBACK_RESISTANCE, 0.4).add(Attributes.FOLLOW_RANGE, 24);
            case BRASS -> flicker.add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 26);
            case CONSTANTAN -> flicker.add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 24);
            case INVAR -> flicker.add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.FOLLOW_RANGE, 24);
            case MITHRIL -> flicker.add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24);
            case URANIUM -> flicker.add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.19).add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.FOLLOW_RANGE, 20);
        };
    }

    public static AttributeSupplier.Builder ofBlaze(Metal metal) {
        AttributeSupplier.Builder blaze = Blaze.createAttributes().add(Attributes.FOLLOW_RANGE, 32);
        return switch (metal) {
            case LEAD -> blaze.add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
            case PLATINUM -> blaze.add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.22);
            case GOLD -> blaze.add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.34);
            case IRON -> blaze.add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.23);
            case DAWNSTONE -> blaze.add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.24);
            case SILVER -> blaze.add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.28);
            case COPPER -> blaze.add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 2);
            case TIN -> blaze.add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ATTACK_DAMAGE, 3);
            case ZINC -> blaze.add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 5);
            case ALUMINUM -> blaze.add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.ATTACK_DAMAGE, 7);
            case ELECTRUM -> blaze.add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.27);
            case NICKEL -> blaze.add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ATTACK_DAMAGE, 3);
            case BRONZE -> blaze.add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.25);
            case BRASS -> blaze.add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.27);
            case CONSTANTAN -> blaze.add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.26);
            case INVAR -> blaze.add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.26);
            case MITHRIL -> blaze.add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 9);
            case URANIUM -> blaze.add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 20);
        };
    }
}
