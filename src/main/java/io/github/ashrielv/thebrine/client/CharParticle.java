package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Black, flat char that peels off a block in pieces that fit together, floats up, and breaks into flakes that melt away. */
class CharParticle extends TextureSheetParticle {
    private static final int PIECES = 4, SCALES = PIECES, FLAKES = 3;
    /** The middles of the pieces in their pictures, in pixels from the upper left corner. */
    private static final float[][] MIDDLES = {{4.4F, 3.8F}, {12.3F, 4.6F}, {4, 11.8F}, {11.9F, 12.5F}};
    /** How many pieces there are at most, however many blocks have been hit, for each setting. */
    private static final int ALL = 1500, FEWER = 800, FEWEST = 300;
    @Nullable
    private static SpriteSet sprites;

    /** Half of a side of a block: where its middle is, and the ways from there to its edges, as far as the right and the upper one are away. */
    private record Face(Vec3 middle, Vec3 right, Vec3 up, Vec3 out) {
    }

    /** From the middle of the whole picture to that of this piece, where one is half of the picture. */
    private final float u, v;
    private final Vector3f right, up, out, axis;
    private final Quaternionf turn = new Quaternionf();
    /** Ticks before anything happens, how fast it tumbles once it is off, and its own way through the air. */
    private final int wait;
    private final float tumble, sway;
    private final boolean flake;
    private float angle, oldAngle;

    private CharParticle(ClientLevel level, Vec3 at, Vec3 right, Vec3 up, Vec3 out, float u, float v, int sprite, int wait, boolean flake) {
        super(level, at.x, at.y, at.z);
        this.u = u;
        this.v = v;
        this.right = right.toVector3f();
        this.up = up.toVector3f();
        this.out = out.toVector3f();
        this.wait = wait;
        this.flake = flake;
        this.setSprite(sprites.get(sprite, SCALES));
        this.hasPhysics = false;
        this.friction = 0.9F;
        this.gravity = 0;
        this.setSize(0.2F, 0.2F);
        float around = this.random.nextFloat() * Mth.TWO_PI;
        this.axis = new Vector3f(this.right).normalize().mul(Mth.cos(around)).add(new Vector3f(this.up).normalize().mul(Mth.sin(around)));
        this.tumble = (0.03F + this.random.nextFloat() * 0.07F) * (flake ? 2 : 1);
        this.sway = this.random.nextFloat() * Mth.TWO_PI;
        this.lifetime = wait + (flake ? 12 + this.random.nextInt(22) : 15 + this.random.nextInt(16));
    }

    /** Lets it come off these blocks, on all sides that can be seen. */
    static void peel(Level level, List<BlockPos> blocks) {
        if (!(level instanceof ClientLevel client) || sprites == null) return;
        List<Face> faces = new ArrayList<>();
        for (BlockPos pos : blocks) addFaces(client, pos, faces);
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        int most = status == ParticleStatus.ALL ? ALL : status == ParticleStatus.DECREASED ? FEWER : FEWEST;
        float share = most / (float) (faces.size() * PIECES);
        RandomSource random = level.random;
        for (Face face : faces) {
            for (int piece = 0; piece < PIECES; piece++) {
                if (random.nextFloat() >= share) continue;
                float u = MIDDLES[piece][0] / 8 - 1, v = 1 - MIDDLES[piece][1] / 8;
                Vec3 at = face.middle.add(face.right.scale(u)).add(face.up.scale(v)).add(face.out.scale(0.012));
                Minecraft.getInstance().particleEngine.add(new CharParticle(client, at, face.right, face.up, face.out, u, v, piece, random.nextInt(share < 1 ? 14 : 7), false));
            }
        }
    }

    private static void addFaces(ClientLevel level, BlockPos pos, List<Face> faces) {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty()) return;
        AABB box = shape.bounds();
        Vec3 corner = Vec3.atLowerCornerOf(pos), middle = corner.add(box.getCenter()), half = new Vec3(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
        Vec3 real = SubLevels.outside(level, pos, middle);
        for (Direction side : Direction.values()) {
            if (!Breakage.isExposed(level, pos, side)) continue;
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), up = side.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0), right = up.cross(out);
            Vec3 face = SubLevels.outside(level, pos, middle.add(out.multiply(half)));
            faces.add(new Face(face, SubLevels.outside(level, pos, middle.add(right.multiply(half))).subtract(real), SubLevels.outside(level, pos, middle.add(up.multiply(half))).subtract(real), SubLevels.outside(level, pos, middle.add(out)).subtract(real)));
        }
    }

    @Override
    public void tick() {
        this.oldAngle = this.angle;
        int t = this.age - this.wait;
        if (t >= 0) {
            float free = this.flake ? 1 : Mth.clamp(t / 9F, 0, 1);
            this.angle += this.tumble * free + (this.flake ? 0 : 0.13F * (1 - free));
            // First off the block, and up from there.
            float off = this.flake ? 0 : 0.012F * (1 - free), rise = (this.flake ? 0.0045F : 0.0055F) * free;
            this.xd += this.out.x * off + Mth.sin(this.age * 0.16F + this.sway) * 0.0016F * free;
            this.yd += this.out.y * off + rise;
            this.zd += this.out.z * off + Mth.cos(this.age * 0.14F + this.sway * 1.7F) * 0.0016F * free;
        }
        if (!this.flake && this.age + 1 >= this.lifetime) this.crumble();
        super.tick();
    }

    /** Breaks into a few flakes. */
    private void crumble() {
        for (int i = 0; i < FLAKES; i++) {
            float x = this.random.nextFloat() * 0.5F - 0.25F, y = this.random.nextFloat() * 0.5F - 0.25F, size = (this.random.nextInt(3) + 2) / 8F;
            Quaternionf turn = new Quaternionf().rotationAxis(this.angle, this.axis);
            Vector3f right = turn.transform(new Vector3f(this.right)), up = turn.transform(new Vector3f(this.up)), out = turn.transform(new Vector3f(this.out));
            Vec3 at = new Vec3(this.x + right.x * x + up.x * y, this.y + right.y * x + up.y * y, this.z + right.z * x + up.z * y);
            CharParticle flake = new CharParticle(this.level, at, new Vec3(right.normalize(0.5F * size)), new Vec3(up.normalize(0.5F * size)), new Vec3(out), this.random.nextFloat() * 1.4F - 0.7F, this.random.nextFloat() * 1.4F - 0.7F, SCALES, 0, true);
            flake.xd = this.xd + (this.random.nextFloat() - 0.5F) * 0.04F;
            flake.yd = this.yd + (this.random.nextFloat() - 0.4F) * 0.03F;
            flake.zd = this.zd + (this.random.nextFloat() - 0.5F) * 0.04F;
            Minecraft.getInstance().particleEngine.add(flake);
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 from = camera.getPosition();
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - from.x), y = (float) (Mth.lerp(partialTick, this.yo, this.y) - from.y), z = (float) (Mth.lerp(partialTick, this.zo, this.z) - from.z);
        this.turn.rotationAxis(Mth.lerp(partialTick, this.oldAngle, this.angle), this.axis);
        int light = this.getLightColor(partialTick);
        // Flakes get smaller, a pixel at a time.
        float size = this.flake ? Math.max(Mth.ceil((1 - (this.age + partialTick) / this.lifetime) * 4) / 4F, 0) : 1;
        // Both sides of it, and the lower one is not quite as dark.
        this.quad(buffer, x, y, z, size, false, 0.86F, light);
        this.quad(buffer, x, y, z, size, true, 1, light);
    }

    private void quad(VertexConsumer buffer, float x, float y, float z, float size, boolean back, float shade, int light) {
        for (int i = 0; i < 4; i++) {
            int corner = back ? 3 - i : i;
            float right = corner == 1 || corner == 2 ? 1 : -1, up = corner > 1 ? 1 : -1;
            // A piece turns around its own middle, not around that of the block. A flake is only a little part of the picture.
            float a = this.flake ? right : right - this.u, b = this.flake ? up : up - this.v;
            Vector3f at = this.turn.transform(new Vector3f(this.right).mul(a * size).add(new Vector3f(this.up).mul(b * size)));
            float u = this.flake ? this.u + right * 0.2F : right, v = this.flake ? this.v + up * 0.2F : up;
            buffer.addVertex(x + at.x, y + at.y, z + at.z).setUv(this.sprite.getU((u + 1) / 2), this.sprite.getV((1 - v) / 2)).setColor(shade, shade, shade, 1).setLight(light);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public AABB getRenderBoundingBox(float partialTick) {
        return new AABB(this.x, this.y, this.z, this.x, this.y, this.z).inflate(1);
    }

    /** Nobody asks for it by its name, but this is where the pictures come from. */
    record Provider() implements ParticleProvider<SimpleParticleType> {
        Provider(SpriteSet pictures) {
            this();
            sprites = pictures;
        }

        @Override
        @Nullable
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            peel(level, List.of(BlockPos.containing(x, y, z)));
            return null;
        }
    }
}
