package fuzs.resourcepackoverrides.common.services;

import com.google.common.collect.ImmutableSet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

public interface ClientAbstractions {
    ClientAbstractions INSTANCE = ServiceProviderLoader.load(ClientAbstractions.class);

    ModLoader getModLoader();

    Path getConfigDirectory();

    List<Pack> getChildren(Pack pack);

    boolean isHidden(Pack pack);

    default Set<String> getProtectedIds() {
        return ImmutableSet.of(BuiltInPackSource.VANILLA_ID);
    }

    Pack.Metadata createPackMetadata(Component descriptionComponent, PackCompatibility packCompatibility, Pack.Metadata existingMetadata);

    enum ModLoader {
        FABRIC,
        NEOFORGE
    }
}
