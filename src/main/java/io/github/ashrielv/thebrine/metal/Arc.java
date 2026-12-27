package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.FriendlyByteBuf;
import io.github.ashrielv.thebrine.data.CodecParticle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A stroke of electrum lightning, as a particle. It runs from where it is to somewhere else, stays for a moment, and drains away after itself.
 *
 * @param way   where it ends, seen from where it starts
 * @param grow  ticks until it gets there
 * @param stay  ticks for which there is all of it
 * @param drain ticks until the last of it is gone
 */
public record Arc(Vector3f way, int grow, int stay, int drain) implements ParticleOptions {
    /** Ticks until somebody who leaves with one is gone, and until they are all there at the other end. */
    public static final int VANISH = 5, APPEAR = 9;
    private static final double SEEN_FROM = 96;

    /** On clients: whether somebody is suddenly far from where they were. Then they are put there at once, without a way in between. */
    static boolean jumps(Entity mob, double x, double y, double z) {
        if (mob.distanceToSqr(x, y, z) < 3 * 3) return false;
        mob.setPos(x, y, z);
        mob.setOldPosAndRot();
        return true;
    }

    /** Shows it to everyone around, whatever their settings say about particles: this is not just for show. */
    static void strike(ServerLevel level, Vec3 from, Vec3 to, int grow, int stay, int drain) {
        Arc arc = new Arc(to.subtract(from).toVector3f(), grow, stay, drain);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(from) < SEEN_FROM * SEEN_FROM) level.sendParticles(player, arc, true, from.x, from.y, from.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public ParticleType<?> getType() {
        return Content.ARC.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeVector3f(this.way);
        buffer.writeVarInt(this.grow).writeVarInt(this.stay).writeVarInt(this.drain);
    }

    @Override
    public String writeToString() {
        return CodecParticle.write(this);
    }

    public static final class Type extends CodecParticle<Arc> {
        public Type() {
            super(true, type -> RecordCodecBuilder.create(fields -> fields.group(
                ExtraCodecs.VECTOR3F.fieldOf("way").forGetter(Arc::way),
                Codec.INT.optionalFieldOf("grow", 3).forGetter(Arc::grow),
                Codec.INT.optionalFieldOf("stay", 2).forGetter(Arc::stay),
                Codec.INT.optionalFieldOf("drain", 5).forGetter(Arc::drain)
        ).apply(fields, Arc::new)),
                    (type, buffer) -> new Arc(buffer.readVector3f(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));
        }
    }
}
