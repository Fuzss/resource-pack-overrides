package fuzs.resourcepackoverrides.fabric.services;

import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.nio.file.Path;
import java.util.List;

public final class FabricClientAbstractions implements ClientAbstractions {

    @Override
    public ModLoader getModLoader() {
        return ModLoader.FABRIC;
    }

    @Override
    public Path getConfigDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public List<Pack> getChildren(Pack pack) {
        return List.of();
    }

    @Override
    public boolean isHidden(Pack pack) {
        return false;
    }

    @Override
    public Pack.Metadata createPackMetadata(Component descriptionComponent, PackCompatibility packCompatibility, Pack.Metadata existingMetadata) {
        return new Pack.Metadata(descriptionComponent,
                packCompatibility,
                existingMetadata.requestedFeatures(),
                existingMetadata.overlays());
    }
}
