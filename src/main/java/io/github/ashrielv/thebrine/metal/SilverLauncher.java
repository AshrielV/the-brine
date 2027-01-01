package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;

/** Shoots a long spear of silver when there is a signal, and needs a while to grow the next one. While it is fueled and nobody lets it shoot, moonlight gathers in the chamber, and makes the spear stronger. */
public final class SilverLauncher extends PrismPower {
    private static final String LOADING = "Loading", WAITED = "Waited";
    /** Ticks until the next spear is ready, and between two steps in which it gets stronger. */
    public static final int RELOAD = 80, STEP = 40;
    /** Which part of their full health it takes away from somebody, and how much more with each step. */
    private static final float SHARE = 0.3F, MORE = 0.1F;
    private static final int STEPS = 2;
    /** The same for bosses. It is never less than this much damage, and nothing more than that without fuel. */
    private static final float BOSS_SHARE = 0.03F, LEAST = 10;
    public static final int BOSS_STEPS = 3;

    /** How long one can hear it grow, in ticks. It rings when it is done. */
    private static final int GROWS = 57, RINGS = 26;
    /** The same for the moonlight. */
    private static final int CHIMES = 60;

    private int loading = RELOAD, waited, shots;
    // Only on clients.
    private int sinceShot = 100, sinceFull, sinceLoaded, sinceStep = CHIMES, step;
    private boolean known;
    private float glow, glowO;

    public SilverLauncher(Pylon pylon) {
        super(pylon);
    }

    /** With fuel it is worth it to wait for all of the moonlight. */
    @Override
    public boolean isCharged(boolean boss) {
        return this.loading <= 0 && (!this.pylon().isFueled() || this.waited >= STEP * (boss ? BOSS_STEPS : STEPS));
    }

    @Override
    public double flight(double distance) {
        return distance / SilverSpear.SPEED;
    }

    @Override
    public int left() {
        return this.soon(this.loading);
    }

    @Override
    public int whole() {
        return this.soon(RELOAD);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.4);
        SilverBlaze self = this.self(level, SilverBlaze.class, mouth);
        if (self == null) return false;
        if (this.loading > 0) {
            this.loading = Math.max(this.loading - this.pace(), 0);
            if (this.loading > 0) return true;
            this.spread();
        }
        if (this.isSignaled()) {
            this.shoot(level, self, mouth, fueled);
            return true;
        }
        int before = this.waited;
        this.waited = fueled ? Math.min(this.waited + this.pace(), STEP * BOSS_STEPS) : 0;
        if (this.waited / STEP != before / STEP || this.waited == 0 && before > 0) {
            this.spread();
        }
        return true;
    }

    private void shoot(ServerLevel level, SilverBlaze self, Vec3 mouth, boolean fueled) {
        int steps = fueled ? this.waited / STEP : 0;
        level.addFreshEntity(new SilverSpear(self, mouth, this.aim(level), SHARE + MORE * Math.min(steps, STEPS), fueled ? BOSS_SHARE * (1 + steps) : 0, LEAST, this.might()));
        play(level, mouth, Content.SILVER_SHOOT.get(), 1.4F, 0.7F);
        play(level, mouth, SoundEvents.TRIDENT_THROW.value(), 1, 0.8F + steps * 0.1F);
        this.loading = RELOAD;
        this.waited = 0;
        this.shots++;
        this.spread();
    }

    /** The light goes out, but a spear that it has begun with stays there. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.waited > 0) this.spread();
        this.waited = 0;
        return super.pause(level, free);
    }

    /** One hears it grow, and then each time that it gets stronger. As soon as it is off all of that is over. */
    @Override
    protected List<Hum> hums(Level level, boolean fueled) {
        if (!this.pylon().ascent().isThere()) return List.of();
        List<Hum> hums = new ArrayList<>();
        Vec3 mouth = this.core(level, MUZZLE);
        float tempo = this.tempo(), since = this.loading > 0 ? GROWS / tempo - this.loading / (float) this.pace() : GROWS / tempo + this.sinceLoaded;
        if (since >= 0 && since < (GROWS + RINGS) / tempo) hums.add(new Hum(Content.PRISM_FROST.get(), 1, (int) since, tempo, mouth, mouth));
        if (this.step > 0 && this.sinceStep < CHIMES) hums.add(new Hum(SoundEvents.AMETHYST_BLOCK_RESONATE, 1, this.sinceStep, 0.7F + this.step * 0.2F, mouth, mouth));
        return hums;
    }

    // Looks

    /** From 0 to 1, how much of the next spear there is. */
    public float loaded(float partialTick) {
        return 1 - Mth.clamp(this.loading - partialTick, 0, RELOAD) / RELOAD;
    }

    /** From 0 to 1. */
    public float glow(float partialTick) {
        return Mth.lerp(partialTick, this.glowO, this.glow);
    }

    /** For how many ticks it cannot get any stronger, or less than 0 while it still does. */
    public float sinceFull(float partialTick) {
        return this.sinceFull == 0 ? -1 : this.sinceFull - 1 + partialTick;
    }

    /** For how many ticks the spear is ready, or less than 0 while there is none. */
    public float sinceLoaded(float partialTick) {
        return this.sinceLoaded == 0 ? -1 : this.sinceLoaded - 1 + partialTick;
    }

    public float sinceShot(float partialTick) {
        return this.sinceShot + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.loading);
        buffer.writeVarInt(this.waited);
        buffer.writeVarInt(this.shots);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.loading = buffer.readVarInt();
        this.waited = buffer.readVarInt();
        int shots = buffer.readVarInt();
        if (shots > this.shots && this.known) this.sinceShot = 0;
        this.shots = shots;
        this.known = true;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.sinceShot < 100) this.sinceShot++;
        this.glowO = this.glow;
        boolean there = this.pylon().ascent().isThere();
        if (there && this.loading > 0) this.loading = Math.max(this.loading - this.pace(), 0);
        else if (there && fueled && this.waited < STEP * BOSS_STEPS) this.waited = Math.min(this.waited + this.pace(), STEP * BOSS_STEPS);
        this.sinceStep = this.waited / STEP > this.step ? 0 : this.sinceStep + 1;
        this.step = this.waited / STEP;
        this.sinceLoaded = there && this.loading == 0 ? this.sinceLoaded + 1 : 0;
        this.sinceFull = there && fueled && this.loading == 0 && this.waited >= STEP * BOSS_STEPS ? this.sinceFull + 1 : 0;
        this.glow = Mth.approach(this.glow, there && fueled ? this.waited / (float) (STEP * BOSS_STEPS) : 0, this.waited == 0 ? 0.2F : 0.02F);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(LOADING, this.loading);
        tag.putInt(WAITED, this.waited);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.loading = tag.contains(LOADING) ? tag.getInt(LOADING) : RELOAD;
        this.waited = tag.getInt(WAITED);
    }
}
