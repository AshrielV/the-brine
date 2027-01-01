package thebrinetest;

import com.mojang.authlib.GameProfile;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** A stretch of sea of its own for one test, far away from the others, with players that stay where they are put. */
final class Sea {
    static final int FLOOR = 28, SURFACE = 62;
    private static final int CHUNKS = 5, SPACING = 512;

    /** Only these tests do anything, if there are any names of methods in here. For looking into one of them. */
    private static final java.util.Set<String> ONLY = java.util.Set.of(java.util.Objects.requireNonNullElse(System.getenv("ONLY_TESTS"), "").split("[, ]+"));

    final GameTestHelper helper;
    private final boolean skipped;
    final ServerLevel level;
    final Vec3 origin;
    boolean divingGear = true;
    private final List<ServerPlayer> players = new ArrayList<>();
    private final Map<ServerPlayer, Vec3> places = new HashMap<>();
    /** Damage dealt, by attacker and victim. */
    private final Map<Entity, Map<Entity, Float>> damage = new HashMap<>();
    private final Consumer<LivingDamageEvent.Post> recorder = event -> {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null) this.damage.computeIfAbsent(attacker, a -> new HashMap<>()).merge(event.getEntity(), event.getNewDamage(), Float::sum);
    };

    Sea(GameTestHelper helper, int index) {
        this.helper = helper;
        this.level = helper.getLevel();
        this.skipped = !ONLY.contains("") && StackWalker.getInstance().walk(frames -> frames.limit(8).map(StackWalker.StackFrame::getMethodName).noneMatch(ONLY::contains));
        ChunkPos center = new ChunkPos(new BlockPos(index * SPACING, 0, 4096));
        if (!this.skipped) this.keep(center, true);
        this.origin = new Vec3(center.getMiddleBlockX(), 45, center.getMiddleBlockZ());
        NeoForge.EVENT_BUS.addListener(this.recorder);
    }

    private void keep(ChunkPos center, boolean loaded) {
        for (int x = -CHUNKS; x <= CHUNKS; x++) for (int z = -CHUNKS; z <= CHUNKS; z++) this.level.setChunkForced(center.x + x, center.z + z, loaded);
    }

    static ServerPlayer join(ServerLevel level, String name) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    ServerPlayer player(double x, double y, double z) {
        ServerPlayer player = join(this.level, "diver" + (int) (this.origin.x / SPACING) + "_" + this.players.size());
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        this.players.add(player);
        this.put(player, x, y, z);
        return player;
    }

    void put(ServerPlayer player, double x, double y, double z) {
        this.places.put(player, this.origin.add(x, y, z));
        player.moveTo(this.origin.add(x, y, z));
    }

    <T extends Mob> T still(EntityType<T> type, double x, double y, double z) {
        T mob = this.add(type, x, y, z);
        mob.setNoAi(true);
        return mob;
    }

    <T extends Mob> T add(EntityType<T> type, double x, double y, double z) {
        T mob = type.create(this.level);
        mob.moveTo(this.origin.add(x, y, z));
        mob.setPersistenceRequired();
        this.level.addFreshEntity(mob);
        return mob;
    }

    /** One that nobody has made stay. */
    <T extends Mob> T type(EntityType<T> type, double x, double y, double z) {
        T mob = type.create(this.level);
        mob.moveTo(this.origin.add(x, y, z));
        this.level.addFreshEntity(mob);
        return mob;
    }

    Brine brine(double x, double y, double z) {
        return this.add(Content.BRINE.get(), x, y, z);
    }

    /** A real sword hit, past any invulnerability left from the last one. */
    void hit(ServerPlayer player, LivingEntity target) {
        target.invulnerableTime = 0;
        player.attack(target);
    }

    float damage(Entity attacker, Entity victim) {
        return this.damage.getOrDefault(attacker, Map.of()).getOrDefault(victim, 0F);
    }

    Vec3 offset(Entity entity) {
        return entity.position().subtract(this.origin);
    }

    void platform(int fromX, int toX, int fromZ, int toZ, int y) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(this.origin.x + fromX, y, this.origin.z + fromZ), BlockPos.containing(this.origin.x + toX, y, this.origin.z + toZ))) {
            this.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
    }

    /** Offset at which things stand in the yard. */
    static final int YARD = 25;

    /** A stone floor high above the sea, with a square pool of lava in it that reaches from -radius to radius around the given spot. */
    void yard(int size, int poolX, int poolZ, int radius, int depth) {
        BlockPos floor = BlockPos.containing(this.origin).above(YARD - 1);
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-size, -4, -size), floor.offset(size, 0, size))) {
            BlockPos at = pos.subtract(floor);
            boolean lava = Math.abs(at.getX() - poolX) <= radius && Math.abs(at.getZ() - poolZ) <= radius && at.getY() > -depth;
            this.level.setBlock(pos, (lava ? Blocks.LAVA : Blocks.STONE).defaultBlockState(), 2 | 16);
        }
    }

    /** A stone box full of air with a doorway to the sea on one side. */
    void drainedRoom(int size, int height) {
        BlockPos floor = BlockPos.containing(this.origin).below();
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-size, 0, -size), floor.offset(size, height, size))) {
            BlockPos at = pos.subtract(floor);
            boolean doorway = at.getX() == -size && Math.abs(at.getZ()) <= 1 && at.getY() >= 1 && at.getY() <= 3;
            if (doorway) continue;
            boolean wall = Math.abs(at.getX()) == size || Math.abs(at.getZ()) == size || at.getY() == 0 || at.getY() == height;
            // Without any updates the water in the doorway stays where it is.
            this.level.setBlock(pos, (wall ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
    }

    StructureStart generate(ResourceKey<Structure> key, long seed) {
        Structure structure = this.level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(key);
        var source = this.level.getChunkSource();
        return structure.generate(this.level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(), source.randomState(),
                this.level.getStructureManager(), seed, new ChunkPos(BlockPos.containing(this.origin)), 0, this.level, (Holder<net.minecraft.world.level.biome.Biome> biome) -> true);
    }

    /** Makes the game believe that there is a structure here, without its blocks. */
    void claim(StructureStart start) {
        ChunkAccess home = this.level.getChunk(start.getChunkPos().x, start.getChunkPos().z);
        home.setStartForStructure(start.getStructure(), start);
        start.getBoundingBox().intersectingChunks().forEach(chunk ->
                this.level.getChunk(chunk.x, chunk.z).addReferenceForStructure(start.getStructure(), start.getChunkPos().toLong()));
    }

    /** Runs {@code tick} with the number of ticks so far until it returns true. */
    void run(int timeout, java.util.function.IntPredicate tick) {
        int[] count = {0};
        boolean[] done = {false};
        if (this.skipped) {
            this.clear(done);
            this.helper.succeed();
            return;
        }
        this.helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                for (ServerPlayer player : this.players) {
                    if (player.isRemoved() || player.isDeadOrDying()) continue;
                    if (!player.isPassenger()) player.moveTo(this.places.get(player));
                    if (this.divingGear) player.setAirSupply(player.getMaxAirSupply());
                    player.doTick();
                }
                if (tick.test(count[0]++)) {
                    this.clear(done);
                    this.helper.succeed();
                } else {
                    this.helper.assertTrue(count[0] < timeout, "nothing happened for " + timeout + " ticks");
                }
            } catch (RuntimeException e) {
                this.clear(done);
                if (!(e instanceof net.minecraft.gametest.framework.GameTestAssertException)) DevTest.LOG.error("In tick {}", count[0] - 1, e);
                throw e;
            }
        });
    }

    void leave(ServerPlayer player) {
        this.players.remove(player);
        this.level.getServer().getPlayerList().remove(player);
    }

    private void clear(boolean[] done) {
        done[0] = true;
        NeoForge.EVENT_BUS.unregister(this.recorder);
        List.copyOf(this.players).forEach(this::leave);
        // Makes room for the next batch.
        this.keep(new ChunkPos(BlockPos.containing(this.origin)), false);
    }
}
