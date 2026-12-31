package fuzs.resourcepackoverrides.common.mixin.client;

import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow
    @Final
    private PackRepository resourcePackRepository;

    @Inject(method = "clearResourcePacksOnError",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/server/packs/repository/PackRepository;setSelected(Ljava/util/Collection;)V"))
    public void clearResourcePacksOnError$trackFailedReloads(CallbackInfo callback) {
        // Count failed reloads before vanilla clears the selection so configured always-on packs stop being forced required past the retry budget, while resetting original required flags keeps base-required packs active.
        PackOverrideManager.incrementFailedReloads();
        if (PackOverrideManager.isFailedReloadLimitExceeded()) {
            PackOverrideManager.resetRequiredSelection(this.resourcePackRepository.getAvailablePacks());
        }
    }

    @Inject(method = "clearResourcePacksOnError",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/server/packs/repository/PackRepository;setSelected(Ljava/util/Collection;)V",
                     shift = At.Shift.AFTER))
    public void clearResourcePacksOnError$applyDefaultPacks(CallbackInfo callback) {
        if (!PackOverrideManager.isFailedReloadLimitExceeded()) {
            this.resourcePackRepository.setSelected(PackOverrideManager.getDefaultSelection(
                    this.resourcePackRepository));
        }
    }
}
