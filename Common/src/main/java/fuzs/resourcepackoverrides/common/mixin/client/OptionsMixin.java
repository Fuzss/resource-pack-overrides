package fuzs.resourcepackoverrides.common.mixin.client;

import fuzs.resourcepackoverrides.common.server.packs.repository.PackSelectionHandler;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

// Run after Fabric Api, or we might break mod resource packs being added.
@Mixin(value = Options.class, priority = 2000)
abstract class OptionsMixin {
    @Shadow
    public List<String> resourcePacks;
    @Shadow
    public List<String> incompatibleResourcePacks;
    @Unique
    private boolean resourcePackOverrides$wasEmpty;

    @Inject(method = "load", at = @At(value = "HEAD"))
    public void load$captureWasEmptyBeforeRead(CallbackInfo callback) {
        // Runs before options.txt file is read, value will remain if the file is not present and needs to generate first.
        this.resourcePackOverrides$wasEmpty = this.resourcePacks.isEmpty();
    }

    @Inject(method = "load",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/KeyMapping;resetMapping()V",
                     shift = At.Shift.AFTER))
    public void load$captureWasEmptyAfterRead(CallbackInfo callback) {
        // Runs after options.txt file is read, so will be skipped when it has not been generated yet.
        this.resourcePackOverrides$wasEmpty = this.resourcePacks.isEmpty();
    }

    @Inject(method = "loadSelectedResourcePacks", at = @At("HEAD"))
    public void loadSelectedResourcePacks$applyDefaultPacks(PackRepository resourcePackList, CallbackInfo callback) {
        List<String> defaultPackIds = PackSelectionHandler.getDefaultSelection(resourcePackList);
        if (this.resourcePackOverrides$wasEmpty) {
            this.resourcePackOverrides$wasEmpty = false;
            this.resourcePacks.removeAll(defaultPackIds);
            this.resourcePacks.addAll(defaultPackIds);
        }

        // We need to add incompatible packs that are enabled by default to the incompatible list, otherwise they are removed here.
        // This cannot be done earlier as the pack repository is still empty.
        for (String packName : defaultPackIds) {
            if (!this.resourcePacks.contains(packName)) {
                continue;
            }

            Pack pack = resourcePackList.getPack(packName);
            if (pack == null && !packName.startsWith("file/")) {
                pack = resourcePackList.getPack("file/" + packName);
            }

            if (pack != null && !pack.getCompatibility().isCompatible()) {
                this.incompatibleResourcePacks.add(packName);
            }
        }
    }

    @Inject(method = "loadSelectedResourcePacks", at = @At("RETURN"))
    public void loadSelectedResourcePacks$syncResolvedSelection(PackRepository repository, CallbackInfo callback) {
        List<String> resolvedPacks = new ArrayList<>();
        List<String> resolvedIncompatiblePacks = new ArrayList<>();
        PackSelectionHandler.syncResolvedResourcePacks(repository, resolvedPacks, resolvedIncompatiblePacks);

        if (!this.resourcePacks.equals(resolvedPacks) || !this.incompatibleResourcePacks.equals(
                resolvedIncompatiblePacks)) {
            this.resourcePacks.clear();
            this.resourcePacks.addAll(resolvedPacks);
            this.incompatibleResourcePacks.clear();
            this.incompatibleResourcePacks.addAll(resolvedIncompatiblePacks);
            this.save();
        }
    }

    @Shadow
    public abstract void save();
}
