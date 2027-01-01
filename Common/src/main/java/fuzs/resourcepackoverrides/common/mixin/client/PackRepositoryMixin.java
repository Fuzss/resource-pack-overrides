package fuzs.resourcepackoverrides.common.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

// Run after Fabric Api, so our resolver sees its refreshed selection.
@Mixin(value = PackRepository.class, priority = 2000)
abstract class PackRepositoryMixin {
    @Shadow
    private Map<String, Pack> available;

    @Inject(method = "reload",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/server/packs/repository/PackRepository;rebuildSelected(Ljava/util/Collection;)Ljava/util/List;"))
    public void reload$applyOverride(CallbackInfo callback) {
        // Wrap only on resource pack selection screen, we don't want to mess with data packs.
        if ((Object) this != Minecraft.getInstance().getResourcePackRepository()) {
            return;
        }

        ResourcePackOverridesClient.applyOverrides(this.available);
    }

    @ModifyReturnValue(method = "rebuildSelected", at = @At("TAIL"))
    private List<Pack> rebuildSelected$resolvePack(List<Pack> packs) {
        // Wrap only on resource pack selection screen, we don't want to mess with data packs.
        if ((Object) this != Minecraft.getInstance().getResourcePackRepository()) {
            return packs;
        }

        return PackOverrideManager.resolve(this.available, packs);
    }
}
