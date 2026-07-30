package awa.Aether_254.create_connected_vault;

import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public final class ConnectedVaultManager {
    private static final ThreadLocal<Boolean> ASSEMBLING = ThreadLocal.withInitial(() -> false);
    private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();

    private ConnectedVaultManager() {
    }

    public static boolean isAssembling() {
        return ASSEMBLING.get();
    }

    public static IItemHandler buildHandler(ItemVaultBlockEntity origin, IItemHandler nativeHandler) {
        if (!ConnectedVaultConfig.get().enabled)
            return nativeHandler;

        ItemVaultBlockEntity master = masterOf(origin);
        List<ItemVaultBlockEntity> group = findGroup(master);
        if (group.size() < 2)
            return nativeHandler;

        List<IItemHandler> handlers = new ArrayList<>();
        ASSEMBLING.set(true);
        try {
            for (ItemVaultBlockEntity vault : group) {
                ConnectedVaultAccess access = (ConnectedVaultAccess) vault;
                IItemHandler handler = vault == origin ? nativeHandler : access.connectedVault$getNativeHandler();
                if (handler == null)
                    handler = vault.getLevel().getCapability(
                        Capabilities.ItemHandler.BLOCK, vault.getBlockPos(), null);
                if (handler != null && !handlers.contains(handler))
                    handlers.add(handler);
            }
        } finally {
            ASSEMBLING.set(false);
        }
        return handlers.size() == 1 ? nativeHandler : new CombinedVaultHandler(handlers);
    }

    public static boolean toggle(ItemVaultBlockEntity firstPart, ItemVaultBlockEntity secondPart) {
        ItemVaultBlockEntity first = controllerOf(firstPart);
        ItemVaultBlockEntity second = controllerOf(secondPart);
        if (first == null || second == null || first == second)
            return false;
        BlockPos firstPos = first.getBlockPos();
        BlockPos secondPos = second.getBlockPos();
        List<ItemVaultBlockEntity> firstGroup = findGroup(masterOf(first));
        List<ItemVaultBlockEntity> secondGroup = findGroup(masterOf(second));
        boolean sameGroup = firstGroup.stream().anyMatch(vault -> vault.getBlockPos().equals(secondPos));

        if (sameGroup) {
            List<ItemVaultBlockEntity> remaining = firstGroup.stream()
                .filter(vault -> vault != second)
                .toList();
            rebuildStar(remaining, first);
            ConnectedVaultAccess detached = (ConnectedVaultAccess) second;
            detached.connectedVault$getLinks().clear();
            detached.connectedVault$setMaster(secondPos.immutable());
            invalidate(remaining);
            invalidate(List.of(second));
            return true;
        }

        LinkedHashSet<ItemVaultBlockEntity> merged = new LinkedHashSet<>();
        merged.add(first);
        merged.addAll(firstGroup);
        merged.addAll(secondGroup);
        if (merged.size() > ConnectedVaultConfig.get().maxVaultsPerPool)
            return false;
        moveItemsToMain(first, merged);
        rebuildStar(List.copyOf(merged), first);
        invalidate(List.copyOf(merged));
        return true;
    }

    public static SelectionResult selectOrToggle(UUID player, ItemVaultBlockEntity part) {
        ItemVaultBlockEntity controller = controllerOf(part);
        if (controller == null || controller.getLevel() == null)
            return SelectionResult.INVALID;
        Selection previous = SELECTIONS.remove(player);
        if (previous == null || previous.level != controller.getLevel()
            || previous.controller.equals(controller.getBlockPos())) {
            SELECTIONS.put(player, new Selection(controller.getLevel(), controller.getBlockPos().immutable()));
            return SelectionResult.SELECTED;
        }
        BlockEntity first = previous.level.getBlockEntity(previous.controller);
        if (!(first instanceof ItemVaultBlockEntity firstVault))
            return SelectionResult.INVALID;
        return toggle(firstVault, controller) ? SelectionResult.TOGGLED : SelectionResult.INVALID;
    }

    private static List<ItemVaultBlockEntity> findGroup(ItemVaultBlockEntity start) {
        Level level = start.getLevel();
        if (level == null)
            return List.of(start);
        Set<BlockPos> visited = new LinkedHashSet<>();
        Queue<BlockPos> pending = new ArrayDeque<>();
        pending.add(start.getBlockPos());
        List<ItemVaultBlockEntity> result = new ArrayList<>();
        int limit = ConnectedVaultConfig.get().maxVaultsPerPool;
        while (!pending.isEmpty() && result.size() < limit) {
            BlockPos pos = pending.remove();
            if (!visited.add(pos))
                continue;
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!(blockEntity instanceof ItemVaultBlockEntity vault) || !vault.isController())
                continue;
            result.add(vault);
            pending.addAll(((ConnectedVaultAccess) vault).connectedVault$getLinks());
        }
        return result;
    }

    public static ItemVaultBlockEntity controllerOf(ItemVaultBlockEntity part) {
        if (part == null || part.getLevel() == null)
            return null;
        if (part.isController())
            return part;
        BlockEntity blockEntity = part.getLevel().getBlockEntity(part.getController());
        return blockEntity instanceof ItemVaultBlockEntity vault ? vault : part.getControllerBE();
    }

    private static ItemVaultBlockEntity masterOf(ItemVaultBlockEntity vault) {
        ConnectedVaultAccess access = (ConnectedVaultAccess) vault;
        BlockPos masterPos = access.connectedVault$getMaster();
        if (masterPos != null && vault.getLevel() != null) {
            BlockEntity blockEntity = vault.getLevel().getBlockEntity(masterPos);
            if (blockEntity instanceof ItemVaultBlockEntity master && master.isController())
                return master;
        }
        return vault;
    }

    private static void rebuildStar(List<ItemVaultBlockEntity> group, ItemVaultBlockEntity master) {
        BlockPos masterPos = master.getBlockPos().immutable();
        for (ItemVaultBlockEntity vault : group) {
            ConnectedVaultAccess access = (ConnectedVaultAccess) vault;
            access.connectedVault$getLinks().clear();
            access.connectedVault$setMaster(masterPos);
            if (vault != master)
                access.connectedVault$getLinks().add(masterPos);
        }
        ConnectedVaultAccess masterAccess = (ConnectedVaultAccess) master;
        for (ItemVaultBlockEntity vault : group)
            if (vault != master)
                masterAccess.connectedVault$getLinks().add(vault.getBlockPos().immutable());
    }

    private static void moveItemsToMain(ItemVaultBlockEntity main, Set<ItemVaultBlockEntity> group) {
        Level level = main.getLevel();
        if (level == null)
            return;
        ASSEMBLING.set(true);
        try {
            IItemHandler mainHandler = nativeHandler(main);
            if (mainHandler == null)
                return;
            for (ItemVaultBlockEntity vault : group) {
                if (vault == main)
                    continue;
                IItemHandler source = nativeHandler(vault);
                if (source == null || source == mainHandler)
                    continue;
                for (int slot = 0; slot < source.getSlots(); slot++) {
                    ItemStack present = source.getStackInSlot(slot);
                    if (present.isEmpty())
                        continue;
                    ItemStack extracted = source.extractItem(slot, present.getCount(), false);
                    ItemStack remainder = ItemHandlerHelper.insertItemStacked(mainHandler, extracted, false);
                    if (!remainder.isEmpty())
                        source.insertItem(slot, remainder, false);
                }
            }
        } finally {
            ASSEMBLING.set(false);
        }
    }

    private static IItemHandler nativeHandler(ItemVaultBlockEntity vault) {
        IItemHandler handler = ((ConnectedVaultAccess) vault).connectedVault$getNativeHandler();
        return handler != null ? handler : vault.getLevel().getCapability(
            Capabilities.ItemHandler.BLOCK, vault.getBlockPos(), null);
    }

    private static void invalidate(List<ItemVaultBlockEntity> vaults) {
        for (ItemVaultBlockEntity vault : vaults) {
            invalidateMultiblock(vault);
            vault.setChanged();
            vault.sendData();
        }
    }

    private static void invalidateMultiblock(ItemVaultBlockEntity controller) {
        Level level = controller.getLevel();
        if (level == null)
            return;
        Direction.Axis axis = ItemVaultBlock.getVaultBlockAxis(controller.getBlockState());
        Direction.Axis[] perpendicular = java.util.Arrays.stream(Direction.Axis.values())
            .filter(candidate -> candidate != axis)
            .toArray(Direction.Axis[]::new);
        BlockPos origin = controller.getBlockPos();
        for (int length = 0; length < controller.getHeight(); length++) {
            for (int first = 0; first < controller.getWidth(); first++) {
                for (int second = 0; second < controller.getWidth(); second++) {
                    BlockPos pos = origin.relative(Direction.get(Direction.AxisDirection.POSITIVE, axis), length)
                        .relative(Direction.get(Direction.AxisDirection.POSITIVE, perpendicular[0]), first)
                        .relative(Direction.get(Direction.AxisDirection.POSITIVE, perpendicular[1]), second);
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof ItemVaultBlockEntity part
                        && controllerOf(part) == controller)
                        ((ConnectedVaultAccess) part).connectedVault$invalidateHandler();
                }
            }
        }
    }

    public enum SelectionResult {
        SELECTED,
        TOGGLED,
        INVALID
    }

    private record Selection(Level level, BlockPos controller) {
    }
}
