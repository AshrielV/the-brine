package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import com.simibubi.create.infrastructure.config.AllConfigs;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Blower;
import io.github.ashrielv.thebrine.metal.ChargeTurret;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.DiscPlayer;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Fencer;
import io.github.ashrielv.thebrine.metal.GoldAura;
import io.github.ashrielv.thebrine.metal.GoldTender;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.metal.Plating;
import io.github.ashrielv.thebrine.metal.PlatinumTurret;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.metal.Thrift;
import io.github.ashrielv.thebrine.metal.SilverTurret;
import io.github.ashrielv.thebrine.metal.Turret;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A pylon whose blaze works while there is a redstone signal, and gets more done if there is molten metal of its kind, or lava, coming in from below. */
public class WorkingPylon extends SmartBlockEntity implements Pylon.Holder, TransformableBlockEntity, Clearable, Thrift.Own, IHaveGoggleInformation {
    private static final String TANK = "Tank", BURNING = "Burning", JOB = "Job", POWER = "Power";
    private static final int CAPACITY = 1000;
    /** How long each of the meals from {@link Config#PYLON_FUEL} lasts. */
    private static final int MEAL = 100;
    /** For how long the cage stays open after there is nothing left to do. */
    private static final int LINGER = 12;

    private final Pylon pylon = new Pylon(this);
    private final FluidTank tank = new FluidTank(CAPACITY, this::burns) {
        @Override
        protected void onContentsChanged() {
            WorkingPylon.this.setChanged();
        }
    };
    /** What others can see of the tank, but not take out. */
    private final IFluidHandler window = new Window(this.tank, false), inlet = new Window(this.tank, true);
    /** For how many more ticks the last meal lasts. */
    private int burning;
    private int idle;
    /** Whether it had a redstone signal the last time. If it is loaded with one, that is nothing new. */
    private boolean signaled = true;

    public WorkingPylon(BlockPos pos, BlockState state) {
        super(Content.PYLON_ENTITY.get(), pos, state);
    }

    public static BlockEntity create(BlockPos pos, BlockState state) {
        return new WorkingPylon(pos, state);
    }

    public static void registerTank(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.PYLON_ENTITY.get(), (entity, side) ->
                entity instanceof WorkingPylon pylon ? side == pylon.pylon.mount().base() ? pylon.inlet : side == null ? pylon.window : null : null);
    }

    @Override
    public Pylon pylon() {
        return this.pylon;
    }

    /** What is in the tank. */
    public FluidStack fuel() {
        return this.tank.getFluid();
    }

    /** Whether the blaze in here is made of this. */
    private boolean burns(FluidStack fluid) {
        Soul soul = this.pylon.soul();
        return soul != null && soul.burns(fluid.getFluid().defaultFluidState());
    }

    /** Whether there is some of what it burns in this. */
    boolean isFuel(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(this::burns).isPresent();
    }

    /** If there is no room for a whole bucket, it stays full, and nothing is spilled either. */
    @Override
    public boolean feed(Player player, InteractionHand hand) {
        if (!this.isFuel(player.getItemInHand(hand))) return this.pylon.job() != null && this.pylon.job().use(player, hand);
        if (!player.level().isClientSide) FluidUtil.interactWithFluidHandler(player, hand, this.inlet);
        return true;
    }

    // Who works here

    /** The panel belongs to the job, so both are new. */
    @Override
    public void changed() {
        if (this.level instanceof ServerLevel server && this.pylon.job() != null) this.pylon.job().end(server);
        Soul soul = this.pylon.soul();
        Metal metal = soul == null ? null : soul.metal();
        PylonJob job = soul == null ? null : metal == null ? new ChargeTurret(this.pylon) : switch (metal) {
            case NICKEL -> new NickelArm(this);
            case PLATINUM -> new PlatinumTurret(this.pylon);
            case LEAD -> new LeadTurret(this.pylon);
            case GOLD -> new GoldTender(this.pylon);
            case COPPER -> new Cupbearers(this.pylon);
            case TIN -> new TinGatherer(this);
            case CONSTANTAN -> new Bastion(this.pylon);
            case URANIUM -> new BurnerReactor(this);
            case ZINC -> new Plating(this.pylon);
            case INVAR -> new InvarMason(this);
            case IRON -> new Stoker(this.pylon);
            case DAWNSTONE -> new EmberCaster(this.pylon);
            case ELECTRUM -> new Dynamo(this.pylon);
            case BRASS -> new DiscPlayer(this.pylon);
            case SILVER -> new SilverTurret(this.pylon);
            case ALUMINUM -> new Blower(this.pylon);
            case BRONZE -> new Patrol(this.pylon);
            case MITHRIL -> new Fencer(this.pylon);
            default -> null;
        };
        this.pylon.setJob(job);
        if (this.level instanceof ServerLevel server && this.pylon.power() != null) this.pylon.power().end(server);
        this.pylon.setPower(metal == null ? null : PrismPower.of(metal, this.pylon));
        if (!this.tank.isEmpty() && !this.burns(this.tank.getFluid())) this.tank.setFluid(FluidStack.EMPTY);
        this.burning = 0;
        this.removeBehaviour(ScrollValueBehaviour.TYPE);
        ScrollValueBehaviour panel = null;
        if (job instanceof NickelArm || job instanceof Cupbearers) panel = new Options<>(SelectionMode.class, CreateLang.translateDirect("logistics.when_multiple_outputs_available"), this);
        if (job instanceof SilverTurret) panel = new Options<>(SilverMode.class, Component.translatable("the_brine.pylon.targets"), this);
        else if (job instanceof Turret) {
            panel = new Options<>(TargetMode.class, Component.translatable("the_brine.pylon.targets"), this);
            if (!(job instanceof LeadTurret)) panel.between(0, TargetMode.ALL.ordinal());
        }
        if (job instanceof GoldTender) panel = new Options<>(AidMode.class, Component.translatable("the_brine.pylon.helps"), this);
        if (job instanceof Patrol) panel = new Options<>(FearMode.class, Component.translatable("the_brine.pylon.scares"), this);
        if (job instanceof Fencer) panel = new Options<>(CleanseMode.class, Component.translatable("the_brine.pylon.cleanses"), this);
        if (job instanceof Blower) panel = new Options<>(BlowMode.class, Component.translatable("the_brine.pylon.blows"), this);
        if (job instanceof Plating) panel = new Options<>(FillMode.class, Component.translatable("the_brine.pylon.fills"), this);
        if (job instanceof DiscPlayer) panel = new Options<>(PlayMode.class, Component.translatable("the_brine.pylon.plays"), this);
        if (job instanceof Bastion) {
            panel = new Options<>(ShieldMode.class, Component.translatable("the_brine.pylon.blocks"), this);
            if (!SubLevels.isLoaded()) panel.between(0, ShieldMode.ENTITIES.ordinal());
        }
        if (job instanceof InvarMason) panel = new MasonPanel(this);
        if (panel != null) this.attachBehaviourLate(panel);
        this.removeBehaviour(FilteringBehaviour.TYPE);
        if (job instanceof TinGatherer) this.attachBehaviourLate(new FilteringBehaviour(this, new Plaque()) {
            @Override
            public boolean bypassesInput(ItemStack held) {
                return super.bypassesInput(held) || WorkingPylon.this.isFuel(held);
            }

            /** Deployers click again with the bucket that they have just emptied. */
            @Override
            public boolean mayInteract(Player player) {
                return super.mayInteract(player) && !(player instanceof FakePlayer && player.getMainHandItem().is(Items.BUCKET));
            }
        });
    }

    /** What the panel says. */
    <E extends Enum<E>> E setting(Class<E> options) {
        ScrollValueBehaviour panel = this.getBehaviour(ScrollValueBehaviour.TYPE);
        E[] all = options.getEnumConstants();
        return all[panel == null ? 0 : Math.clamp(panel.getValue(), 0, all.length - 1)];
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        // That depends on who is in here.
    }

    // Working

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel server) this.work(server);
        else if (this.level != null) this.pylon.watch();
    }

    private void work(ServerLevel level) {
        if (this.pylon.soul() == null) return;
        PylonJob job = this.pylon.job();
        // It needs some room to work, and a redstone signal. While it is idle it burns nothing.
        boolean free = !this.pylon.lookUp(level), signal = level.hasNeighborSignal(this.worldPosition), active = free && signal, fueled = active && this.burn(), busy = active;
        if (signal && !this.signaled && !free) this.pylon.complain(level);
        this.signaled = signal;
        if (job instanceof SilverTurret turret) {
            turret.setEveryone(this.setting(SilverMode.class) == SilverMode.ALL);
            turret.setNever(this.setting(SilverMode.class) == SilverMode.NEVER);
        } else if (job instanceof Turret turret) turret.setEveryone(this.setting(TargetMode.class) != TargetMode.HOSTILE);
        if (job instanceof LeadTurret turret) turret.setAlways(this.setting(TargetMode.class) == TargetMode.ALWAYS);
        if (job instanceof GoldTender tender) tender.setEveryone(this.setting(AidMode.class) == AidMode.EVERYONE);
        if (this.pylon.power() instanceof GoldAura aura) aura.setEveryone(this.setting(AidMode.class) == AidMode.EVERYONE);
        if (job instanceof Patrol patrol) patrol.setEveryone(this.setting(FearMode.class) == FearMode.ALL);
        if (job instanceof Fencer fencer) fencer.setFriends(this.setting(CleanseMode.class).ordinal());
        if (job instanceof Blower blower) blower.setSignal(level.getBestNeighborSignal(this.worldPosition));
        if (job instanceof Blower blower) blower.set(this.setting(BlowMode.class) == BlowMode.PULL, AllConfigs.server().kinetics.fanPushDistance.get(), AllConfigs.server().kinetics.fanPullDistance.get());
        if (job instanceof Plating plating) plating.setFills(this.setting(FillMode.class) == FillMode.REPLACE);
        if (job instanceof DiscPlayer player) player.setEndless(this.setting(PlayMode.class) == PlayMode.LOOP);
        if (job instanceof Cupbearers bearers) bearers.setMode(Cupbearers.Mode.values()[this.setting(SelectionMode.class).ordinal()]);
        if (job instanceof Bastion bastion) bastion.setMode(Bastion.Mode.values()[this.setting(ShieldMode.class).ordinal()]);
        BlockPos chamber = free ? BlazePrism.on(level, this.worldPosition, this.getBlockState()) : null;
        if (chamber != null || this.pylon.ascent().isAway()) busy = this.ascend(level, chamber, free, active, fueled);
        else {
            if (this.pylon.power() != null) this.pylon.power().pause(level, free);
            if (job != null) busy = active ? job.work(level, fueled) : job.pause(level, free) && free;
        }
        if (fueled && !this.pylon.isFueled()) level.playSound(null, this.worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.7F, 0.7F);
        this.pylon.announce(fueled);
        this.idle = fueled || busy ? 0 : this.idle + 1;
        boolean open = free && !this.pylon.isShut(level) && (this.pylon.isKeptOpen() || this.idle < LINGER && (fueled || busy || this.getBlockState().getValue(BlazePylon.OPEN)));
        BlockState state = this.getBlockState();
        if (state.getValue(BlazePylon.OPEN) != open) BlazePylon.move(level, this.worldPosition, state, state.setValue(BlazePylon.OPEN, open));
    }

    /**
     * Up into the prism instead of its usual job, and back down when it is done there.
     *
     * @param chamber where that prism is, or null if it is gone
     */
    private boolean ascend(ServerLevel level, @Nullable BlockPos chamber, boolean free, boolean active, boolean fueled) {
        PylonJob job = this.pylon.job(), power = this.pylon.power();
        Ascent ascent = this.pylon.ascent();
        if (!free) ascent.cancel();
        // Whatever it has begun down here comes to an end first.
        boolean ending = job != null && job.pause(level, free) && free, wanted = chamber != null && active, acts = false;
        if (power instanceof PrismPower one) one.look(level, chamber);
        if (power != null) acts = wanted && ascent.isThere() ? power.work(level, fueled) : power.pause(level, free) && chamber != null;
        // Its cage has to be open.
        ascent.go((wanted && !ending || acts) && this.getBlockState().getValue(BlazePylon.OPEN) && free);
        if (chamber != null) BlazePrism.light(level, chamber, ascent.isLit());
        return ending || wanted || acts || ascent.isAway();
    }

    /** Takes a sip every few seconds. Returns whether there is something burning. */
    private boolean burn() {
        if (this.burning > 0) {
            if (!Thrift.rests(this)) this.burning--;
            return true;
        }
        int meal = Config.PYLON_FUEL.get(), drunk = this.tank.drain(meal, IFluidHandler.FluidAction.EXECUTE).getAmount();
        if (drunk <= 0) return false;
        this.burning = Math.max(MEAL * drunk / meal, 1) - 1;
        return true;
    }

    @Override
    public void destroyed() {
        if (this.level instanceof ServerLevel server && this.pylon.job() != null) this.pylon.job().end(server);
        if (this.level instanceof ServerLevel server && this.pylon.power() != null) this.pylon.power().end(server);
        this.destroy();
    }

    /** Whoever moves it, such as Sable, has a copy of everything already, and there should not be two of what the rods carry. */
    @Override
    public void clearContent() {
        if (this.pylon.job() != null) this.pylon.job().forgetLoads();
        if (this.pylon.power() != null) this.pylon.power().forgetLoads();
    }

    /** Create turns and moves it, and with it all the places that it reaches for. */
    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        if (this.pylon.job() instanceof NickelArm arm) arm.transform(transform);
        else if (this.pylon.job() instanceof InvarMason mason) mason.transform(transform);
        else if (this.pylon.job() != null) this.pylon.job().turn(transform::applyWithoutOffset);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (this.pylon.job() instanceof LeadTurret turret) return GyroNotes.add(turret, tooltip);
        if (!(this.pylon.job() instanceof Patrol patrol)) return false;
        PatrolNotes.add(patrol, tooltip);
        return true;
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.pylon.save(tag);
        if (clientPacket) this.pylon.saveLook(tag);
        if (this.burning > 0) tag.putInt(BURNING, this.burning);
        tag.put(TANK, this.tank.writeToNBT(registries, new CompoundTag()));
        save(this.pylon.job(), JOB, tag, registries, clientPacket);
        save(this.pylon.power(), POWER, tag, registries, clientPacket);
    }

    private static void save(@Nullable PylonJob job, String key, CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (job == null) return;
        CompoundTag saved = new CompoundTag();
        if (clientPacket) job.saveShown(saved, registries);
        else job.save(saved, registries);
        tag.put(key, saved);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        // Only then is there a panel that can be read as well.
        this.pylon.load(tag);
        super.read(tag, registries, clientPacket);
        this.tank.readFromNBT(registries, tag.getCompound(TANK));
        this.burning = tag.getInt(BURNING);
        if (this.pylon.job() != null) this.pylon.job().load(tag.getCompound(JOB), registries);
        if (this.pylon.power() != null) this.pylon.power().load(tag.getCompound(POWER), registries);
        if (clientPacket) this.pylon.loadLook(tag);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        this.pylon.take(input.get(Content.SOUL.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        this.pylon.give(builder);
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(CompoundTag tag) {
        Pylon.forget(tag);
    }

    /** Fluid only goes in. */
    private record Window(FluidTank tank, boolean open) implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return this.tank.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return this.tank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return this.open && this.tank.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return this.open ? this.tank.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
