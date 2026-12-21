package fuzs.resourcepackoverrides.common.mixin.client;

import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

// Run after Fabric Api, or we might break mod resource packs being added.
@Mixin(value = Options.class, priority = 2000)
abstract class OptionsMixin {
    @Shadow
    public List<String> resourcePacks;
    @Shadow
    public List<String> incompatibleResourcePacks;

    @Inject(method = "loadSelectedResourcePacks", at = @At("HEAD"))
    public void loadSelectedResourcePacks$applyDefaultPacks(PackRepository resourcePackList, CallbackInfo callback) {
        // We need to add incompatible packs that are enabled by default to the incompatible list, otherwise they are removed here.
        // This cannot be done earlier as the pack repository is still empty.
        for (String packName : PackConfigLoader.getDefaultResourcePacks(resourcePackList.getAvailableIds())) {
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
}
