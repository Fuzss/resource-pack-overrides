package fuzs.resourcepackoverrides.common.mixin.client;

import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.server.packs.repository.PackSelectionHandler;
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
        // Count failed reloads before vanilla clears the selection, so the resolver stops adding configured packs once the retry budget is exceeded.
        PackConfigLoader.incrementFailedReloads();
    }

    @Inject(method = "clearResourcePacksOnError",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/server/packs/repository/PackRepository;setSelected(Ljava/util/Collection;)V",
                     shift = At.Shift.AFTER))
    public void clearResourcePacksOnError$applyDefaultPacks(CallbackInfo callback) {
        if (!PackConfigLoader.isFailedReloadLimitExceeded()) {
            this.resourcePackRepository.setSelected(PackSelectionHandler.getDefaultSelection(
                    this.resourcePackRepository));
        }
    }
}
