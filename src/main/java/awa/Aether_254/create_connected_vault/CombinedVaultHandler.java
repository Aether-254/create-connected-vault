package awa.Aether_254.create_connected_vault;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

final class CombinedVaultHandler implements IItemHandler {
    private final List<IItemHandler> handlers;

    CombinedVaultHandler(List<IItemHandler> handlers) {
        this.handlers = List.copyOf(handlers);
    }

    @Override
    public int getSlots() {
        return handlers.stream().mapToInt(IItemHandler::getSlots).sum();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        SlotRef ref = locate(slot);
        return ref == null ? ItemStack.EMPTY : ref.handler.getStackInSlot(ref.slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        SlotRef ref = locate(slot);
        return ref == null ? stack : ref.handler.insertItem(ref.slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        SlotRef ref = locate(slot);
        return ref == null ? ItemStack.EMPTY : ref.handler.extractItem(ref.slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        SlotRef ref = locate(slot);
        return ref == null ? 0 : ref.handler.getSlotLimit(ref.slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        SlotRef ref = locate(slot);
        return ref != null && ref.handler.isItemValid(ref.slot, stack);
    }

    private SlotRef locate(int combinedSlot) {
        if (combinedSlot < 0)
            return null;
        int slot = combinedSlot;
        for (IItemHandler handler : handlers) {
            if (slot < handler.getSlots())
                return new SlotRef(handler, slot);
            slot -= handler.getSlots();
        }
        return null;
    }

    private record SlotRef(IItemHandler handler, int slot) {
    }
}
