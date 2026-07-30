package awa.Aether_254.create_connected_vault;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;

public interface ConnectedVaultAccess {
    Set<BlockPos> connectedVault$getLinks();

    @Nullable
    BlockPos connectedVault$getMaster();

    void connectedVault$setMaster(@Nullable BlockPos master);

    IItemHandler connectedVault$getNativeHandler();

    void connectedVault$invalidateHandler();
}
