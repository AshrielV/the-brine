package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Only there for pipes in a casing: it knows which one that is. */
public class PipeEntity extends BlockEntity implements Cased {
    private static final String CASING = "Casing";

    @Nullable
    private Block casing;

    public PipeEntity(BlockPos pos, BlockState state) {
        super(Content.PIPE_ENTITY.get(), pos, state);
    }

    @Override
    @Nullable
    public Block casing() {
        return this.casing;
    }

    void setCasing(Block casing) {
        this.casing = casing;
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.casing != null) tag.putString(CASING, BuiltInRegistries.BLOCK.getKey(this.casing).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Block before = this.casing;
        this.casing = tag.contains(CASING) ? BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(tag.getString(CASING))).orElse(null) : null;
        if (before != this.casing && this.level != null && this.level.isClientSide) {
            this.requestModelDataUpdate();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
