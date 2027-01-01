package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.api.TargetLink;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.hood.HoodNetworks;
import io.github.ashrielv.thebrine.kindle.Kindling;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import io.github.ashrielv.thebrine.hood.Member;
import io.github.ashrielv.thebrine.compat.create.Goggles;

/** What a link knows: its tether, the prism that it is on, and what that should be pointed at. Or it is on a seeker, and says what that should look for, and for which tether. */
public class LinkEntity extends SmartBlockEntity implements IHaveGoggleInformation, TargetLink {
    private static final String TETHER = "Tether", METAL = "Metal", FUELED = "Fueled", MIGHT = "Might", ATTACK = "Attack", REACH = "Reach", WHY = "Why", ARC = "Arc", SPEED = "Speed", SEEKING = "Seeking", ARM = "Arm", HELM = "Helm", PRISM = "Prism", SPARED = "Spared", ONLY = "Only";
    /** Nobody that a tether could do something with is in the pylon. */
    private static final int NOBODY = -2, ORDINARY = -1;
    /** There is no prism at all, but a foolglass. */
    private static final int GLASS = -3;
    private static final int PACE = 5;

    /** Why it does not work, if it does not. */
    enum Trouble {
        NONE,
        /** Nobody has clicked on a tether with it. */
        LOST,
        /** It is somewhere else than on a prism on top of its tether, or that tether is not on top of the seeker. */
        PLACE,
        /** That one already has another link. */
        TAKEN,
        /** The prism of its network belongs to another one by now. */
        CLAIMED,
        /** A combinerator has that prism, and no hoods can have it besides that. */
        COMBINED,
        /** It is for a combinerator, and nobody needs a link to one of these any more. */
        HUB,
        /** It is at one of the ends of a seeker. */
        SIDE,
        /** The hood that it is on has nobody below it, so it has no network. */
        HOOD
    }

    @Nullable
    private UUID tether;
    /** The helm that it belongs to instead. Then it is on the side of a tether. */
    @Nullable
    private UUID helm;
    /** The prism that the network of its hood should lead to. Then it does nothing else. */
    @Nullable
    private UUID prism;
    private Trouble trouble = Trouble.LOST;
    private int metal = NOBODY;
    /** How many blazes a combinerator has made into that one. */
    private int might = 1;
    /** What the glass that it is on and the one next to that tell it: degrees and blocks per second, or less than 0. */
    private float arc = -1, speed = -1;
    private boolean fueled;
    /** Whether it is on a seeker, and how far away from that the prism is at the end, in blocks. */
    private boolean seeking;
    private int arm;
    /** Whether somebody has just put it down, and whether the seeker has changed its panel because of that. */
    private boolean fresh, locks;
    private AttackMode attack = AttackMode.HOSTILE;
    private ReachMode reach = ReachMode.WORLD;
    private Purpose purpose = Purpose.NONE;
    private Bans bans = Bans.NOBODY;
    private FilteringBehaviour filter;
    /** What has been in the lower slot the last time, and what that means. */
    private ItemStack sifted = ItemStack.EMPTY;
    private Sieve sieve = Sieve.NOTHING;

    public LinkEntity(BlockPos pos, BlockState state) {
        super(TetherParts.LINK_ENTITY.get(), pos, state);
    }

    @Nullable
    UUID tether() {
        return this.tether;
    }

    @Nullable
    UUID helm() {
        return this.helm;
    }

    Purpose purpose() {
        return this.purpose;
    }

    /** What it should look for, or null if there is nothing. */
    @Nullable
    Quarry quarry() {
        return !this.purpose.attacks().isEmpty() ? this.purpose.attacks().contains(this.attack) ? this.attack : this.purpose.attacks().getFirst()
                : !this.purpose.reaches().isEmpty() ? this.purpose.reaches().contains(this.reach) ? this.reach : this.purpose.reaches().getFirst() : null;
    }

    /** What is in the lower slot, as long as it is about something that matters. */
    Sieve sieve() {
        ItemStack stack = this.filter.getFilter();
        if (this.level != null && !ItemStack.matches(stack, this.sifted)) {
            this.sifted = stack.copy();
            this.sieve = Sieve.of(this.level, stack);
        }
        Sieve sieve = this.sieve.only(this.purpose.filter());
        Quarry quarry = this.quarry();
        return quarry == null ? sieve : sieve.about(quarry);
    }

    // The panel

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        this.filter = new FilteringBehaviour(this, new LinkSlot(false)) {
            @Override
            public MutableComponent getLabel() {
                return Component.translatable("the_brine.link.filter");
            }

            /** It is about one thing, and not about how many of them. */
            @Override
            public boolean isCountVisible() {
                return false;
            }
        };
        this.filter.withPredicate(stack -> this.level != null && (Sieve.isList(stack) || Sieve.of(this.level, stack).fits(this.purpose.filter())));
        this.filter.onlyActiveWhen(() -> !this.purpose.filter().isEmpty());
        behaviours.add(this.filter);
    }

    private void arrange() {
        Purpose now = this.metal == NOBODY ? Purpose.NONE : this.metal == GLASS ? Purpose.GLASS : Purpose.of(this.metal == ORDINARY ? null : Metal.values()[this.metal], this.fueled, this.might);
        if (this.seeking) now = this.trouble == Trouble.NONE ? Purpose.seeking(now, this.arm) : Purpose.NONE;
        if (now.equals(this.purpose)) return;
        this.purpose = now;
        this.arrangePanel();
    }

    private void arrangePanel() {
        this.removeBehaviour(ScrollValueBehaviour.TYPE);
        if (this.purpose.attacks().size() > 1) {
            Choice<AttackMode> panel = new Choice<>(AttackMode.class, this.purpose.attacks(), Component.translatable("the_brine.link.attacks"), this, new LinkSlot(true), false).set(this.attack);
            panel.withCallback(value -> this.attack = panel.get());
            this.attachBehaviourLate(panel);
        } else if (this.purpose.reaches().size() > 1) {
            Choice<ReachMode> panel = new Choice<>(ReachMode.class, this.purpose.reaches(), Component.translatable("the_brine.link.reaches"), this, new LinkSlot(true), false).set(this.reach);
            panel.withCallback(value -> this.reach = panel.get());
            this.attachBehaviourLate(panel);
        }
    }

    /** For tests and the like: as if somebody had chosen that. */
    public void choose(AttackMode mode) {
        this.attack = mode;
        this.arrangePanel();
        this.notifyUpdate();
    }

    public void choose(ReachMode mode) {
        this.reach = mode;
        this.arrangePanel();
        this.notifyUpdate();
    }

    public boolean filter(ItemStack stack) {
        return this.filter.setFilter(stack);
    }

    // For other mods

    Bans bans() {
        return this.bans;
    }

    private void setBans(Set<UUID> spared, @Nullable UUID only) {
        this.bans = new Bans(Set.copyOf(spared), only);
        this.setChanged();
    }

    @Override
    public Set<UUID> sparedShips() {
        return this.bans.spared();
    }

    @Override
    public void spareShips(Collection<UUID> ships) {
        this.setBans(new HashSet<>(ships), this.bans.only());
    }

    @Override
    @Nullable
    public UUID onlyShip() {
        return this.bans.only();
    }

    @Override
    public void setOnlyShip(@Nullable UUID ship) {
        this.setBans(this.bans.spared(), ship);
    }

    private List<? extends Enum<?>> choices() {
        return this.purpose.attacks().isEmpty() ? this.purpose.reaches() : this.purpose.attacks();
    }

    private static String name(Enum<?> one) {
        return one.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public List<String> targetChoices() {
        return this.choices().stream().map(LinkEntity::name).toList();
    }

    @Override
    public String targets() {
        return this.quarry() instanceof Enum<?> one ? name(one) : "";
    }

    @Override
    public boolean setTargets(String targets) {
        for (Enum<?> one : this.choices()) {
            if (!name(one).equals(targets)) continue;
            if (one instanceof AttackMode mode) this.choose(mode);
            else if (one instanceof ReachMode mode) this.choose(mode);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack targetFilter() {
        return this.filter.getFilter().copy();
    }

    @Override
    public boolean setTargetFilter(ItemStack filter) {
        return this.filter(filter);
    }

    @Nullable
    private TetherEntity holder() {
        return this.tether != null && this.level instanceof ServerLevel server && HolderEntity.find(server, this.tether) instanceof TetherEntity tether ? tether : null;
    }

    @Override
    public boolean firesByItself() {
        TetherEntity tether = this.holder();
        return tether != null && tether.control() == ControlMode.AUTO && tether.fire() == FireMode.AUTO;
    }

    @Override
    public boolean setFiresByItself(boolean fires) {
        TetherEntity tether = this.holder();
        if (tether != null) tether.choose(tether.control(), fires ? FireMode.AUTO : FireMode.NONE);
        return tether != null;
    }

    // Its tether

    /** The pylon of the prism that it is on, or whoever comes there through a pipe, or null. */
    @Nullable
    Pylon pylon() {
        if (this.level == null) return null;
        PrismEntity prism = PrismEntity.at(this.level, TetherLink.behind(this.worldPosition, this.getBlockState()));
        return prism == null ? null : prism.pylon();
    }

    /** The foolglass that it is on, or null. */
    @Nullable
    private GlassEntity glass() {
        return this.level != null && this.level.getBlockEntity(TetherLink.behind(this.worldPosition, this.getBlockState())) instanceof GlassEntity glass ? glass : null;
    }

    /** What the tether should point with, or null. */
    @Nullable
    Barrel barrel() {
        GlassEntity glass = this.glass();
        if (glass != null) return glass.captive().isEmpty() ? null : Barrel.of(glass);
        Pylon pylon = this.pylon();
        return pylon == null ? null : Barrel.of(pylon);
    }

    /** The hood or the combinerator that it is on, or null. */
    @Nullable
    private Member hood() {
        return this.level != null && this.level.getBlockEntity(TetherLink.behind(this.worldPosition, this.getBlockState())) instanceof Member hood ? hood : null;
    }

    /** Tells the network of its hood which prism is the right one, for as long as it is there. */
    private Trouble join(ServerLevel level) {
        Member hood = this.hood();
        if (hood == null) return Trouble.PLACE;
        HoodNetworks.Network network = hood.agreement(level);
        if (network == null) return Trouble.HOOD;
        if (HoodNetworks.of(level).isHub(this.prism)) return Trouble.HUB;
        if (HoodNetworks.of(level).isCombined(hood.network(), this.prism)) return Trouble.COMBINED;
        if (network.prism() == null) {
            // Another network has been linked to it since then. It may keep that, until that link is gone.
            if (HoodNetworks.of(level).isTaken(hood.network(), this.prism)) return Trouble.CLAIMED;
            HoodNetworks.of(level).link(hood.network(), this.prism);
        }
        return this.prism.equals(network.prism()) ? Trouble.NONE : Trouble.TAKEN;
    }

    /** Somebody has taken it down. */
    void part(ServerLevel level) {
        if (this.prism != null && this.hood() instanceof Member hood && hood.network() != null) HoodNetworks.of(level).unlink(hood.network(), this.prism);
    }

    /** The tether that it is on, or null. That is only good for one that belongs to a helm. */
    @Nullable
    private TetherEntity side() {
        return this.level != null && this.level.getBlockEntity(TetherLink.behind(this.worldPosition, this.getBlockState())) instanceof TetherEntity tether && tether.mount().top().getAxis() != this.getBlockState().getValue(TetherLink.FACING).getAxis() ? tether : null;
    }

    /** Whether it is where it should be, and knows what it is for. */
    boolean isReady() {
        return !this.isRemoved() && this.trouble == Trouble.NONE;
    }

    /** The seeker that it is on, or null. */
    @Nullable
    SeekerEntity seeker() {
        return this.level != null && this.level.getBlockEntity(TetherLink.behind(this.worldPosition, this.getBlockState())) instanceof SeekerEntity seeker ? seeker : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel server && (server.getGameTime() + this.worldPosition.hashCode()) % PACE == 0) this.look(server);
        else if (this.level != null && this.level.isClientSide) this.spark(this.level);
    }

    /** The tip of its antenna throws the same sparks as a sparkling, and as many as one that runs while it gives a signal. Then it also burns. */
    private void spark(Level level) {
        BlockState state = this.getBlockState();
        if (!state.getValue(TetherLink.LINKED)) return;
        RandomSource random = level.random;
        boolean powered = state.getValue(TetherLink.POWERED);
        Vec3 tip = TetherLink.tip(state).add(Vec3.atLowerCornerOf(this.worldPosition));
        if (random.nextInt(powered ? 9 : 22) == 0)
            level.addParticle(Kindling.spark(), tip.x + (random.nextDouble() - 0.5) * 0.12, tip.y + 0.06, tip.z + (random.nextDouble() - 0.5) * 0.12, 0, 0.02 + random.nextFloat() * 0.015, 0);
        if (powered && random.nextInt(12) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 0, 0.004, 0);
    }

    public void look(ServerLevel level) {
        SeekerEntity seeker = this.seeker();
        HolderEntity tether = this.tether == null ? null : HolderEntity.find(level, this.tether);
        Barrel barrel = this.helm != null || this.prism != null ? null : seeker == null ? this.barrel() : tether == null ? null : tether.barrel(level);
        Pylon pylon = barrel == null ? null : barrel.pylon();
        Trouble trouble = this.prism != null ? this.join(level) : this.helm != null ? this.side() == null ? Trouble.PLACE : Trouble.NONE : this.tether == null ? Trouble.LOST : seeker != null ? this.look(level, seeker, tether)
                : barrel == null && !this.isOnPrism() && this.glass() == null || !(tether instanceof TetherEntity) || !tether.carries(level, this.worldPosition) ? Trouble.PLACE : tether.accept(level, this) ? Trouble.NONE : Trouble.TAKEN;
        Soul soul = pylon == null ? null : pylon.soul();
        int metal = trouble == Trouble.NONE && barrel != null && barrel.isGlass() ? GLASS : trouble != Trouble.NONE || soul == null || !(pylon.power() instanceof PrismPower) ? NOBODY : soul.metal() == null ? ORDINARY : soul.metal().ordinal();
        boolean fueled = metal != NOBODY && metal != GLASS && (pylon.isFueled() || pylon.hasFuel());
        int arm = seeker == null || trouble != Trouble.NONE ? 0 : (int) Math.ceil(tether.arm(level));
        int might = metal == NOBODY || pylon == null ? 1 : pylon.magnitude();
        GlassEntity glass = metal == GLASS && seeker == null ? this.glass() : null;
        float arc = glass == null ? -1 : (float) glass.arcOfBoth(), speed = glass == null ? -1 : (float) glass.speedOfBoth();
        if (arc != this.arc || speed != this.speed) {
            this.arc = arc;
            this.speed = speed;
            this.notifyUpdate();
        }
        boolean news = might != this.might || trouble != this.trouble || metal != this.metal || fueled != this.fueled || seeker != null != this.seeking || arm != this.arm;
        this.trouble = trouble;
        this.metal = metal;
        this.fueled = fueled;
        this.might = might;
        this.seeking = seeker != null;
        this.arm = arm;
        if (news) {
            this.arrange();
            this.notifyUpdate();
        }
        BlockState state = this.getBlockState();
        boolean linked = trouble == Trouble.NONE;
        // Those that somebody has put down before they could turn line up as well.
        BlockState next = TetherLink.along(state, level, this.worldPosition).setValue(TetherLink.LINKED, linked).setValue(TetherLink.POWERED, linked && state.getValue(TetherLink.POWERED));
        if (next != state) level.setBlockAndUpdate(this.worldPosition, next);
    }

    private Trouble look(ServerLevel level, SeekerEntity seeker, @Nullable HolderEntity tether) {
        if (seeker.side(this) == null) return Trouble.SIDE;
        if (tether == null || !seeker.carries(level, tether.getBlockPos())) return Trouble.PLACE;
        if (!seeker.accept(level, this)) return Trouble.TAKEN;
        this.locks |= seeker.meet(level, tether, this.fresh);
        this.fresh = false;
        return Trouble.NONE;
    }

    private boolean isOnPrism() {
        return this.level != null && this.level.getBlockState(TetherLink.behind(this.worldPosition, this.getBlockState())).getBlock() instanceof BlazePrism;
    }

    /** Right after somebody has put it down. */
    void greet(@Nullable LivingEntity placer) {
        if (!(this.level instanceof ServerLevel server)) return;
        this.fresh = true;
        this.locks = false;
        // The last one that somebody puts down is right.
        if (this.prism != null && this.hood() instanceof Member hood && hood.network() != null) HoodNetworks.of(server).link(hood.network(), this.prism);
        this.look(server);
        this.fresh = false;
        if (this.prism != null && this.trouble == Trouble.NONE && placer instanceof Player player) player.displayClientMessage(Component.translatable("the_brine.link.prism").withStyle(ChatFormatting.GREEN), true);
        if (this.helm != null && this.side() instanceof TetherEntity side && this.trouble == Trouble.NONE) side.choose(ControlMode.MANUAL, side.fire());
        if (!(placer instanceof Player player)) return;
        if (this.trouble != Trouble.NONE) player.displayClientMessage(this.explain(), true);
        else if (this.locks) player.displayClientMessage(Component.translatable("the_brine.link.seeker.locks").withStyle(ChatFormatting.GREEN), true);
    }

    private Component explain() {
        if (this.prism != null) return Component.translatable("the_brine.link.prism." + this.trouble.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GOLD);
        if (this.helm != null) return Component.translatable("the_brine.link.helm.place").withStyle(ChatFormatting.GOLD);
        return Component.translatable((this.seeking ? "the_brine.link.seeker." : "the_brine.link.") + this.trouble.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GOLD);
    }

    /** Sets off the prism, or lets go of that. */
    void setPowered(boolean powered) {
        BlockState state = this.getBlockState();
        if (this.level != null && state.getValue(TetherLink.POWERED) != powered) this.level.setBlockAndUpdate(this.worldPosition, state.setValue(TetherLink.POWERED, powered));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int before = tooltip.size();
        List<Component> lines = new ArrayList<>(List.of(Component.translatable("the_brine.link.title").withStyle(ChatFormatting.WHITE)));
        if (this.trouble != Trouble.NONE) lines.add(this.explain());
        else if (this.prism != null) lines.add(Component.translatable("the_brine.link.prism").withStyle(ChatFormatting.GREEN));
        else if (this.helm != null) lines.add(Component.translatable("the_brine.link.helm").withStyle(ChatFormatting.GREEN));
        else if (this.metal == NOBODY && !this.seeking) lines.add(Component.translatable(this.glass() != null ? "the_brine.link.no_sparkling" : "the_brine.link.nobody").withStyle(ChatFormatting.GOLD));
        else if (this.purpose.isNothing()) lines.add(Component.translatable("the_brine.link.manual").withStyle(ChatFormatting.GRAY));
        else {
            lines.add(Component.translatable("the_brine.link.tuned").withStyle(ChatFormatting.GREEN));
            if (this.needsBlock() && !this.sieve().namesBlocks()) lines.add(Component.translatable("the_brine.link.needs_block").withStyle(ChatFormatting.GOLD));
        }
        if (this.trouble == Trouble.NONE && this.arc >= 0) lines.add(Component.translatable("the_brine.link.arc", CreateLang.number(this.arc).component()).withStyle(ChatFormatting.GRAY));
        if (this.trouble == Trouble.NONE && this.speed >= 0) lines.add(Component.translatable("the_brine.link.velocity", CreateLang.number(this.speed).component()).withStyle(ChatFormatting.GRAY));
        // On a seeker it does not set off anything.
        if (!this.seeking && this.helm == null && this.prism == null) lines.add(Component.translatable("the_brine.link.strength", this.getBlockState().getValue(TetherLink.STRENGTH)).withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, Math.min(i, 1));
        Goggles.wrap(tooltip, before);
        return true;
    }

    /** Whether there is nothing to point at without one. On a ship, a seeker looks for the ground, and some blazes know by themselves what they need. */
    private boolean needsBlock() {
        boolean knows = this.metal >= 0 && (Metal.values()[this.metal] == Metal.COPPER || Metal.values()[this.metal] == Metal.DAWNSTONE);
        Quarry quarry = this.quarry();
        return quarry != null && quarry.isBlocks() || quarry == AttackMode.WORLD && !knows && this.level != null && !SubLevels.isOn(this.level, this.worldPosition);
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.tether != null) tag.putUUID(TETHER, this.tether);
        if (this.helm != null) tag.putUUID(HELM, this.helm);
        if (this.prism != null) tag.putUUID(PRISM, this.prism);
        tag.putInt(METAL, this.metal);
        tag.putBoolean(FUELED, this.fueled);
        tag.putInt(MIGHT, this.might);
        tag.putBoolean(SEEKING, this.seeking);
        tag.putInt(ARM, this.arm);
        tag.putString(ATTACK, this.attack.name());
        tag.putString(REACH, this.reach.name());
        if (!this.bans.spared().isEmpty()) {
            ListTag spared = new ListTag();
            for (UUID ship : this.bans.spared()) spared.add(NbtUtils.createUUID(ship));
            tag.put(SPARED, spared);
        }
        if (this.bans.only() != null) tag.putUUID(ONLY, this.bans.only());
        if (!clientPacket) return;
        tag.putInt(WHY, this.trouble.ordinal());
        tag.putFloat(ARC, this.arc);
        tag.putFloat(SPEED, this.speed);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        this.tether = tag.hasUUID(TETHER) ? tag.getUUID(TETHER) : null;
        this.helm = tag.hasUUID(HELM) ? tag.getUUID(HELM) : null;
        this.prism = tag.hasUUID(PRISM) ? tag.getUUID(PRISM) : null;
        this.metal = tag.contains(METAL) ? Math.clamp(tag.getInt(METAL), GLASS, Metal.values().length - 1) : NOBODY;
        this.fueled = tag.getBoolean(FUELED);
        this.might = Math.max(tag.getInt(MIGHT), 1);
        Set<UUID> spared = new HashSet<>();
        for (Tag ship : tag.getList(SPARED, Tag.TAG_INT_ARRAY)) spared.add(NbtUtils.loadUUID(ship));
        this.bans = new Bans(Set.copyOf(spared), tag.hasUUID(ONLY) ? tag.getUUID(ONLY) : null);
        this.seeking = tag.getBoolean(SEEKING);
        this.arm = tag.getInt(ARM);
        AttackMode attack = named(AttackMode.values(), tag.getString(ATTACK));
        ReachMode reach = named(ReachMode.values(), tag.getString(REACH));
        boolean news = attack != this.attack || reach != this.reach;
        this.attack = attack;
        this.reach = reach;
        if (clientPacket) {
            this.arc = tag.getFloat(ARC);
            this.speed = tag.getFloat(SPEED);
        }
        if (clientPacket) this.trouble = Trouble.values()[Math.clamp(tag.getInt(WHY), 0, Trouble.values().length - 1)];
        this.arrange();
        if (news) this.arrangePanel();
        super.read(tag, registries, clientPacket);
    }

    private static <E extends Enum<E>> E named(E[] all, String name) {
        for (E one : all) if (one.name().equals(name)) return one;
        return all[0];
    }

    /** From the item that somebody has clicked on a tether with. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        UUID tether = input.get(TetherParts.TUNED.get());
        if (tether != null) this.tether = tether;
        UUID helm = input.get(TetherParts.HELM.get());
        if (helm != null) this.helm = helm;
        UUID prism = input.get(TetherParts.PRISM.get());
        if (prism != null) this.prism = prism;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (this.tether != null) builder.set(TetherParts.TUNED.get(), this.tether);
        if (this.helm != null) builder.set(TetherParts.HELM.get(), this.helm);
        if (this.prism != null) builder.set(TetherParts.PRISM.get(), this.prism);
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(TETHER);
        tag.remove(HELM);
        tag.remove(PRISM);
    }
}
