package io.github.ashrielv.thebrine.compat.tether;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter.ScrollOptionSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** A panel for some of these, but not always for all of them. Whoever has it keeps what it says. */
final class Choice<E extends Enum<E> & INamedIconOptions> extends ScrollOptionBehaviour<E> {
    /** For the second one on the same block. */
    static final BehaviourType<Choice<?>> SECOND = new BehaviourType<>();

    private final List<E> options;
    private final boolean second;

    Choice(Class<E> type, List<E> options, Component label, SmartBlockEntity entity, ValueBoxTransform slot, boolean second) {
        super(type, label, entity, slot);
        this.options = options;
        this.second = second;
        this.between(0, options.size() - 1);
    }

    /** Without telling anybody. */
    Choice<E> set(E option) {
        this.value = Math.max(this.options.indexOf(option), 0);
        return this;
    }

    @Override
    public E get() {
        return this.options.get(Math.clamp(this.value, 0, this.options.size() - 1));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return new ValueSettingsBoard(this.label, this.max, 1, ImmutableList.of(Component.literal("Select")), new ScrollOptionSettingsFormatter(this.options.toArray(INamedIconOptions[]::new)));
    }

    @Override
    public BehaviourType<?> getType() {
        return this.second ? SECOND : super.getType();
    }

    @Override
    public int netId() {
        return this.second ? 1 : 0;
    }

    @Override
    public String getClipboardKey() {
        return this.options.getFirst().getDeclaringClass().getSimpleName();
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    }

    @Override
    public void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    }
}
