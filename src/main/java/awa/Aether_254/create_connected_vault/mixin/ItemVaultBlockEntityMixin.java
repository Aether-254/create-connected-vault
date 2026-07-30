package awa.Aether_254.create_connected_vault.mixin;

import awa.Aether_254.create_connected_vault.ConnectedVaultAccess;
import awa.Aether_254.create_connected_vault.ConnectedVaultConfig;
import awa.Aether_254.create_connected_vault.ConnectedVaultManager;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.ICapabilityProvider;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemVaultBlockEntity.class)
abstract class ItemVaultBlockEntityMixin implements ConnectedVaultAccess {
    @Shadow(remap = false)
    protected ICapabilityProvider<IItemHandler> itemCapability;

    @Unique
    private final Set<BlockPos> connectedVault$links = new HashSet<>();
    @Unique
    private BlockPos connectedVault$master;
    @Unique
    private IItemHandler connectedVault$nativeHandler;
    @Unique
    private boolean connectedVault$wrapped;

    @Inject(method = "initCapability", at = @At("HEAD"), remap = false)
    private void connectedVault$prepareCapability(CallbackInfo ci) {
        if (itemCapability == null) {
            connectedVault$nativeHandler = null;
            connectedVault$wrapped = false;
        }
    }

    @Inject(method = "initCapability", at = @At("RETURN"), remap = false)
    private void connectedVault$combineCapabilities(CallbackInfo ci) {
        if (connectedVault$wrapped || ConnectedVaultManager.isAssembling()
            || !ConnectedVaultConfig.get().enabled || itemCapability == null)
            return;
        ItemVaultBlockEntity self = (ItemVaultBlockEntity) (Object) this;
        ItemVaultBlockEntity controller = ConnectedVaultManager.controllerOf(self);
        if (controller == null || ((ConnectedVaultAccess) controller).connectedVault$getLinks().isEmpty())
            return;
        connectedVault$nativeHandler = itemCapability.getCapability();
        if (connectedVault$nativeHandler == null)
            return;
        itemCapability = ICapabilityProvider.of(
            () -> ConnectedVaultManager.buildHandler(controller, connectedVault$nativeHandler));
        connectedVault$wrapped = true;
    }

    @Inject(method = "read", at = @At("TAIL"), remap = false)
    private void connectedVault$readLinks(
        CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci
    ) {
        connectedVault$links.clear();
        ListTag links = tag.getList("ConnectedVaultLinks", Tag.TAG_COMPOUND);
        for (Tag entry : links) {
            CompoundTag pos = (CompoundTag) entry;
            connectedVault$links.add(new BlockPos(pos.getInt("X"), pos.getInt("Y"), pos.getInt("Z")));
        }
        connectedVault$master = tag.contains("ConnectedVaultMaster")
            ? BlockPos.of(tag.getLong("ConnectedVaultMaster")) : null;
    }

    @Inject(method = "write", at = @At("TAIL"), remap = false)
    private void connectedVault$writeLinks(
        CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci
    ) {
        ListTag links = new ListTag();
        for (BlockPos blockPos : connectedVault$links) {
            CompoundTag pos = new CompoundTag();
            pos.putInt("X", blockPos.getX());
            pos.putInt("Y", blockPos.getY());
            pos.putInt("Z", blockPos.getZ());
            links.add(pos);
        }
        tag.put("ConnectedVaultLinks", links);
        if (connectedVault$master != null)
            tag.putLong("ConnectedVaultMaster", connectedVault$master.asLong());
    }

    @Override
    public Set<BlockPos> connectedVault$getLinks() {
        return connectedVault$links;
    }

    @Override
    public BlockPos connectedVault$getMaster() {
        return connectedVault$master;
    }

    @Override
    public void connectedVault$setMaster(BlockPos master) {
        connectedVault$master = master == null ? null : master.immutable();
    }

    @Override
    public IItemHandler connectedVault$getNativeHandler() {
        return connectedVault$nativeHandler;
    }

    @Override
    public void connectedVault$invalidateHandler() {
        itemCapability = null;
        connectedVault$nativeHandler = null;
        connectedVault$wrapped = false;
        ((ItemVaultBlockEntity) (Object) this).invalidateCapabilities();
    }
}
