package fuzs.resourcepackoverrides.neoforge.client;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.neoforge.data.client.ModLanguageProvider;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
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
            event.addProvider(ModLanguageProvider::new);
        });
    }

    private static void registerEventHandlers(IEventBus eventBus) {
        eventBus.addListener((final ScreenEvent.Init.Post event) -> {
            if (event.getScreen() instanceof PackSelectionScreen) {
                ResourcePackOverridesClient.onScreenInit(event.getScreen());
            }
        });
        eventBus.addListener((final ScreenEvent.Render.Post event) -> {
            if (event.getScreen() instanceof PackSelectionScreen) {
                ResourcePackOverridesClient.onScreenExtract(event.getScreen());
            }
        });
        eventBus.addListener((final ScreenEvent.Closing event) -> {
            if (event.getScreen() instanceof PackSelectionScreen) {
                ResourcePackOverridesClient.onScreenRemoved(event.getScreen());
            }
        });
    }
}
