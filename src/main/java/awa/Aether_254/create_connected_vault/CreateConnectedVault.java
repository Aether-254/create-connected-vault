package awa.Aether_254.create_connected_vault;

import awa.Aether_254.create_connected_vault.client.ConnectedVaultConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(CreateConnectedVault.MOD_ID)
public final class CreateConnectedVault {
    public static final String MOD_ID = "create_connected_vault";

    public CreateConnectedVault(ModContainer container) {
        ConnectedVaultConfig.load();
        if (FMLEnvironment.dist == Dist.CLIENT)
            ConnectedVaultConfigScreen.register(container);
    }
}
