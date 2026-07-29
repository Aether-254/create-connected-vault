package awa.Aether_254.create_connected_vault.client;

import awa.Aether_254.create_connected_vault.ConnectedVaultConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

public final class ConnectedVaultConfigScreen {
    private ConnectedVaultConfigScreen() {
    }

    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> create(parent));
    }

    private static Screen create(Screen parent) {
        ConnectedVaultConfig.Data config = ConnectedVaultConfig.get();
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal("Create: Connected Vault"));
        ConfigCategory category = builder.getOrCreateCategory(Component.literal("Shared storage"));
        ConfigEntryBuilder entries = builder.entryBuilder();

        category.addEntry(entries.startBooleanToggle(Component.literal("Enable connected vaults"), config.enabled)
            .setDefaultValue(true)
            .setSaveConsumer(value -> config.enabled = value)
            .build());
        category.addEntry(entries.startIntField(Component.literal("Maximum vault multiblocks per pool"),
                config.maxVaultsPerPool)
            .setDefaultValue(64)
            .setMin(2)
            .setMax(1024)
            .setSaveConsumer(value -> config.maxVaultsPerPool = value)
            .build());
        builder.setSavingRunnable(ConnectedVaultConfig::save);
        return builder.build();
    }
}
