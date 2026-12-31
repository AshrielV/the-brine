package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Which effects of somebody only last that long because a brass blaze in a prism keeps on playing. Once its fire goes out, or it is too far away, that time is gone again. */
public record Encore(List<Loan> loans) {
    public record Loan(Holder<MobEffect> effect, GlobalPos pylon) {
        static final Codec<Loan> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                MobEffect.CODEC.fieldOf("effect").forGetter(Loan::effect),
                GlobalPos.CODEC.fieldOf("pylon").forGetter(Loan::pylon)
        ).apply(fields, Loan::new));
    }

    public static final Codec<Encore> CODEC = Loan.CODEC.listOf().xmap(Encore::new, Encore::loans);
    /** Ticks between two looks at the pylon, and for how long nobody looks after somebody has come into the world, as the pylon may still be on its way there. */
    private static final int LOOK = 20, GRACE = 100;

    static void lend(LivingEntity one, Holder<MobEffect> effect, GlobalPos pylon) {
        Encore before = one.getExistingDataOrNull(Content.ENCORE);
        List<Loan> loans = new ArrayList<>(before == null ? List.of() : before.loans);
        loans.removeIf(loan -> loan.effect.equals(effect));
        loans.add(new Loan(effect, pylon));
        one.setData(Content.ENCORE, new Encore(List.copyOf(loans)));
    }

    public static void listen(IEventBus bus) {
        bus.addListener((EntityTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof LivingEntity one) || one.tickCount % LOOK != 0 || one.tickCount < GRACE || !(one.level() instanceof ServerLevel level)) return;
            Encore encore = one.getExistingDataOrNull(Content.ENCORE);
            if (encore == null) return;
            List<Loan> left = new ArrayList<>();
            for (Loan loan : encore.loans) {
                if (isPlaying(level, loan.pylon)) left.add(loan);
                else takeBack(one, loan.effect);
            }
            if (left.isEmpty()) one.removeData(Content.ENCORE);
            else if (left.size() < encore.loans.size()) one.setData(Content.ENCORE, new Encore(List.copyOf(left)));
        });
    }

    private static boolean isPlaying(ServerLevel here, GlobalPos place) {
        ServerLevel level = here.getServer().getLevel(place.dimension());
        Pylon pylon = level != null && level.isLoaded(place.pos()) ? Pylon.find(level, place.pos()) : null;
        return pylon != null && pylon.isFueled() && pylon.power() instanceof ChimeAura && pylon.ascent().isAway();
    }

    private static void takeBack(LivingEntity one, Holder<MobEffect> effect) {
        MobEffectInstance now = one.getEffect(effect);
        if (now == null || now.isInfiniteDuration()) return;
        int left = now.getDuration() - ChimeAura.LENT;
        // Whoever gets it anew instead would get golden hearts and the like once more.
        if (left > 0) one.forceAddEffect(new MobEffectInstance(effect, left, now.getAmplifier(), now.isAmbient(), now.isVisible(), now.showIcon()), null);
        else one.removeEffect(effect);
    }
}
