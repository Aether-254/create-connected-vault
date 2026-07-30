package awa.Aether_254.create_connected_vault.mixin;

import awa.Aether_254.create_connected_vault.ConnectedVaultConfig;
import awa.Aether_254.create_connected_vault.ConnectedVaultManager;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemVaultBlock.class)
abstract class ItemVaultBlockMixin {
    @Inject(method = "onWrenched", at = @At("HEAD"), cancellable = true, remap = false)
    private void connectedVault$toggleEdge(
        net.minecraft.world.level.block.state.BlockState state,
        UseOnContext context,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!ConnectedVaultConfig.get().enabled)
            return;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockEntity sourceEntity = level.getBlockEntity(pos);
        if (!(sourceEntity instanceof ItemVaultBlockEntity source))
            return;

        if (!level.isClientSide) {
            ConnectedVaultManager.SelectionResult result = ConnectedVaultManager.selectOrToggle(
                context.getPlayer() == null ? new java.util.UUID(0, 0) : context.getPlayer().getUUID(), source);
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                    Component.literal(switch (result) {
                        case SELECTED -> "Vault selected. Wrench another vault to connect it.";
                        case TOGGLED -> "Vault connection toggled.";
                        case INVALID -> "Vault connection failed or pool limit reached.";
                    }), true);
            }
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
