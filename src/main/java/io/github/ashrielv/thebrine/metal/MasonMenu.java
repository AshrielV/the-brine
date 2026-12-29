package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The panel of a pylon with an invar blaze: a slot for the schematic, and buttons. Whatever else is on it, players see on the pylon itself. */
public final class MasonMenu extends AbstractContainerMenu {
    /** Where the slot is, and the first one of the player. */
    public static final int SLOT_X = 15, SLOT_Y = 32, INVENTORY_X = 26, INVENTORY_Y = 117;

    private final Level level;
    private final BlockPos pos;

    public MasonMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), null);
    }

    /** @param mason only on servers */
    MasonMenu(int id, Inventory inventory, BlockPos pos, @Nullable Mason mason) {
        super(Content.MASON_MENU.get(), id);
        this.level = inventory.player.level();
        this.pos = pos;
        this.addSlot(new Slot(mason == null ? new SimpleContainer(1) : new Shelf(mason), 0, SLOT_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                Mason here = MasonMenu.this.mason();
                return here != null && here.isSchematic(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
        for (int column = 0; column < 9; column++) this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 58));
    }

    /** The one that this belongs to, or null if it is gone. */
    @Nullable
    public Mason mason() {
        Pylon pylon = Pylon.at(this.level, this.pos);
        return pylon != null && pylon.job() instanceof Mason mason ? mason : null;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        Mason mason = this.mason();
        if (mason == null) return false;
        if (!player.level().isClientSide) mason.choose(button);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!(index == 0 ? this.moveItemStackTo(stack, 1, this.slots.size(), true) : this.moveItemStackTo(stack, 0, 1, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.mason() != null && player.canInteractWithBlock(this.pos, 4);
    }

    /** What is in the slot is in the pylon, so that there is only one of it, no matter how many players look at it. */
    private record Shelf(Mason mason) implements Container {
        @Override
        public int getContainerSize() {
            return 1;
        }

        @Override
        public boolean isEmpty() {
            return this.mason.schematic().isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return this.mason.schematic();
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return amount <= 0 ? ItemStack.EMPTY : this.removeItemNoUpdate(slot);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = this.mason.schematic();
            this.mason.setSchematic(ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            this.mason.setSchematic(stack);
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            this.mason.setSchematic(ItemStack.EMPTY);
        }
    }
}
