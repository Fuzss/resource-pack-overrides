package fuzs.resourcepackoverrides.common.services;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.nio.file.Path;
import java.util.List;

public interface ClientAbstractions {
    ClientAbstractions INSTANCE = ServiceProviderLoader.load(ClientAbstractions.class);

    ModLoader getModLoader();

    Path getConfigDirectory();

    List<Pack> getChildren(Pack pack);

    boolean isHidden(Pack pack);

    Pack.Metadata createPackMetadata(Component descriptionComponent, PackCompatibility packCompatibility, Pack.Metadata existingMetadata);

    enum ModLoader {
        FABRIC, NEOFORGE
    }
}
