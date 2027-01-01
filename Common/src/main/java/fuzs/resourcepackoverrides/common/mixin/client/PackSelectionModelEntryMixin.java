package fuzs.resourcepackoverrides.common.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PackSelectionModel.Entry.class)
interface PackSelectionModelEntryMixin {
    @ModifyReturnValue(method = "getExtendedDescription", at = @At("RETURN"))
    default Component getExtendedDescription$replaceDescription(Component original) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.gui.screen() instanceof PackSelectionScreen screen)
                || !ResourcePackOverridesClient.isResourcePackSelectionScreen(screen)) {
            return original;
        }

        return PackOverrideManager.hasDescriptionOverride(this.getId()) ? this.getDescription() : original;
    }

    @Shadow
    String getId();

    @Shadow
    Component getDescription();
}
