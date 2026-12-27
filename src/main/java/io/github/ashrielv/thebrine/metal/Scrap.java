package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A thing in the grip of a nickel blaze: an item that lay around, or a whole block. It is torn out or picked up, circles the blaze, waits
 * above its head, and then it flies at somebody. None of it gets lost: a block goes through whoever it hits and is put on the ground behind
 * them, everything else falls down there. Those that the blaze has no use for any more go back to where they were.
 */
public class Scrap extends Projectile {
    public enum State {
        /** Still in the ground, with the blaze pulling at it. */
        TEARING, PULLED, ORBITING, RAISED, THROWN, LEAVING
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.INT);
    /** Which of the things around the blaze it is. */
    private static final EntityDataAccessor<Byte> SLOT = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.BYTE);
    /** Empty for a block out of the ground. */
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.ITEM_STACK);
    /** What it looks like if it is a block, also one that was an item. Otherwise air. */
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.BLOCK_STATE);
    /** Which way it points while it waits. */
    private static final EntityDataAccessor<Vector3f> HEADING = SynchedEntityData.defineId(Scrap.class, EntityDataSerializers.VECTOR3);
    /** Ticks until a block comes loose. */
    public static final int TEAR = 12;
    static final double SPEED = 1.7, GRAVITY = 0.025;
    /** How much of that a block keeps after it has gone through somebody, and the arc in which it falls after that, so that it comes down a few blocks behind them. */
    private static final double KEPT = 0.55, HOP = 0.08, HEAVY = 0.07, DRAG = 0.94;
    /** What anything does at least, what each point of hardness adds to that for a block, and where that ends. */
    private static final float LEAST = 2, PER_HARDNESS = 1.2F, MOST = 14;
    private static final int LIFE = 100, TIRED = 70, WAIT = 100;
    @Nullable
    private UUID master;
    /** Where it was, if it was a block. */
    @Nullable
    private BlockPos origin;
    private Vec3 goal = Vec3.ZERO;
    private int stage, alone;
    /** Whom it has gone through, and whether it has lost most of its speed. */
    private final Set<Entity> passed = new HashSet<>();
    private boolean spent;
    /** Which way it was thrown, even if it has bounced off something since. */
    private Vec3 course = Vec3.ZERO;
    /** On clients. */
    @Nullable
    private Vec3 sent;
    private int stateSince;

    public Scrap(EntityType<? extends Scrap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    private Scrap(NickelBlaze master, int slot, State state, Vec3 at) {
        this(Content.SCRAP.get(), master.level());
        this.setOwner(master);
        this.master = master.getUUID();
        this.entityData.set(MASTER, master.getId());
        this.entityData.set(SLOT, (byte) slot);
        this.entityData.set(STATE, (byte) state.ordinal());
        Bond.lend(master, this);
        this.center(at);
        this.setOldPosAndRot();
        this.goal = at;
    }

    static Scrap item(NickelBlaze master, int slot, ItemStack stack, Vec3 at) {
        Scrap scrap = new Scrap(master, slot, State.PULLED, at);
        scrap.setItem(stack);
        return scrap;
    }

    static Scrap block(NickelBlaze master, int slot, BlockPos pos, BlockState state) {
        Scrap scrap = new Scrap(master, slot, State.TEARING, Vec3.atCenterOf(pos));
        scrap.origin = pos.immutable();
        scrap.entityData.set(BLOCK, dry(state));
        return scrap;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STATE, (byte) 0);
        this.entityData.define(MASTER, -1);
        this.entityData.define(SLOT, (byte) 0);
        this.entityData.define(ITEM, ItemStack.EMPTY);
        this.entityData.define(BLOCK, Blocks.AIR.defaultBlockState());
        this.entityData.define(HEADING, new Vector3f(0, 1, 0));
    }

    private void setItem(ItemStack stack) {
        this.entityData.set(ITEM, stack);
        // Whole blocks look like blocks. Everything else, such as rails and lanterns, looks better the way it lies on the ground.
        BlockState state = stack.getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState() : Blocks.AIR.defaultBlockState();
        this.entityData.set(BLOCK, state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? state : Blocks.AIR.defaultBlockState());
    }

    private static BlockState dry(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, false) : state;
    }

    private static BlockState wet(BlockState state, ServerLevel level, BlockPos pos) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) && level.isWaterAt(pos) ? state.setValue(BlockStateProperties.WATERLOGGED, true) : state;
    }

    // What it is

    public ItemStack item() {
        return this.entityData.get(ITEM);
    }

    public BlockState block() {
        return this.entityData.get(BLOCK);
    }

    /** Whether it can be put on the ground, also if it does not look like it because it was an item. */
    boolean isBlock() {
        return this.item().isEmpty() ? !this.block().isAir() : this.item().getItem() instanceof BlockItem;
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stage = 0;
    }

    public int slot() {
        return this.entityData.get(SLOT);
    }

    boolean isThrown() {
        return this.state() == State.THROWN;
    }

    /** Whether it still is on its way to the blaze. */
    boolean isComing() {
        return this.state() == State.TEARING || this.state() == State.PULLED;
    }

    @Nullable
    public NickelBlaze master() {
        Entity entity = this.level() instanceof ServerLevel level ? this.master == null ? null : level.getEntity(this.master) : this.level().getEntity(this.entityData.get(MASTER));
        return entity instanceof NickelBlaze blaze && blaze.isAlive() ? blaze : null;
    }

    Vec3 center() {
        return this.position().add(0, this.getBbHeight() / 2, 0);
    }

    private void center(Vec3 at) {
        this.setPos(at.x, at.y - this.getBbHeight() / 2, at.z);
    }

    // How hard it hits

    /** Whether it has a point or an edge that should come first. */
    public static boolean isWeapon(ItemStack stack) {
        return sharpness(stack) > 0;
    }

    /** What it adds to a blow, without the enchantments. */
    private static double sharpness(ItemStack stack) {
        double sharpness = 0;
        for (AttributeModifier modifier : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) sharpness += modifier.getAmount();
        return sharpness;
    }

    /** As hard as somebody would hit with it, without a swing. What is no weapon counts as the block that it is, if it is one. */
    static float force(ItemStack stack) {
        double force = 1 + sharpness(stack);
        if (force > 1) return (float) Math.max(force, LEAST);
        return stack.getItem() instanceof BlockItem item ? force(item.getBlock().defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO) : LEAST;
    }

    static float force(BlockState state, BlockGetter level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        // Nobody can break those, so they are as hard as it gets.
        return hardness < 0 ? MOST : Math.min(LEAST + hardness * PER_HARDNESS, MOST);
    }

    float force() {
        return this.item().isEmpty() ? force(this.block(), this.level(), this.blockPosition()) : force(this.item());
    }

    /** Whether a nickel blaze can take this block out of the world. */
    static boolean isLoose(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(Content.MAGNETIC_BLOCKS) || state.getDestroySpeed(level, pos) < 0) return false;
        // Not what has something in it that would be gone.
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null && !(entity instanceof Container container && container.isEmpty())) return false;
        for (Direction side : Direction.values()) if (!level.getBlockState(pos.relative(side)).isSolidRender(level, pos.relative(side))) return true;
        return false;
    }

    // What its blaze tells it

    void hover(Vec3 at) {
        this.goal = at;
    }

    void point(Vec3 way) {
        this.entityData.set(HEADING, way.normalize().toVector3f());
    }

    void raise() {
        this.setState(State.RAISED);
    }

    void lower() {
        if (this.state() == State.RAISED) this.setState(State.ORBITING);
    }

    void hurl(Vec3 movement) {
        this.setState(State.THROWN);
        this.setDeltaMovement(movement);
        this.course = movement.multiply(1, 0, 1).normalize();
        this.hasImpulse = true;
    }

    /** It is not needed any more. */
    void leave() {
        if (this.state() == State.TEARING) this.discard();
        else if (!this.isThrown() && this.state() != State.LEAVING) this.setState(State.LEAVING);
    }

    /** There is nobody left to hold it. */
    void release() {
        if (this.isRemoved() || this.isThrown()) return;
        if (this.state() != State.TEARING && this.level() instanceof ServerLevel level) this.drop(level, Vec3.ZERO);
        this.discard();
    }

    // What it does

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.follow();
            return;
        }
        this.stage++;
        if (this.isThrown()) {
            this.fly(level);
            return;
        }
        NickelBlaze master = this.master();
        this.alone = master == null ? this.alone + 1 : 0;
        // Its blaze may just not be loaded yet.
        if (this.alone > WAIT || this.alone > 5 && this.tickCount > WAIT || master != null && !master.takes(this)) {
            this.release();
            return;
        }
        if (master == null) return;
        if (this.entityData.get(MASTER) != master.getId()) this.entityData.set(MASTER, master.getId());
        switch (this.state()) {
            case TEARING -> this.tear(level, master);
            case PULLED -> {
                this.steer(0.95, 0.16);
                if (this.stage > TIRED || this.center().distanceToSqr(this.goal) < 1) this.setState(State.ORBITING);
            }
            case ORBITING -> this.steer(0.8, 0.4);
            case RAISED -> this.steer(0.6, 0.5);
            default -> this.goBack(level);
        }
    }

    private void steer(double pace, double grip) {
        Vec3 way = this.goal.subtract(this.center());
        double distance = way.length();
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(Math.min(pace, distance * 0.4) / Math.max(distance, 0.01)), grip));
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    /** It rattles for a moment. Then the hole is where the block was. */
    private void tear(ServerLevel level, NickelBlaze master) {
        BlockState state = level.getBlockState(this.origin), held = this.block();
        if (dry(state) != held || !isLoose(level, this.origin, state) || !ForgeEventFactory.getMobGriefingEvent(level, master)) {
            this.discard();
            return;
        }
        Vec3 at = Vec3.atCenterOf(this.origin);
        if (this.stage % 3 == 1) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 5, 0.35, 0.35, 0.35, 0.05);
            SoundType sound = state.getSoundType(level, this.origin, this);
            level.playSound(null, this.origin, sound.getHitSound(), this.getSoundSource(), 0.6F, 0.6F + this.stage * 0.03F);
        }
        if (this.stage < TEAR) return;
        if (!ForgeEventFactory.onEntityDestroyBlock(master, this.origin, state)) {
            this.discard();
            return;
        }
        BlockPos pos = this.origin;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            // Both halves of a door, which then flies as what one gets for it.
            BlockPos other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            if (level.getBlockState(other).is(state.getBlock())) level.setBlock(other, level.getFluidState(other).createLegacyBlock(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            this.origin = null;
            this.setItem(new ItemStack(state.getBlock()));
        }
        level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.12);
        level.playSound(null, pos, state.getSoundType(level, pos, this).getBreakSound(), this.getSoundSource(), 1, 0.7F);
        this.playSound(Content.NICKEL_TEAR.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        this.setState(State.PULLED);
        this.setDeltaMovement(this.goal.subtract(at).normalize().scale(0.25).add(0, 0.2, 0));
    }

    private void goBack(ServerLevel level) {
        if (this.origin == null || this.stage > TIRED) {
            this.release();
            return;
        }
        this.goal = Vec3.atCenterOf(this.origin);
        this.steer(0.7, 0.2);
        if (this.center().distanceToSqr(this.goal) > 0.2) return;
        BlockState state = wet(this.block(), level, this.origin), there = level.getBlockState(this.origin);
        if (!there.canBeReplaced() || !state.canSurvive(level, this.origin) || !level.isUnobstructed(state, this.origin, CollisionContext.empty()) || !level.setBlock(this.origin, state, Block.UPDATE_ALL)) {
            this.release();
            return;
        }
        playPlaced(level, this.origin, state);
        this.discard();
    }

    private static void playPlaced(ServerLevel level, BlockPos pos, BlockState state) {
        SoundType sound = state.getSoundType(level, pos, null);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
    }

    private void fly(ServerLevel level) {
        // A block goes through everyone in its way. Each turn is for one of them.
        for (int i = 0; i < 8; i++) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() == HitResult.Type.MISS || ForgeEventFactory.onProjectileImpact(this, hit)) break;
            this.onHit(hit);
            if (this.isRemoved()) return;
            if (!(hit instanceof EntityHitResult on) || !this.passed.contains(on.getEntity())) break;
        }
        Vec3 movement = this.getDeltaMovement();
        this.setPos(this.position().add(movement));
        this.setDeltaMovement(this.spent ? movement.multiply(DRAG, 1, DRAG).add(0, -HEAVY, 0) : movement.add(0, -GRAVITY, 0));
        if (this.stage > LIFE) {
            this.drop(level, this.getDeltaMovement().scale(0.2));
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !this.passed.contains(entity) && !(entity instanceof NickelRod) && !Combat.sparesFrom(this, entity);
    }

    /** The enchantments of the item do what they would do in the hand of its master. */
    private void enchant(Entity victim) {
        if (!(this.getOwner() instanceof LivingEntity master)) return;
        if (victim instanceof LivingEntity living) EnchantmentHelper.doPostHurtEffects(living, master);
        EnchantmentHelper.getEnchantments(this.item()).forEach((enchantment, level) -> enchantment.doPostAttack(master, victim, level));
        int fire = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FIRE_ASPECT, this.item());
        if (fire > 0) victim.setSecondsOnFire(fire * 4);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity victim = hit.getEntity();
        Vec3 movement = this.getDeltaMovement();
        DamageSource source = Game.source(this.level(), Content.HURLED, this, this.getOwner());
        boolean blocked = victim instanceof LivingEntity living && living.isDamageSourceBlocked(source);
        float force = this.force();
        force += EnchantmentHelper.getDamageBonus(this.item(), victim instanceof LivingEntity living ? living.getMobType() : MobType.UNDEFINED);
        if (victim.hurt(source, force)) {
            this.enchant(victim);
            if (victim instanceof LivingEntity living) living.knockback(Math.min(force * 0.07, 0.9), -movement.x, -movement.z);
        }
        if (!this.isBlock()) {
            this.land(level, hit.getLocation().add(0, this.getBbHeight() / 2, 0));
            return;
        }
        this.passed.add(victim);
        this.burst(level, Combat.center(victim), 24);
        // Not through a shield. There it comes down in front of it.
        this.setDeltaMovement(blocked ? movement.multiply(-0.12, 0, -0.12).add(0, 0.12, 0) : this.spent ? movement : movement.multiply(KEPT, 0, KEPT).add(0, HOP, 0));
        if (blocked) this.course = this.course.reverse();
        this.spent = true;
        this.hasImpulse = true;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        if (!this.isBlock()) this.land(level, hit.getLocation().add(out.scale(0.3)));
        else if (hit.getDirection() == Direction.UP) this.settle(level, hit.getBlockPos().above());
        else {
            // It falls down in front of a wall.
            this.burst(level, hit.getLocation(), 24);
            this.setPos(hit.getLocation().add(out.scale(hit.getDirection() == Direction.DOWN ? this.getBbHeight() + 0.1 : 0.5)));
            this.setDeltaMovement(out.multiply(0.08, 0, 0.08));
            this.spent = true;
            this.hasImpulse = true;
        }
    }

    /** Becomes a block again where it came down, or close to that if there is no room, and rather farther along than back. */
    private void settle(ServerLevel level, BlockPos pos) {
        Direction way = Direction.getNearest(this.course.x, 0, this.course.z);
        List<BlockPos> places = new ArrayList<>();
        if (ForgeEventFactory.getMobGriefingEvent(level, this.getOwner())) for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) places.add(at.immutable());
        places.sort(Comparator.comparingDouble(at -> at.equals(pos) ? -99 : at.distSqr(pos) - 1.5 * ((at.getX() - pos.getX()) * this.course.x + (at.getZ() - pos.getZ()) * this.course.z)));
        for (BlockPos at : places) {
            // Not on the other side of a wall.
            if (!at.equals(pos) && !Combat.isClear(this, this.position(), Vec3.atCenterOf(at)) || !this.place(level, at, way)) continue;
            BlockState state = level.getBlockState(at);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 24, 0.45, 0.05, 0.45, 0.1);
            this.playSound(Content.NICKEL_THUD.get(), 0.8F, 0.8F + this.random.nextFloat() * 0.2F);
            this.discard();
            return;
        }
        this.land(level, Vec3.atCenterOf(pos));
    }

    private boolean place(ServerLevel level, BlockPos at, Direction way) {
        if (!level.isInWorldBounds(at) || !level.getBlockState(at).canBeReplaced() || level.getBlockState(at.below()).canBeReplaced()) return false;
        if (ForgeEventFactory.onBlockPlace(this.getOwner(), BlockSnapshot.create(level.dimension(), level, at), Direction.UP)) return false;
        // The way somebody would put it there.
        ItemStack stack = this.item().isEmpty() ? new ItemStack(this.block().getBlock()) : this.item().copy();
        BlockPlaceContext context = new DirectionalPlaceContext(level, at, way, stack, Direction.UP);
        if (!this.item().isEmpty()) return stack.getItem() instanceof BlockItem item && item.place(context).consumesAction();
        // One out of the ground stays the way it was, unless it hung from something.
        BlockState state = Block.updateFromNeighbourShapes(this.block(), level, at);
        if (state.isAir() || !state.canSurvive(level, at)) state = this.block().getBlock().getStateForPlacement(context);
        if (state == null || !state.canSurvive(level, at)) return false;
        state = wet(state, level, at);
        if (!level.isUnobstructed(state, at, CollisionContext.empty()) || !level.setBlock(at, state, Block.UPDATE_ALL)) return false;
        playPlaced(level, at, state);
        return true;
    }

    /** What flies off when it hits something. */
    private void burst(ServerLevel level, Vec3 at, int count) {
        if (!this.block().isAir()) {
            SoundType sound = this.block().getSoundType(level, this.blockPosition(), this);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.block()), at.x, at.y, at.z, count, 0.25, 0.25, 0.25, 0.18);
            level.playSound(null, at.x, at.y, at.z, sound.getHitSound(), this.getSoundSource(), 1.2F, 0.7F);
        } else level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.item()), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.12);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.4);
        this.playSound(Content.NICKEL_THUD.get(), 1.2F, 0.85F + this.random.nextFloat() * 0.25F);
    }

    /** It lies on the ground as an item. */
    private void land(ServerLevel level, Vec3 at) {
        this.center(at);
        this.burst(level, at, 24);
        this.drop(level, this.getDeltaMovement().scale(-0.08).add(0, 0.18, 0));
        this.discard();
    }

    private void drop(ServerLevel level, Vec3 movement) {
        Vec3 at = this.center();
        if (!this.item().isEmpty()) this.drop(level, at, this.item().copy(), movement);
        else if (!this.block().isAir() && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            for (ItemStack stack : Block.getDrops(this.block(), level, BlockPos.containing(at), null)) this.drop(level, at, stack, movement);
        }
    }

    private void drop(ServerLevel level, Vec3 at, ItemStack stack, Vec3 movement) {
        ItemEntity item = new ItemEntity(level, at.x, at.y - 0.12, at.z, stack, movement.x, movement.y, movement.z);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (STATE.equals(data)) this.stateSince = this.tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.sent = new Vec3(x, y, z);
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
        this.setDeltaMovement(x, y, z);
    }

    private void follow() {
        if (this.sent != null) this.setPos(this.sent);
        NickelBlaze master = this.master();
        if (master != null && this.isComing()) master.reachFor(this);
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        if (this.isThrown()) for (int i = 0; i < 4; i++) {
            Vec3 at = this.center().subtract(moved.scale(this.random.nextDouble()));
            this.level().addParticle(Glint.glow(Arms.PULL, 0xFFD0C0, 0.8F), at.x + this.random.nextGaussian() * 0.1, at.y + this.random.nextGaussian() * 0.1, at.z + this.random.nextGaussian() * 0.1, 0, 0, 0);
        }
    }

    /** Ticks since it began to do what it is doing. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    /** Which way it points: to whom it is going to hit, or where it flies. */
    public Vec3 heading() {
        Vec3 movement = this.getDeltaMovement();
        return this.isThrown() && movement.lengthSqr() > 0.01 ? movement.normalize() : new Vec3(this.entityData.get(HEADING));
    }

    /** Where its middle is, seen from its feet. */
    public Vec3 middle() {
        return new Vec3(0, this.getBbHeight() / 2, 0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    /** The tether is a part of it. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(0.5);
        NickelBlaze master = this.isThrown() ? null : this.master();
        return master == null ? box : box.minmax(master.getBoundingBox());
    }

    // Saving

    /** Somebody may want their sword back. */
    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && this.state() != State.TEARING;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.master != null) tag.putUUID("Master", this.master);
        if (!this.item().isEmpty()) tag.put("Item", this.item().save(new CompoundTag()));
        if (!this.block().isAir()) tag.put("Block", NbtUtils.writeBlockState(this.block()));
        if (this.origin != null) tag.put("Origin", NbtUtils.writeBlockPos(this.origin));
        tag.putBoolean("Thrown", this.isThrown());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Master")) this.master = tag.getUUID("Master");
        if (tag.contains("Item")) this.setItem(ItemStack.of(tag.getCompound("Item")));
        if (tag.contains("Block")) this.entityData.set(BLOCK, NbtUtils.readBlockState(this.level().holderLookup(Registries.BLOCK), tag.getCompound("Block")));
        this.origin = Game.readBlockPos(tag, "Origin");
        this.setState(tag.getBoolean("Thrown") ? State.THROWN : State.PULLED);
        this.goal = this.center();
        // One that knows neither what it is nor whose has no reason to be here.
        if (this.item().isEmpty() && this.block().isAir()) this.discard();
    }
}
