package fuzs.resourcepackoverrides.neoforge.services;

import com.google.common.collect.ImmutableSet;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.resource.ResourcePackLoader;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

public class NeoForgeClientAbstractions implements ClientAbstractions {

    @Override
    public ModLoader getModLoader() {
        return ModLoader.NEOFORGE;
    }

    @Override
    public Path getConfigDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public List<Pack> getChildren(Pack pack) {
        return pack.getChildren();
    }

    @Override
    public boolean isHidden(Pack pack) {
        return pack.isHidden();
    }

    @Override
    public Set<String> getProtectedIds() {
        return ImmutableSet.<String>builder()
                .addAll(ClientAbstractions.super.getProtectedIds())
                .add(ResourcePackLoader.MOD_RESOURCES_ID)
                .build();
    }

    @Override
    public Pack.Metadata createPackMetadata(Component descriptionComponent, PackCompatibility packCompatibility, Pack.Metadata existingMetadata) {
        return new Pack.Metadata(descriptionComponent,
                packCompatibility,
                existingMetadata.requestedFeatures(),
                existingMetadata.overlays(),
                existingMetadata.isHidden());
    }
}
