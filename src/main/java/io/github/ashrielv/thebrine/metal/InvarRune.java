package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What an invar Flicker has carved into a block with its ray: one sign in the middle of the face, half as wide as that. It can be broken, but
 * nobody ever gets hold of one. Whoever touches it without being a friend of the one that carved it has something coming, see {@link RuneBurst}.
 * Somebody of another metal may have put some of their power into it. Then it glows, and something else happens, see {@link RunePower}.
 */
public class InvarRune extends BaseEntityBlock {
    public static final MapCodec<InvarRune> CODEC = simpleCodec(InvarRune::new);
    /** Away from the block that it is carved into. There are none on ceilings. */
    public static final DirectionProperty FACING = DirectionProperty.create("facing", side -> side != Direction.DOWN);
    public static final int SIGNS = 16;
    /** Which of all the signs it is. */
    public static final IntegerProperty SIGN = IntegerProperty.create("sign", 0, SIGNS - 1);
    /** Whether there is power in it. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** All signs. The textures are made from these, see art/metal_textures.py. */
    private static final String[] SHAPES = {
            ".######. ......#. ...#..#. ......#. ..##..#. .#....#. .#....#. ..####..",
            "..#..... ..#..... ..#..... ..####.. ..#..... ..#..#.. ..#..... ..#.....",
            ".#....#. .#....#. .#....#. ........ ........ .######. ...##... ...##...",
            ".#...... .#...... .######. .#...... .#...... ........ .#....#. .#....#.",
            ".....##. ....#... ....#... ....#... ...#.... ...#.... ...#.... .##.....",
            ".#....#. .#....#. .#....#. ........ .#....#. .#....#. ........ .#....#.",
            ".#...... .#...... .######. ......#. ......#. ......#. .##...#. .##...#.",
            "...##... ...##... .######. ...##... ...##... ........ .#....#. .#....#.",
            "#...#... #...#... #...#### #....... #....... #....... #......# ########",
            ".....##. .....##. ....#... ...#.... ..#..... .#...... ......#. ......#.",
            ".#....#. ..#..#.. ...##... ...##... ...##... ........ ...##... ...##...",
            ".#...... .#...... .####... .#...... .#...... .#...... .#...... .######.",
            ".######. ........ .######. ......#. ......#. ......#. ......#. ......#.",
            "...##... ..#..#.. .#....#. .#....#. .#....#. .#....#. ..#..#.. ...##...",
            ".#....#. .#....#. .######. ...##... ...##... ...##... ...##... .######.",
            ".##..##. .#....#. .#....#. .#.##.#. .#.##.#. .#....#. .#....#. .##..##."};
    /** The dots of every sign in the order in which the ray gets to them, as x + 8 * y. */
    private static final int[][] STROKES = new int[SHAPES.length][];
    /** How far it stands out. */
    private static final double THICK = 1 / 16.0;
    private static final VoxelShape[] OUTLINES = new VoxelShape[6];

    static {
        for (int sign = 0; sign < SIGNS; sign++) STROKES[sign] = stroke(SHAPES[sign].replace(" ", ""));
        for (Direction face : FACING.getPossibleValues()) OUTLINES[face.ordinal()] = Shapes.create(plate(face));
    }

    public InvarRune(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(SIGN, 0).setValue(LIT, false));
    }

    /** From one dot to the closest one that is left. */
    private static int[] stroke(String shape) {
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < shape.length(); i++) if (shape.charAt(i) == '#') left.add(i);
        int[] stroke = new int[left.size()];
        for (int i = 0; i < stroke.length; i++) {
            int last = i == 0 ? left.getFirst() : stroke[i - 1];
            int next = left.stream().min((a, b) -> Integer.compare(away(a, last), away(b, last))).orElseThrow();
            left.remove(Integer.valueOf(next));
            stroke[i] = next;
        }
        return stroke;
    }

    private static int away(int a, int b) {
        int x = a % 8 - b % 8, y = a / 8 - b / 8;
        return x * x + y * y;
    }

    // Where things are

    /** A point on this face, seen from the corner of the block in front of it: how far to its two sides, and how far away from it. The models are turned in the same way. */
    public static Vec3 point(Direction face, double u, double v, double out) {
        return switch (face) {
            case NORTH -> new Vec3(1 - u, 1 - v, 1 - out);
            case SOUTH -> new Vec3(u, 1 - v, out);
            case EAST -> new Vec3(out, 1 - v, 1 - u);
            case WEST -> new Vec3(1 - out, 1 - v, u);
            default -> new Vec3(u, out, v);
        };
    }

    private static AABB plate(Direction face) {
        return new AABB(point(face, 0.25, 0.25, 0), point(face, 0.75, 0.75, THICK));
    }

    /** The middle of the sign, seen from the corner of its block. */
    public static Vec3 middle(Direction face) {
        return point(face, 0.5, 0.5, 0);
    }

    /** How many dots this sign has. */
    public static int dots(int sign) {
        return STROKES[sign].length;
    }

    /** One dot of a sign, seen from the corner of its block. */
    public static Vec3 dot(Direction face, int sign, int dot, double out) {
        int at = STROKES[sign][dot];
        return point(face, 0.25 + (at % 8 + 0.5) / 16, 0.25 + (at / 8 + 0.5) / 16, out);
    }

    // Carving

    /** Whether the ray leaves a mark on this block: only on whole ones. */
    static boolean isCarvable(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) && Block.isShapeFullBlock(state.getShape(level, pos)) && !state.is(BlockTags.LEAVES);
    }

    /** Whether there is room for a sign here. Every block has only one on each side. */
    static boolean isFree(LevelReader level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isAir() && isCarvable(level, pos.relative(face.getOpposite()));
    }

    /** @param owner whose pet it was that did this, or null for a wild one */
    static boolean carve(ServerLevel level, BlockPos pos, Direction face, int sign, @Nullable UUID owner) {
        if (!isFree(level, pos, face)) return false;
        level.setBlock(pos, Content.INVAR_RUNE.get().defaultBlockState().setValue(FACING, face).setValue(SIGN, sign), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof Origin origin) {
            origin.owner = owner;
            origin.setChanged();
        }
        return true;
    }

    /** Puts the power of this metal into the sign there. */
    static void attune(ServerLevel level, BlockPos pos, Metal metal) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Content.INVAR_RUNE.get()) || !(level.getBlockEntity(pos) instanceof Origin origin)) return;
        origin.metal = metal;
        origin.setChanged();
        level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
        level.sendBlockUpdated(pos, state, state.setValue(LIT, true), Block.UPDATE_ALL);
        Direction face = state.getValue(FACING);
        Vec3 at = Vec3.atLowerCornerOf(pos).add(middle(face)).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.1));
        level.sendParticles(Glint.glow(metal, 0.8F), at.x, at.y, at.z, 12, 0.12, 0.12, 0.12, 0.05);
        level.playSound(null, at.x, at.y, at.z, Content.INVAR_ETCHED.get(), SoundSource.NEUTRAL, 0.8F, 1.2F);
    }

    // Touching

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof LivingEntity victim) || !victim.isAlive() || victim.isSpectator()) return;
        Origin origin = level.getBlockEntity(pos) instanceof Origin here ? here : null;
        UUID owner = origin == null ? null : origin.owner;
        Direction face = state.getValue(FACING);
        if (!victim.getBoundingBox().inflate(0.03).move(-pos.getX(), -pos.getY(), -pos.getZ()).intersects(plate(face))) return;
        RuneBurst burst = new RuneBurst(server, pos, face, state.getValue(SIGN), origin == null ? null : origin.metal, victim, owner);
        // One after the other, so that nobody gets several at once.
        if (!isEnemy(burst, owner, victim) || RuneBurst.isPending(server, victim)) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        server.addFreshEntity(burst);
    }

    /** Whom the signs are meant for. They leave animals and the like alone, which only pass by. */
    static boolean isEnemy(RuneBurst burst, @Nullable UUID owner, LivingEntity other) {
        if (other instanceof Player player && player.isSpectator()) return false;
        if (owner == null) return !(other instanceof Enemy) && (other instanceof Player || other instanceof AbstractGolem) || Bond.of(other) != null || other instanceof OwnableEntity pet && pet.getOwnerUUID() != null;
        if (Bond.protects(burst, other)) return false;
        return other instanceof Player || other instanceof Enemy || other instanceof Mob mob && mob.getTarget() != null && Bond.befriends(burst, mob.getTarget());
    }

    // The block

    @Override
    protected MapCodec<InvarRune> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIGN, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(FACING).ordinal()];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return isCarvable(level, pos.relative(state.getValue(FACING).getOpposite()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == state.getValue(FACING).getOpposite() && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Origin(pos, state);
    }

    /** Remembers whose Flicker carved it, and whose power is in it. */
    public static final class Origin extends BlockEntity {
        @Nullable
        private UUID owner;
        @Nullable
        private Metal metal;
        /** Who is about to put something into it, and until when that keeps others away. */
        private int claimedBy = -1;
        private long claimedUntil;

        public Origin(BlockPos pos, BlockState state) {
            super(Content.INVAR_RUNE_ENTITY.get(), pos, state);
        }

        @Nullable
        UUID owner() {
            return this.owner;
        }

        /** Whose power is in it, or null if it is a plain one. */
        @Nullable
        public Metal metal() {
            return this.metal;
        }

        void claim(Entity by) {
            this.claimedBy = by.getId();
            this.claimedUntil = by.level().getGameTime() + 30;
        }

        /** Whether somebody else is at it. */
        boolean isClaimed(Entity than) {
            return this.claimedBy != than.getId() && than.level().getGameTime() < this.claimedUntil;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            if (this.metal != null) tag.putString("Metal", this.metal.getSerializedName());
            return tag;
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (this.owner != null) tag.putUUID("Owner", this.owner);
            if (this.metal != null) tag.putString("Metal", this.metal.getSerializedName());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            this.metal = null;
            for (Metal metal : Metal.values()) if (metal.getSerializedName().equals(tag.getString("Metal"))) this.metal = metal;
        }
    }
}
