package fuzs.resourcepackoverrides.neoforge.client;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.handler.PackActionsHandler;
import fuzs.resourcepackoverrides.neoforge.data.client.ModLanguageProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.data.PackOutput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@Mod(value = ResourcePackOverrides.MOD_ID, dist = Dist.CLIENT)
public class ResourcePackOverridesNeoForgeClient {

    public ResourcePackOverridesNeoForgeClient(ModContainer modContainer) {
        registerLoadingHandlers(modContainer.getEventBus());
        registerEventHandlers(NeoForge.EVENT_BUS);
    }

    private static void registerLoadingHandlers(IEventBus eventBus) {
        eventBus.addListener((final GatherDataEvent.Client event) -> {
            event.addProvider((PackOutput output) -> new ModLanguageProvider(ResourcePackOverrides.MOD_ID, output));
        });
    }

    private static void registerEventHandlers(IEventBus eventBus) {
        eventBus.addListener((final ScreenEvent.Render.Post event) -> {
            if (event.getScreen() instanceof PackSelectionScreen screen) {
                PackActionsHandler.onBeforeRenderScreen(screen.getMinecraft(),
                        screen,
                        event.getGuiGraphics());
            }
        });
        eventBus.addListener((final ScreenEvent.KeyPressed.Post event) -> {
            if (event.getScreen() instanceof PackSelectionScreen screen) {
                PackActionsHandler.onAfterKeyPressed(screen.getMinecraft(), screen, event.getKeyEvent());
            }
        });
        eventBus.addListener((final ClientTickEvent.Post event) -> {
            PackActionsHandler.onEndClientTick(Minecraft.getInstance());
        });
    }
}
