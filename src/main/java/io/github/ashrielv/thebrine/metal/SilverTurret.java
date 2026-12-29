package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Cloaks;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.phys.Vec3;

/** Shoots its spikes like an ordinary one its charges, a fan of three to five if it is fueled. Then it also hides the sub-level that it is on, until somebody comes or goes. */
public final class SilverTurret extends Volley {
    /** The middle of the fan, how far away from it the spikes are, and how far apart, in degrees. */
    private static final Vec3 MIDDLE = new Vec3(0.5, 1.2, 0.5);
    private static final double RADIUS = 0.56;
    private static final float SPACING = 27;
    /** For how many ticks everybody sees the sub-level after somebody has come or gone. */
    private static final int BROKEN = 40;

    private boolean never, cloaked;
    private List<UUID> ships = List.of();
    // Only on servers.
    private final Cloaks.Watch crew = new Cloaks.Watch();
    private int broken;
    // Only on clients: how much it is busy with hiding, from 0 to 1.
    private float hush, hushO;

    public SilverTurret(Pylon pylon) {
        super(pylon);
    }

    /** @param never whether it leaves everybody alone, and only hides */
    public void setNever(boolean never) {
        this.never = never;
    }

    // The cloak

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        boolean busy = this.never ? super.pause(level, true) : super.work(level, fueled);
        if (!fueled || !SubLevels.isOn(level, this.pos())) {
            this.reveal(level);
            return busy;
        }
        Vec3 crossed = this.crew.look(level, this.pos());
        if (this.broken > 0) this.broken--;
        if (crossed != null) {
            if (this.cloaked) level.sendParticles(Glint.glow(Metal.SILVER, 0.8F), crossed.x, crossed.y, crossed.z, 16, 0.3, 0.5, 0.3, 0.05);
            this.broken = BROKEN;
        }
        this.cloak(level, this.broken <= 0);
        return true;
    }

    private void cloak(ServerLevel level, boolean cloaked) {
        if (this.cloaked == cloaked && this.ships.equals(this.crew.ships())) return;
        if (this.cloaked != cloaked) play(level, this.outside(level, this.place(MIDDLE)), Content.SILVER_VEIL.get(), 1, cloaked ? 0.8F : 1.3F);
        this.cloaked = cloaked;
        this.ships = this.crew.ships();
        this.spread();
    }

    private void reveal(ServerLevel level) {
        this.crew.forget();
        this.broken = 0;
        if (this.cloaked) this.cloak(level, false);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.reveal(level);
        return super.pause(level, free);
    }

    public boolean isCloaked() {
        return this.cloaked;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        super.write(buffer);
        buffer.writeBoolean(this.cloaked);
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, this.cloaked ? this.ships : List.of());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        super.read(buffer);
        this.cloaked = buffer.readBoolean();
        this.ships = UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.cloaked) Cloaks.hide(this.ships);
        this.hushO = this.hush;
        this.hush = Mth.approach(this.hush, this.cloaked ? 1 : 0, 0.05F);
    }

    /** How much it is busy with hiding, from 0 to 1. */
    public float hush(float partialTick) {
        return Mth.lerp(partialTick, this.hushO, this.hush);
    }

    /** Whoever comes later has to know as well. After a restart it begins anew. */
    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveShown(tag, registries);
        if (this.cloaked) tag.put("Cloaked", UUIDUtil.CODEC.listOf().encodeStart(NbtOps.INSTANCE, this.ships).getOrThrow());
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.ships = UUIDUtil.CODEC.listOf().parse(NbtOps.INSTANCE, tag.getList("Cloaked", Tag.TAG_INT_ARRAY)).result().orElse(List.of());
        this.cloaked = !this.ships.isEmpty();
    }

    // The spikes

    @Override
    protected int load(ServerLevel level, boolean fueled) {
        return fueled ? 3 + level.random.nextInt(3) : 1;
    }

    @Override
    protected Vec3 middle() {
        return MIDDLE.add(0, RADIUS, 0);
    }

    /** A fan as seen from their target. The outer ones fly first, from side to side. */
    @Override
    public Vec3 spot(int spike, Vec3 aim) {
        Vec3 way = this.fan(spike, aim);
        return this.place(MIDDLE).add(way.scale(RADIUS));
    }

    /** Which way this one points in the fan. */
    public Vec3 fan(int spike, Vec3 aim) {
        Vec3 up = Vec3.atLowerCornerOf(this.mount().top().getNormal()), side = aim.cross(up);
        side = side.lengthSqr() < 0.01 ? this.mount().way(new Vec3(1, 0, 0)) : side.normalize();
        float angle = (SilverBlaze.order(spike, this.count()) - (this.count() - 1) / 2F) * SPACING * Mth.DEG_TO_RAD;
        return side.scale(Mth.sin(angle)).add(up.scale(Mth.cos(angle)));
    }

    @Override
    protected void appear(ServerLevel level, Vec3 at, int spike) {
        play(level, at, Content.SILVER_FORM.get(), 0.8F, 0.95F + spike * 0.1F);
    }

    @Override
    protected void launch(ServerLevel level, Blaze self, LivingEntity target, Vec3 from, int spike) {
        level.addFreshEntity(new SilverSpike(self, from, this.ahead(level, from, target, SilverSpike::flight).subtract(from), this.count() > 1 ? SilverBlaze.BOSS_DAMAGE : SilverFlicker.BOSS_DAMAGE));
        play(level, from, Content.SILVER_SHOOT.get(), 1.1F, 0.9F + spike * 0.06F);
    }

    @Override
    protected void sparkle(int spike) {
        this.puff(spike, Glint.glow(Metal.SILVER, 0.5F), 3, 0);
    }

    @Override
    protected void burst(int spike) {
        this.puff(spike, Glint.glow(Metal.SILVER, 0.6F), 8, 0.06);
    }

    @Override
    protected void vanish(int spike) {
        this.puff(spike, Glint.glow(Metal.SILVER, 0.5F), 4, 0);
    }
}
