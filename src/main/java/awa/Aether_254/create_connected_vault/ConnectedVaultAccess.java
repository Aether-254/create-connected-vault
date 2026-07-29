package awa.Aether_254.create_connected_vault;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.items.IItemHandler;

public interface ConnectedVaultAccess {
    Set<BlockPos> connectedVault$getLinks();

    IItemHandler connectedVault$getNativeHandler();

    void connectedVault$invalidateHandler();
}
