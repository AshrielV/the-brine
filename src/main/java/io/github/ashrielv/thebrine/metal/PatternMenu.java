package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** The window of an invar blaze in a prism: a slot that shows what it shall make, and next to it all ways to do that, see {@link Etcher}. */
public final class PatternMenu extends AbstractContainerMenu {
    /** Where the slot is, and the first one of the player. */
    public static final int SLOT_X = 18, SLOT_Y = 26, INVENTORY_X = 44, INVENTORY_Y = 148;

    private final Level level;
    private final BlockPos pos;

    public PatternMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }

    PatternMenu(int id, Inventory inventory, BlockPos pos) {
        super(Content.PATTERN_MENU.get(), id);
        this.level = inventory.player.level();
        this.pos = pos;
        this.addSlot(new Picture());
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
        for (int column = 0; column < 9; column++) this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 58));
    }

    /** The one that this belongs to, or null if it is gone. */
    @Nullable
    public Etcher etcher() {
        Pylon pylon = Pylon.find(this.level, this.pos);
        return pylon != null && pylon.power() instanceof Etcher etcher ? etcher : null;
    }

    /** What is in the slot is only a picture of what somebody has put there. */
    public void show(ItemStack stack) {
        Etcher etcher = this.etcher();
        if (etcher != null) etcher.setFilter(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot != 0) super.clicked(slot, button, type, player);
        else if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) this.show(type == ClickType.PICKUP ? this.getCarried() : ItemStack.EMPTY);
        else if (type == ClickType.SWAP && (Inventory.isHotbarSlot(button) || button == Inventory.SLOT_OFFHAND)) this.show(player.getInventory().getItem(button));
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof Picture);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof Picture);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index > 0) this.show(this.slots.get(index).getItem());
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.etcher() != null && player.canInteractWithBlock(this.pos, 4);
    }

    private final class Picture extends Slot {
        Picture() {
            super(new SimpleContainer(1), 0, SLOT_X, SLOT_Y);
        }

        @Override
        public ItemStack getItem() {
            Etcher etcher = PatternMenu.this.etcher();
            return etcher == null ? ItemStack.EMPTY : etcher.filter();
        }

        /** Servers say what is in there with this, but clients hear about that from the pylon anyway. */
        @Override
        public void set(ItemStack stack) {
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    /**
     * Somebody has chosen something in the window.
     *
     * @param item   what shall be made, which may be something that they do not even have
     * @param recipe how to make that, or nothing if it is a new picture for the slot
     */
    public record Choice(int window, ItemStack item, Optional<ResourceLocation> recipe) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = new Type<>(TheBrine.id("pattern_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choice::window, ItemStack.validatedStreamCodec(ItemStack.OPTIONAL_STREAM_CODEC), Choice::item,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Choice::recipe, Choice::new);

        @Override
        public Type<Choice> type() {
            return TYPE;
        }

        /** On both sides, so that there is something to see at once. */
        public void handle(Player player) {
            if (!(player.containerMenu instanceof PatternMenu menu) || menu.containerId != this.window || !menu.stillValid(player) || player.isSpectator()) return;
            Etcher etcher = menu.etcher();
            if (this.recipe.isEmpty()) menu.show(this.item);
            else if (etcher != null) etcher.targets().stream().filter(target -> ItemStack.isSameItemSameComponents(target, this.item)).findFirst().ifPresent(target -> etcher.choose(target, this.recipe.get()));
        }
    }
}
