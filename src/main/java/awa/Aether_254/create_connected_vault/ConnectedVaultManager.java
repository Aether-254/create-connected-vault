package awa.Aether_254.create_connected_vault;

import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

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

        List<ItemVaultBlockEntity> group = findGroup(origin);
        if (group.size() < 2)
            return nativeHandler;

        List<IItemHandler> handlers = new ArrayList<>();
        handlers.add(nativeHandler);
        ASSEMBLING.set(true);
        try {
            for (ItemVaultBlockEntity vault : group) {
                if (vault == origin)
                    continue;
                ConnectedVaultAccess access = (ConnectedVaultAccess) vault;
                IItemHandler handler = access.connectedVault$getNativeHandler();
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
        ItemVaultBlockEntity first = firstPart.getControllerBE();
        ItemVaultBlockEntity second = secondPart.getControllerBE();
        if (first == null || second == null || first == second)
            return false;
        ConnectedVaultAccess firstAccess = (ConnectedVaultAccess) first;
        ConnectedVaultAccess secondAccess = (ConnectedVaultAccess) second;
        BlockPos firstPos = first.getBlockPos();
        BlockPos secondPos = second.getBlockPos();

        boolean removing = firstAccess.connectedVault$getLinks().remove(secondPos);
        if (removing) {
            secondAccess.connectedVault$getLinks().remove(firstPos);
        } else {
            Set<BlockPos> merged = new HashSet<>();
            findGroup(first).forEach(vault -> merged.add(vault.getBlockPos()));
            findGroup(second).forEach(vault -> merged.add(vault.getBlockPos()));
            if (merged.size() > ConnectedVaultConfig.get().maxVaultsPerPool)
                return false;
            firstAccess.connectedVault$getLinks().add(secondPos.immutable());
            secondAccess.connectedVault$getLinks().add(firstPos.immutable());
        }
        invalidateReachable(first);
        invalidateReachable(second);
        return true;
    }

    public static SelectionResult selectOrToggle(UUID player, ItemVaultBlockEntity part) {
        ItemVaultBlockEntity controller = part.getControllerBE();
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

    private static void invalidateReachable(ItemVaultBlockEntity start) {
        for (ItemVaultBlockEntity vault : findGroup(start)) {
            ConnectedVaultAccess access = (ConnectedVaultAccess) vault;
            access.connectedVault$invalidateHandler();
            vault.setChanged();
            vault.sendData();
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
