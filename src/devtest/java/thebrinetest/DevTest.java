package thebrinetest;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

@Mod("the_brine_devtest")
public final class DevTest {
    static final Logger LOG = LoggerFactory.getLogger("the_brine_devtest");

    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, "the_brine_devtest");
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, "the_brine_devtest");
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "the_brine_devtest");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "the_brine_devtest");
    // Copper as another mod than Embers would have it. The only thing about it that anybody could know it by is its tag.
    private static final RegistryObject<FluidType> COPPER_TYPE = FLUID_TYPES.register("hot_stuff", () -> new FluidType(FluidType.Properties.create().temperature(1300)));
    static final RegistryObject<FlowingFluid> COPPER = FLUIDS.register("hot_stuff", () -> new ForgeFlowingFluid.Source(properties()));
    private static final RegistryObject<FlowingFluid> COPPER_FLOWING = FLUIDS.register("flowing_hot_stuff", () -> new ForgeFlowingFluid.Flowing(properties()));
    static final RegistryObject<LiquidBlock> COPPER_BLOCK = BLOCKS.register("hot_stuff", () -> new LiquidBlock(COPPER, BlockBehaviour.Properties.of().replaceable().noCollission().noLootTable().liquid()));
    static final RegistryObject<BucketItem> COPPER_BUCKET = ITEMS.register("hot_stuff_bucket", () -> new BucketItem(COPPER, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(COPPER_TYPE, COPPER, COPPER_FLOWING).block(COPPER_BLOCK).bucket(COPPER_BUCKET);
    }

    public DevTest() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        if (FMLEnvironment.dist.isClient()) new Shots();
        // A fluid that only exists in buckets.
        ForgeMod.enableMilkFluid();
        // It has no pictures.
        if (FMLEnvironment.dist.isDedicatedServer()) {
            FLUID_TYPES.register(modBus);
            FLUIDS.register(modBus);
            BLOCKS.register(modBus);
            ITEMS.register(modBus);
        }
        // As far as the chunks around a test go. Everything beyond that only takes up memory.
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            if (event.getServer() instanceof GameTestServer server) server.getPlayerList().setViewDistance(5);
        });
        // Nobody needs the world of a test again, and writing it down takes longer than the tests.
        // The rules that later versions of the game have for their tests.
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> {
            if (!(event.getServer() instanceof GameTestServer)) return;
            GameRules rules = event.getServer().getWorldData().getGameRules();
            for (GameRules.Key<GameRules.BooleanValue> rule : List.of(GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOFIRETICK)) rules.getRule(rule).set(false, null);
            rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            if (event.getServer() instanceof GameTestServer server) server.getAllLevels().forEach(DevTest::forget);
        });
    }

    private static void forget(ServerLevel level) {
        try {
            Field chunks = ChunkMap.class.getDeclaredField("visibleChunkMap");
            chunks.setAccessible(true);
            int count = 0;
            for (Object holder : ((Map<?, ?>) chunks.get(level.getChunkSource().chunkMap)).values()) {
                ChunkAccess chunk = ((ChunkHolder) holder).getLastAvailable();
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
