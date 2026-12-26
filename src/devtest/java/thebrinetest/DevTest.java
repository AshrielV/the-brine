package thebrinetest;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Map;

@Mod("the_brine_devtest")
public final class DevTest {
    static final Logger LOG = LoggerFactory.getLogger("the_brine_devtest");

    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, "the_brine_devtest");
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, "the_brine_devtest");
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("the_brine_devtest");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("the_brine_devtest");
    // Copper as another mod than Embers would have it. The only thing about it that anybody could know it by is its tag.
    private static final DeferredHolder<FluidType, FluidType> COPPER_TYPE = FLUID_TYPES.register("hot_stuff", () -> new FluidType(FluidType.Properties.create().temperature(1300)));
    static final DeferredHolder<Fluid, FlowingFluid> COPPER = FLUIDS.register("hot_stuff", () -> new BaseFlowingFluid.Source(properties()));
    private static final DeferredHolder<Fluid, FlowingFluid> COPPER_FLOWING = FLUIDS.register("flowing_hot_stuff", () -> new BaseFlowingFluid.Flowing(properties()));
    static final DeferredBlock<LiquidBlock> COPPER_BLOCK = BLOCKS.register("hot_stuff", () -> new LiquidBlock(COPPER.get(), BlockBehaviour.Properties.of().replaceable().noCollission().noLootTable().liquid()));
    static final DeferredItem<BucketItem> COPPER_BUCKET = ITEMS.register("hot_stuff_bucket", () -> new BucketItem(COPPER.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(COPPER_TYPE, COPPER, COPPER_FLOWING).block(COPPER_BLOCK).bucket(COPPER_BUCKET);
    }

    public DevTest(IEventBus modBus) {
        // A fluid that only exists in buckets.
        NeoForgeMod.enableMilkFluid();
        // It has no pictures.
        if (FMLEnvironment.dist.isDedicatedServer()) {
            FLUID_TYPES.register(modBus);
            FLUIDS.register(modBus);
            BLOCKS.register(modBus);
            ITEMS.register(modBus);
        }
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
