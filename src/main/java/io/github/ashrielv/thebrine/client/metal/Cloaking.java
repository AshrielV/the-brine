package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.compat.Cloaks;
import io.github.ashrielv.thebrine.compat.SubLevels;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20C;

/**
 * Draws what a silver pylon hides. While it fades, more and more pixels of it are left out, which needs no blending. That comes from the Aero Cloaking Core, see licenses/aerocloakingcore.txt.
 * Its shaders are changed by Veil, which is a part of Sable, with the files in pinwheel/shader_injection.
 */
public final class Cloaking {
    private static final String UNIFORM = "TheBrineCloak";
    /** From here on it is not drawn at all. What cannot fade is gone from half of it on. */
    private static final float GONE = 0.99F, HALF = 0.5F;

    private record Place(int program, int uniform) {
    }

    private static final Map<ShaderInstance, Place> PLACES = new WeakHashMap<>();
    /** What is left out of everything that is drawn right now. */
    private static float strength;

    private Cloaking() {
    }

    public static void listen(IEventBus bus) {
        if (SubLevels.isLoaded()) bus.addListener((ClientTickEvent.Post event) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (!minecraft.isPaused()) Cloaks.tick(minecraft.level, minecraft.player);
        });
    }

    private static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    public static float of(UUID ship) {
        return Cloaks.isIdle() ? 0 : Cloaks.strength(ship, partialTick());
    }

    /** Whoever plays here always sees themselves. */
    public static float of(Entity entity) {
        return Cloaks.isIdle() || entity == Minecraft.getInstance().player ? 0 : Cloaks.strength(entity, partialTick());
    }

    /** Whether something that comes up here would give away what is hidden. */
    public static boolean hides(Vec3 at) {
        return !Cloaks.isIdle() && Minecraft.getInstance().level != null && isHalfGone(Cloaks.strength(Minecraft.getInstance().level, at, 1));
    }

    public static boolean isGone(float strength) {
        return strength >= GONE;
    }

    /** For what cannot fade. */
    public static boolean isHalfGone(float strength) {
        return strength >= HALF;
    }

    /** Where nobody will ever see it. */
    public static Matrix4f away() {
        return new Matrix4f().translation(0, -1000000, 0).scale(0);
    }

    /** Those that are drawn at all. */
    public static <T> Iterable<T> seen(Iterable<T> ships, Function<T, UUID> id, boolean fades) {
        if (Cloaks.isIdle()) return ships;
        return () -> java.util.stream.StreamSupport.stream(ships.spliterator(), false).filter(ship -> {
            float gone = of(id.apply(ship));
            return !(fades ? isGone(gone) : isHalfGone(gone));
        }).iterator();
    }

    /** Everything until {@link #end} fades that much. */
    public static void begin(float strength) {
        Cloaking.strength = strength;
    }

    public static void end() {
        strength = 0;
    }

    /** This shader is in use now. */
    public static void apply(ShaderInstance shader) {
        apply(shader, strength);
    }

    public static void apply(ShaderInstance shader, float strength) {
        Place place = PLACES.get(shader);
        if (place == null || place.program != shader.getId()) {
            place = new Place(shader.getId(), GL20C.glGetUniformLocation(shader.getId(), UNIFORM));
            PLACES.put(shader, place);
        }
        if (place.uniform >= 0) GL20C.glUniform1f(place.uniform, strength);
    }
}
