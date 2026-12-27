package io.github.ashrielv.thebrine.compat;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/** The bomb and the sirens of Alex's Caves. It has no API for either, so this asks for the methods by their names, and does without them if they are not there any more. */
public final class AlexsCaves {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean LOADED = ModList.get().isLoaded("alexscaves");
    private static final ResourceKey<PoiType> SIRENS = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, id("nuclear_siren"));
    /** How far away a nucleeper can be heard. */
    private static final int EARSHOT = 256;

    private AlexsCaves() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("alexscaves", path);
    }

    /**
     * Sets off what a nucleeper leaves behind.
     *
     * @param griefing whether it may destroy blocks
     * @return false if there is no such thing
     */
    public static boolean explode(ServerLevel level, Vec3 at, boolean griefing) {
        if (!LOADED) return false;
        Entity blast = BuiltInRegistries.ENTITY_TYPE.getOptional(id("nuclear_explosion")).<Entity>map(type -> type.create(level)).orElse(null);
        if (blast == null) return false;
        if (!call(blast, "setSize", float.class, 1F) || !griefing && !call(blast, "setNoGriefing", boolean.class, true)) return false;
        blast.setPos(at);
        return level.addFreshEntity(blast);
    }

    /** All sirens around it howl until it is gone. To be called now and then. */
    public static void alarm(ServerLevel level, Entity bomb) {
        if (!LOADED) return;
        level.getPoiManager().findAll(type -> type.is(SIRENS), pos -> true, bomb.blockPosition(), EARSHOT, PoiManager.Occupancy.ANY).toList().forEach(pos -> alarm(level, pos, bomb));
    }

    private static void alarm(ServerLevel level, BlockPos pos, Entity bomb) {
        BlockEntity siren = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        if (siren != null) call(siren, "setNearestNuclearBomb", Entity.class, bomb);
    }

    private static boolean call(Object on, String name, Class<?> type, @Nullable Object value) {
        try {
            Method method = on.getClass().getMethod(name, type);
            method.invoke(on, value);
            return true;
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("Alex's Caves has no {} any more", name, e);
            return false;
        }
    }
}
