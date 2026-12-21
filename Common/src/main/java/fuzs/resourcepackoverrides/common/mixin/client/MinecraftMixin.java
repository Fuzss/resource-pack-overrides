package fuzs.resourcepackoverrides.common.mixin.client;

import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "clearResourcePacksOnError",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/server/packs/repository/PackRepository;setSelected(Ljava/util/Collection;)V"))
    public void clearResourcePacksOnError$trackFailedReloads(CallbackInfo callback) {
        // Count failed reloads before vanilla clears the selection, so the resolver stops re-adding defaults once the retry budget is exceeded.
        PackConfigLoader.incrementFailedReloads();
    }
}
