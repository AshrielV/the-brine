package thebrinetest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/** What breaks blocks in Alex's Caves, without having to wait for somebody to do it. */
final class Caves {
    private Caves() {
    }

    /** One tick of the beam of a Tremorzilla, where it hits something. */
    static void beam(ServerLevel level, Vec3 at) {
        try {
            Entity giant = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("alexscaves:tremorzilla")).create(level);
            giant.setPos(at);
            giant.getClass().getMethod("breakBlocksAround", Vec3.class, float.class, boolean.class, boolean.class, float.class).invoke(giant, at, 4F, false, true, 0.08F);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** An Atlatitan puts its foot down. */
    static void stomp(ServerLevel level, BlockPos at) {
        try {
            Entity giant = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("alexscaves:atlatitan")).create(level);
            giant.setPos(Vec3.atBottomCenterOf(at));
            Method crush = Class.forName("com.github.alexmodguy.alexscaves.server.entity.living.SauropodBaseEntity").getDeclaredMethod("crushBlocksInRing", int.class, int.class, int.class, float.class);
            crush.setAccessible(true);
            crush.invoke(giant, 2, at.getX(), at.getZ(), 0F);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A Luxtructosaurus splits the ground. It does not do that everywhere. */
    static void split(ServerLevel level, BlockPos from, BlockPos to) {
        try {
            Entity giant = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("alexscaves:luxtructosaurus")).create(level);
            giant.setPos(Vec3.atBottomCenterOf(from));
            Method split = giant.getClass().getDeclaredMethod("placeFissureBlock", BlockPos.MutableBlockPos.class);
            split.setAccessible(true);
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) split.invoke(giant, pos.mutable());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void mine(ServerLevel level, Vec3 at) {
        try {
            Object mine = Class.forName("com.github.alexmodguy.alexscaves.server.entity.util.MineExplosion").getConstructor(Level.class, Entity.class, double.class, double.class, double.class, float.class, boolean.class, Explosion.BlockInteraction.class)
                    .newInstance(level, null, at.x, at.y, at.z, 4F, false, Explosion.BlockInteraction.DESTROY);
            mine.getClass().getMethod("explode").invoke(mine);
            mine.getClass().getMethod("finalizeExplosion", boolean.class).invoke(mine, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
