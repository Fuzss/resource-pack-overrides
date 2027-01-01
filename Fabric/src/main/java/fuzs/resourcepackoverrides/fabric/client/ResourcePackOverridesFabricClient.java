package fuzs.resourcepackoverrides.fabric.client;

import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.KeyEvent;

public class ResourcePackOverridesFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        registerEventHandlers();
    }

    private static void registerEventHandlers() {
        ScreenEvents.AFTER_INIT.register((Minecraft client, Screen screen, int scaledWidth, int scaledHeight) -> {
            if (screen instanceof PackSelectionScreen) {
                ScreenEvents.afterExtract(screen)
                        .register((Screen packSelectionScreen, GuiGraphicsExtractor guiGraphics) -> {
                            ResourcePackOverridesClient.onBeforeRenderScreen(Screens.getMinecraft(packSelectionScreen),
                                    (PackSelectionScreen) packSelectionScreen,
                                    guiGraphics);
                        });
                ScreenKeyboardEvents.afterKeyPress(screen).register((Screen packSelectionScreen, KeyEvent keyEvent) -> {
                    ResourcePackOverridesClient.onAfterKeyPressed(Screens.getMinecraft(packSelectionScreen),
                            (PackSelectionScreen) packSelectionScreen,
                            keyEvent);
                });
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(ResourcePackOverridesClient::onEndClientTick);
    }
}
