package awa.Aether_254.create_connected_vault.mixin;

import awa.Aether_254.create_connected_vault.ConnectedVaultConfig;
import awa.Aether_254.create_connected_vault.ConnectedVaultManager;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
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

        Optional<Direction> direction = findAdjacentVaultDirection(context);
        if (direction.isEmpty())
            return;
        BlockEntity targetEntity = level.getBlockEntity(pos.relative(direction.get()));
        if (!(targetEntity instanceof ItemVaultBlockEntity target))
            return;

        if (!level.isClientSide) {
            boolean changed = ConnectedVaultManager.toggle(source, target);
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                    Component.literal(changed ? "Vault connection toggled." : "Vault pool limit reached."), true);
            }
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }

    private static Optional<Direction> findAdjacentVaultDirection(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (level.getBlockEntity(pos.relative(face)) instanceof ItemVaultBlockEntity)
            return Optional.of(face);

        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        return Direction.stream()
            .filter(direction -> direction.getAxis() != face.getAxis())
            .filter(direction -> edgeDistance(local, direction) <= 0.25)
            .filter(direction -> level.getBlockEntity(pos.relative(direction)) instanceof ItemVaultBlockEntity)
            .min(Comparator.comparingDouble(direction -> edgeDistance(local, direction)));
    }

    private static double edgeDistance(Vec3 local, Direction direction) {
        double coordinate = direction.getAxis().choose(local.x, local.y, local.z);
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - coordinate : coordinate;
    }
}
