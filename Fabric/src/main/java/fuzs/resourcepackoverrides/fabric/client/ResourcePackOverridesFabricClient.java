package fuzs.resourcepackoverrides.fabric.client;

import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;

public class ResourcePackOverridesFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        registerEventHandlers();
    }

    private static void registerEventHandlers() {
        ScreenEvents.AFTER_INIT.register((Minecraft client, Screen screen, int scaledWidth, int scaledHeight) -> {
            if (!(screen instanceof PackSelectionScreen)) {
                return;
            }

            ResourcePackOverridesClient.onScreenInit(screen);
            ScreenEvents.afterExtract(screen).register((Screen packSelectionScreen, GuiGraphicsExtractor graphics) -> {
                ResourcePackOverridesClient.onScreenExtract(packSelectionScreen);
            });
            ScreenEvents.remove(screen).register(ResourcePackOverridesClient::onScreenRemoved);
        });
    }
}
