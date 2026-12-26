package fuzs.resourcepackoverrides.common.services;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.nio.file.Path;
import java.util.List;

public final class TestClientAbstractions implements ClientAbstractions {
    private static Path configDirectory = Path.of(".");

    public static void setConfigDirectory(Path configDirectory) {
        TestClientAbstractions.configDirectory = configDirectory;
    }

    @Override
    public ModLoader getModLoader() {
        return ModLoader.FABRIC;
    }

    @Override
    public Path getConfigDirectory() {
        return configDirectory;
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
