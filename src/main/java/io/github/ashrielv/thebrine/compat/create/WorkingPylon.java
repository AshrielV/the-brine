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
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.hood.HoodNetworks;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Blower;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.ChargeTurret;
import io.github.ashrielv.thebrine.metal.ChimeAura;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.DiscPlayer;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.Fencer;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.GoldAura;
import io.github.ashrielv.thebrine.metal.GoldTender;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.metal.Plating;
import io.github.ashrielv.thebrine.metal.PlatinumDrill;
import io.github.ashrielv.thebrine.metal.PlatinumTurret;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.SilverTurret;
import io.github.ashrielv.thebrine.metal.SoulAura;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.metal.Thrift;
import io.github.ashrielv.thebrine.metal.TinCry;
import io.github.ashrielv.thebrine.metal.Turret;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.Guest;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntSupplier;
import io.github.ashrielv.thebrine.hood.Port;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;

/** A pylon whose blaze works while there is a redstone signal, and gets more done if there is molten metal of its kind, or lava, coming in from below. */
public class WorkingPylon extends SmartBlockEntity implements Pylon.Holder, TransformableBlockEntity, Clearable, Thrift.Own, IHaveGoggleInformation, Tunable.Holder {
    private static final String TANK = "Tank", BURNING = "Burning", JOB = "Job", POWER = "Power", PRISM = "Prism", SETTINGS = "Settings";
    private static final int CAPACITY = 1000;
    /** How long each of the meals from {@link Config#PYLON_FUEL} lasts. */
    private static final int MEAL = 100;
    /** For how long the cage stays open after there is nothing left to do. */
    private static final int LINGER = 12;
    /** Ticks between two looks at what the others have chosen for laser crafting. */
    private static final int AGREES = 5;
    /** Nobody has used that panel yet. */
    private static final int UNTOUCHED = -1;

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
    /** Whether there is a prism on top of it, or a hood that leads to one, and what the panel for its cage and the one for the prism say, as there is only one of them at a time. */
    private boolean prism;
    private final int[] settings = {UNTOUCHED, UNTOUCHED};
    private final RedstoneInput input = new RedstoneInput(() -> this.level == null ? 0 : this.level.getBestNeighborSignal(this.worldPosition));
    /** What the panel and the window have said when all pylons in the network of its hood have agreed on that the last time, and which network that was. */
    private int agreed = UNTOUCHED;
    @Nullable
    private CompoundTag agreedWishes;
    @Nullable
    private UUID agreedWith;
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

    /** Whether a click with this is about the pylon, and not about a panel that it hits by chance. */
    boolean isForPylon(ItemStack stack) {
        return this.isFuel(stack) || Soul.isEgg(stack);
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
        this.pylon.setPower(PrismOrders.power(this.pylon));
        if (!this.tank.isEmpty() && !this.burns(this.tank.getFluid())) this.tank.setFluid(FluidStack.EMPTY);
        this.burning = 0;
        Arrays.fill(this.settings, UNTOUCHED);
        this.arrangePanel();
        this.removeBehaviour(FilteringBehaviour.TYPE);
        if (job instanceof TinGatherer) this.attachBehaviourLate(new FilteringBehaviour(this, new Plaque()) {
            /** In a prism it does not gather anything. */
            @Override
            public boolean isActive() {
                return !WorkingPylon.this.prism && super.isActive();
            }

            @Override
            public boolean bypassesInput(ItemStack held) {
                return super.bypassesInput(held) || WorkingPylon.this.isForPylon(held);
            }

            /** Deployers click again with the bucket that they have just emptied. */
            @Override
            public boolean mayInteract(Player player) {
                return super.mayInteract(player) && !(player instanceof FakePlayer && player.getMainHandItem().is(Items.BUCKET));
            }
        });
    }

    // The panel

    /** The one for what the blaze does in its cage, or for what it does in the prism. If it has nothing to choose from there, there is none. */
    private void arrangePanel() {
        this.removeBehaviour(ScrollValueBehaviour.TYPE);
        ScrollValueBehaviour panel = this.prism ? this.prismPanel() : this.jobPanel();
        if (panel == null) return;
        int before = this.settings[this.prism ? 1 : 0];
        if (before != UNTOUCHED) panel.value = before;
        this.attachBehaviourLate(panel);
    }

    /** Somebody has put a prism on top of it, or has taken that down. What the other panel said is not forgotten. */
    private void setPrism(boolean prism) {
        if (this.prism == prism) return;
        this.noteSetting();
        this.prism = prism;
        this.arrangePanel();
    }

    boolean hasPrism() {
        return this.prism;
    }

    private void noteSetting() {
        ScrollValueBehaviour panel = this.getBehaviour(ScrollValueBehaviour.TYPE);
        if (panel != null) this.settings[this.prism ? 1 : 0] = panel.getValue();
    }

    @Nullable
    private ScrollValueBehaviour jobPanel() {
        PylonJob job = this.pylon.job();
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
        if (job instanceof Bastion) panel = this.shieldPanel();
        if (job instanceof InvarMason mason) panel = new MasonPanel(Component.translatable("the_brine.pylon.schematic"), this, mason::open);
        return panel;
    }

    private ScrollValueBehaviour shieldPanel() {
        ScrollValueBehaviour panel = new Options<>(ShieldMode.class, Component.translatable("the_brine.pylon.blocks"), this);
        if (!SubLevels.isLoaded()) panel.between(0, ShieldMode.ENTITIES.ordinal());
        return panel;
    }

    @Nullable
    private ScrollValueBehaviour prismPanel() {
        return switch (this.pylon.power()) {
            case GoldAura aura -> new Options<>(AidMode.class, Component.translatable("the_brine.pylon.helps"), this);
            case SoulAura aura -> new Options<>(CircleMode.class, Component.translatable("the_brine.prism.works_for"), this);
            case ChimeAura aura -> new Options<>(CircleMode.class, Component.translatable("the_brine.prism.works_for"), this);
            case TinCry cry -> {
                ScrollValueBehaviour panel = new Options<>(TargetMode.class, Component.translatable("the_brine.pylon.targets"), this);
                yield panel.between(0, TargetMode.ALL.ordinal());
            }
            case PlatinumDrill drill -> new Options<>(DropMode.class, Component.translatable("the_brine.prism.drops"), this);
            case ElectrumGate gate -> new Options<>(SwapMode.class, Component.translatable("the_brine.prism.takes"), this);
            case Bulwark bulwark -> this.shieldPanel();
            case Gale gale -> new Slider(Component.translatable("the_brine.prism.wind"), this, () -> Gale.RANGE, gale::might, false, 8, " m", Gale.RANGE);
            case MithrilDash dash -> new Slider(Component.translatable("the_brine.prism.distance"), this, this.byFuel(MithrilDash.RANGE, MithrilDash.FUELED_RANGE), dash::might, true, 16, " m", MithrilDash.FUELED_RANGE);
            case ZincBeam beam -> new Slider(Component.translatable("the_brine.prism.distance"), this, () -> ZincBeam.FUELED_RANGE * beam.might(), () -> 1, true, 8, " m", 16);
            case InvarEtcher etcher -> new MasonPanel(Component.translatable("the_brine.prism.invar"), this, etcher::open);
            case NickelTether tether -> new Slider(Component.translatable("the_brine.prism.distance"), this, () -> PrismOrders.most(tether, this.pylon.isFueled()), () -> 1, true, 16, " m", 8);
            case null, default -> null;
        };
    }

    /** One of these two numbers, as long as it lasts. */
    private IntSupplier byFuel(int usual, int fueled) {
        return () -> this.pylon.isFueled() ? fueled : usual;
    }

    /** What the panel for its job says, also if it is not there at the moment. */
    <E extends Enum<E>> E setting(Class<E> options) {
        return this.setting(false, options);
    }

    private <E extends Enum<E>> E setting(boolean prism, Class<E> options) {
        E[] all = options.getEnumConstants();
        return all[Math.clamp(this.value(prism), 0, all.length - 1)];
    }

    private int value(boolean prism) {
        ScrollValueBehaviour panel = this.prism == prism ? this.getBehaviour(ScrollValueBehaviour.TYPE) : null;
        return panel != null ? panel.getValue() : Math.max(this.settings[prism ? 1 : 0], 0);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        // That depends on who is in here.
    }

    // Working

    @Override
    public void tick() {
        super.tick();
        BlockPos chamber = this.level == null ? null : BlazePrism.on(this.level, this.worldPosition, this.getBlockState());
        this.pylon.plug(chamber != null && this.level.getBlockEntity(chamber) instanceof PrismEntity prism && prism.sink() != null);
        if (this.level instanceof ServerLevel server) this.work(server);
        else if (this.level != null) this.pylon.watch();
    }

    private void work(ServerLevel level) {
        if (this.pylon.soul() == null) return;
        PylonJob job = this.pylon.job();
        // It needs some room to work, and a redstone signal. While it is idle it burns nothing.
        BlockPos chamber = BlazePrism.on(level, this.worldPosition, this.getBlockState());
        HoodEntity hood = chamber != null ? null : BlazeHood.at(level, this.worldPosition, this.getBlockState());
        Port goal = hood == null ? null : hood.route(level);
        // Where the prism points to, whether that is right up here or at the end of a pipe.
        CombineratorEntity sink = chamber != null ? level.getBlockEntity(chamber) instanceof PrismEntity own ? own.sink() : null : goal instanceof PrismEntity other ? other.sink() : null;
        boolean ready = sink != null && !sink.accepts(HoodEntity.kind(this.pylon.soul())) ? false : chamber != null && sink != null ? sink.wants(level, 0) : hood != null ? goal != null && goal.wants(level, 0) : chamber == null || !(this.pylon.power() instanceof PrismPower power) || power.isReady();
        boolean free = !this.pylon.lookUp(level), signal = this.input.get() > 0, active = free && signal && ready, fueled = active && this.burn(), busy = active;
        if (signal && !this.signaled && !free) this.pylon.complain(level);
        this.signaled = signal;
        if (job instanceof SilverTurret turret) {
            turret.setEveryone(this.setting(SilverMode.class) == SilverMode.ALL);
            turret.setNever(this.setting(SilverMode.class) == SilverMode.NEVER);
        } else if (job instanceof Turret turret) turret.setEveryone(this.setting(TargetMode.class) != TargetMode.HOSTILE);
        if (job instanceof LeadTurret turret) turret.setAlways(this.setting(TargetMode.class) == TargetMode.ALWAYS);
        if (job instanceof GoldTender tender) tender.setEveryone(this.setting(AidMode.class) == AidMode.EVERYONE);
        if (job instanceof Patrol patrol) patrol.setEveryone(this.setting(FearMode.class) == FearMode.ALL);
        if (job instanceof Fencer fencer) fencer.setFriends(this.setting(CleanseMode.class).ordinal());
        if (job instanceof Blower blower) blower.setSignal(this.input.get());
        if (job instanceof Blower blower) blower.set(this.setting(BlowMode.class) == BlowMode.PULL, AllConfigs.server().kinetics.fanPushDistance.get(), AllConfigs.server().kinetics.fanPullDistance.get());
        if (job instanceof Plating plating) plating.setFills(this.setting(FillMode.class) == FillMode.REPLACE);
        if (job instanceof DiscPlayer player) player.setEndless(this.setting(PlayMode.class) == PlayMode.LOOP);
        if (job instanceof Cupbearers bearers) bearers.setMode(Cupbearers.Mode.values()[this.setting(SelectionMode.class).ordinal()]);
        if (job instanceof Bastion bastion) bastion.setMode(Bastion.Mode.values()[this.setting(ShieldMode.class).ordinal()]);
        if (this.prism != (chamber != null || hood != null)) {
            this.setPrism(!this.prism);
            this.notifyUpdate();
        }
        if (sink != null && sink.accepts(HoodEntity.kind(this.pylon.soul())) && sink.council(level, 0) instanceof CombineratorEntity council) {
            this.agree(level, council.agreement(level), council.network());
            // So that it is still the same without that.
            if (hood != null && hood.agreement(level) instanceof HoodNetworks.Network own && council.agreement(level) instanceof HoodNetworks.Network all) {
                if (all.value() >= 0) own.setValue(all.value());
                if (all.wishes() != null) own.setWishes(all.wishes());
            }
        } else if (hood != null) this.agree(level, hood.agreement(level), hood.network());
        if (!free) chamber = null;
        PrismOrders.instruct(this.pylon.power(), this.value(true), this.input.get(), fueled);
        if (hood != null) busy = this.sink(level, hood, goal, free, active, fueled);
        else if (chamber != null || this.pylon.ascent().isAway()) busy = this.ascend(level, chamber, sink, free, active, fueled);
        else {
            if (this.pylon.power() != null) this.pylon.power().pause(level, free);
            if (job != null) busy = active ? job.work(level, fueled) : job.pause(level, free) && free;
        }
        if (fueled && !this.pylon.isFueled()) level.playSound(null, this.worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.7F, 0.7F);
        this.pylon.announce(fueled);
        this.idle = fueled || busy ? 0 : this.idle + 1;
        boolean open = free && !this.pylon.isShut(level) && !(chamber != null && this.pylon.staysHome()) && (this.pylon.isKeptOpen() || this.idle < LINGER && (fueled || busy || this.getBlockState().getValue(BlazePylon.OPEN)));
        BlockState state = this.getBlockState();
        if (state.getValue(BlazePylon.OPEN) != open) BlazePylon.move(level, this.worldPosition, state, state.setValue(BlazePylon.OPEN, open));
    }

    /**
     * Up into the prism instead of its usual job, and back down when it is done there.
     *
     * @param chamber where that prism is, or null if it is gone
     * @param sink    the combinerator that it points into, or null. Then that gets all of it
     */
    private boolean ascend(ServerLevel level, @Nullable BlockPos chamber, @Nullable CombineratorEntity sink, boolean free, boolean active, boolean fueled) {
        PylonJob job = this.pylon.job(), power = this.pylon.power();
        Ascent ascent = this.pylon.ascent();
        if (!free) ascent.cancel();
        // Whatever it has begun down here comes to an end first.
        boolean ending = job != null && job.pause(level, free) && free, wanted = chamber != null && active, acts = false;
        if (power instanceof PrismPower one) one.look(level, sink != null ? null : chamber);
        if (power != null) acts = sink == null && wanted && ascent.isThere() ? power.work(level, fueled) : power.pause(level, free) && chamber != null;
        // Its cage has to be open.
        ascent.go((wanted && !ending || acts) && (this.getBlockState().getValue(BlazePylon.OPEN) || this.pylon.staysHome()) && free);
        if (chamber != null) BlazePrism.light(level, chamber, ascent.isLit());
        if (chamber != null && sink != null) sink.support(level, this.pylon, this.value(true), this.input.get(), active && ascent.isThere(), fueled, true, 0);
        return ending || wanted || acts || ascent.isAway();
    }

    /**
     * Into a hood instead of its usual job. What it does in the prism is up to {@link Guest}.
     *
     * @param goal the prism that the pipe leads to, or null if there is none
     */
    private boolean sink(ServerLevel level, HoodEntity hood, @Nullable Port goal, boolean free, boolean active, boolean fueled) {
        PylonJob job = this.pylon.job(), power = this.pylon.power();
        Ascent ascent = this.pylon.ascent();
        if (!free) ascent.cancel();
        boolean ending = job != null && job.pause(level, free) && free;
        if (power instanceof PrismPower one) one.look(level, null);
        if (power != null) power.pause(level, free);
        ascent.go(active && !ending && this.getBlockState().getValue(BlazePylon.OPEN) && free);
        boolean gone = active && ascent.ticks() >= Ascent.HEAD;
        if (goal != null) goal.support(level, this.pylon, this.value(true), this.input.get(), gone, fueled, false, 0);
        return ending || active || ascent.isAway();
    }

    /** All panels in the network of a hood, or behind a combinerator, say the same. Whoever has touched one of them the last is right. */
    private void agree(ServerLevel level, @Nullable HoodNetworks.Network network, @Nullable UUID id) {
        if (network == null || !Objects.equals(this.agreedWith, id)) {
            this.agreed = UNTOUCHED;
            this.agreedWishes = null;
            this.agreedWith = network == null ? null : id;
            if (network == null) return;
        }
        ScrollValueBehaviour panel = this.getBehaviour(ScrollValueBehaviour.TYPE);
        if (panel != null && !(this.pylon.power() instanceof Etcher)) {
            int own = panel.getValue();
            if (network.value() < 0 || this.agreed != UNTOUCHED && own != this.agreed) network.setValue(own);
            else if (network.value() != own) panel.setValue(network.value());
            this.agreed = network.value();
        }
        if (!(this.pylon.power() instanceof Etcher etcher) || (level.getGameTime() + this.worldPosition.hashCode()) % AGREES != 0) return;
        CompoundTag own = etcher.wishes(level.registryAccess());
        if (network.wishes() == null || this.agreedWishes != null && !own.equals(this.agreedWishes)) network.setWishes(own);
        else if (!network.wishes().equals(own)) etcher.setWishes(network.wishes(), level.registryAccess());
        this.agreedWishes = network.wishes();
    }

    // For other mods

    /** What somebody has chosen for how far it reaches in a prism, in blocks, or what the panel says otherwise. */
    public int prismSetting() {
        return this.value(true);
    }

    /** As if somebody had chosen that at the panel for the prism, also if that is not there at the moment. */
    public void setPrismSetting(int value) {
        ScrollValueBehaviour panel = this.prism ? this.getBehaviour(ScrollValueBehaviour.TYPE) : null;
        this.settings[1] = value;
        if (panel != null) panel.setValue(value);
        this.notifyUpdate();
    }

    /** The redstone signal into the pylon. */
    public RedstoneInput input() {
        return this.input;
    }

    @Override
    public List<Tunable> tunables() {
        List<Tunable> all = new ArrayList<>(List.of(Dial.signal("pylon_signal", this.input)));
        int most = PrismOrders.most(this.pylon.power(), this.pylon.isFueled()), worth = PrismOrders.worth(this.pylon.power());
        if (most > 0) all.add(new Dial(TheBrine.id("prism_distance"), 0, most * worth, () -> this.prismSetting() == Slider.REDSTONE ? Slider.REDSTONE : this.prismSetting() * worth, value -> this.setPrismSetting(value == Slider.REDSTONE ? value : value / worth), this.input,
                () -> PrismOrders.distance(this.prismSetting(), PrismOrders.most(this.pylon.power(), this.pylon.isFueled()), this.input.get()) * worth, " m"));
        if (this.pylon.power() instanceof Gale) all.add(new Dial(TheBrine.id("prism_wind"), 0, Gale.RPM, () -> Gale.RPM, null, this.input, () -> Gale.RPM * this.input.get() / (double) Tunable.STRONGEST, " RPM"));
        if (this.pylon.job() instanceof Blower) all.add(new Dial(TheBrine.id("pylon_wind"), 0, Gale.RPM, () -> Gale.RPM, null, this.input, () -> Gale.RPM * this.input.get() / (double) Tunable.STRONGEST, " RPM"));
        if (this.pylon.job() instanceof LeadTurret turret) {
            int force = (int) Math.round((this.pylon.isFueled() ? Config.PYLON_GYROSCOPE_FUELED : Config.PYLON_GYROSCOPE).get());
            all.add(new Dial(TheBrine.id("pylon_gyroscope"), 0, force, () -> force, null, turret.input(), () -> force * turret.input().get() / (double) Tunable.STRONGEST, " pN m"));
        }
        return all;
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
    public int drink(int amount) {
        return this.tank.drain(amount, IFluidHandler.FluidAction.EXECUTE).getAmount();
    }

    @Override
    public boolean hasFuel() {
        return this.burning > 0 || !this.tank.isEmpty();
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
        int before = tooltip.size();
        boolean said = this.explain(tooltip);
        Goggles.wrap(tooltip, before);
        return said;
    }

    private boolean explain(List<Component> tooltip) {
        if (this.level != null && BlazePrism.on(this.level, this.worldPosition, this.getBlockState()) instanceof BlockPos chamber) return this.level.getBlockEntity(chamber) instanceof PrismEntity prism && prism.sink() != null ? PrismNotes.feeds(prism, prism.sink(), tooltip) : PrismNotes.add(this.level, this.pylon.power(), tooltip);
        HoodEntity hood = this.level == null ? null : BlazeHood.at(this.level, this.worldPosition, this.getBlockState());
        if (hood != null) return SeenHood.add(hood, tooltip);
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
        this.noteSetting();
        tag.putIntArray(SETTINGS, this.settings);
        // Clients need this even if there is none.
        tag.putBoolean(PRISM, this.prism);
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
        int[] settings = tag.getIntArray(SETTINGS);
        boolean known = settings.length == this.settings.length;
        if (known) System.arraycopy(settings, 0, this.settings, 0, settings.length);
        if (this.prism != tag.getBoolean(PRISM)) {
            this.prism = !this.prism;
            this.arrangePanel();
        }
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
