package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.sounds.SoundEvent;

import java.util.List;
import java.util.function.Supplier;

/** When and how it sounds as somebody puts their power into a sign. How it looks is up to the client. */
public final class Attune {
    /** Ticks until it leaves them, until the sign begins to glow, and until they are done. */
    public static final int ACT = 24, LIT = 28, END = 44;

    record Note(int at, Supplier<SoundEvent> sound, float volume, float pitch) {
    }

    private Attune() {
    }

    private static Note note(int at, Supplier<SoundEvent> sound, float pitch) {
        return new Note(at, sound, 0.6F, pitch);
    }

    static List<Note> of(Metal metal) {
        return switch (metal) {
            case LEAD -> List.of(note(3, Content.LEAD_RAISE, 1.1F), note(ACT, Content.LEAD_IMPACT, 1.2F));
            case PLATINUM -> List.of(note(8, Content.PLATINUM_SHINE, 1.2F), note(ACT, Content.PLATINUM_FLASH, 1.3F));
            case GOLD -> List.of(note(4, Content.GOLD_GATHER, 1.1F), note(ACT, Content.GOLD_SEND, 1.1F));
            case IRON -> List.of(note(3, Content.IRON_INHALE, 1.1F), note(12, Content.IRON_FAN, 0.9F), note(ACT, Content.IRON_FAN, 1.1F));
            case DAWNSTONE -> List.of(note(6, Content.DAWNSTONE_CHARGE, 1.2F), note(ACT, Content.FLICKER_SHOOT, 1.3F));
            case SILVER -> List.of(note(4, Content.SILVER_FORM, 1.1F), note(ACT, Content.SILVER_HIT, 1.1F));
            case COPPER -> List.of(note(8, Content.COPPER_COCK, 1.1F), note(ACT, Content.COPPER_BONK, 1.1F));
            case TIN -> List.of(note(8, Content.TIN_LAND, 1.1F), note(14, Content.TIN_LAND, 0.95F), note(ACT, Content.TIN_REJOIN, 1), note(32, Content.TIN_REJOIN, 1.15F));
            case ZINC -> List.of(note(4, Content.ZINC_SNORT, 1.1F), note(12, Content.BRONZE_STRIKE, 1.5F), note(18, Content.BRONZE_STRIKE, 1.6F), note(ACT, Content.BRONZE_STRIKE, 1.4F));
            case ALUMINUM -> List.of(note(3, Content.ALUMINUM_DANCE, 1), note(ACT, Content.ALUMINUM_JAB, 1.1F));
            case ELECTRUM -> List.of(note(4, Content.ELECTRUM_CHARGE, 1.1F), note(ACT, Content.ELECTRUM_ZAP, 1.2F));
            case NICKEL -> List.of(note(5, Content.NICKEL_CHARGE, 1.1F), note(ACT, Content.NICKEL_CLANG, 1.2F));
            case BRONZE -> List.of(note(8, Content.BRONZE_CLANG, 1.15F), note(16, Content.BRONZE_CLANG, 1.2F), note(ACT, Content.BRONZE_CLANG, 1.05F));
            case BRASS -> List.of(note(6, Content.BRASS_FLUTE, 0.8F), note(12, Content.BRASS_FLUTE, 1), note(18, Content.BRASS_FLUTE, 1.2F), note(ACT, Content.BRASS_FLUTE, 1.6F));
            case CONSTANTAN -> List.of(note(6, Content.CONSTANTAN_SQUEEZE, 1.1F), note(ACT, Content.CONSTANTAN_RAISE, 1.2F));
            case INVAR -> List.of(note(12, Content.INVAR_SPARK, 1.1F), note(ACT, Content.INVAR_SPARK, 1));
            case MITHRIL -> List.of(note(3, Content.MITHRIL_RESTORED, 1.1F), note(ACT, Content.MITHRIL_FLICK, 1));
            case URANIUM -> List.of(note(8, Content.URANIUM_TAP, 0.9F), note(16, Content.URANIUM_TAP, 1), note(ACT, Content.URANIUM_TAP, 1.15F));
        };
    }
}
