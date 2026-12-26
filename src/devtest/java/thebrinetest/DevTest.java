package thebrinetest;

import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Map;

@Mod("the_brine_devtest")
public final class DevTest {
    static final Logger LOG = LoggerFactory.getLogger("the_brine_devtest");

    public DevTest() {
        // Nobody needs the world of a test again, and writing it down takes longer than the tests.
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            if (event.getServer() instanceof GameTestServer server) server.getAllLevels().forEach(DevTest::forget);
        });
    }

    private static void forget(ServerLevel level) {
        try {
            Field chunks = ChunkMap.class.getDeclaredField("visibleChunkMap");
            chunks.setAccessible(true);
            int count = 0;
            for (Object holder : ((Map<?, ?>) chunks.get(level.getChunkSource().chunkMap)).values()) {
                ChunkAccess chunk = ((ChunkHolder) holder).getLatestChunk();
                if (chunk == null || !chunk.isUnsaved()) continue;
                chunk.setUnsaved(false);
                count++;
            }
            if (count > 0) LOG.info("does not save {} chunks", count);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
