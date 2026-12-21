package fuzs.resourcepackoverrides.common.server.packs.repository;

import fuzs.resourcepackoverrides.common.config.PackOverride;
import fuzs.resourcepackoverrides.common.config.PackSelectionMode;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.util.Objects;

public final class PackOverrideApplier {

    private PackOverrideApplier() {
        // NO-OP
    }

    public static void apply(Pack pack, PackOverride override) {
        if (override.title().isPresent() && !Objects.equals(override.title().get(), pack.getTitle())) {
            pack.location = new PackLocationInfo(pack.location.id(),
                    override.title().get(),
                    pack.location.source(),
                    pack.location.knownPackInfo());
        }

        boolean required = override.selection().map((PackSelectionMode selection) -> {
            return selection == PackSelectionMode.ALWAYS_ON;
        }).orElse(pack.isRequired());
        Pack.Position defaultPosition = override.defaultPosition().orElse(pack.getDefaultPosition());
        boolean fixedPosition = override.fixedPosition().orElse(pack.isFixedPosition());
        if (required != pack.isRequired() || defaultPosition != pack.getDefaultPosition()
                || fixedPosition != pack.isFixedPosition()) {
            pack.selectionConfig = new PackSelectionConfig(required, defaultPosition, fixedPosition);
        }

        Component description = override.description().orElse(pack.getDescription());
        PackCompatibility compatibility =
                override.forceCompatible().orElse(false) ? PackCompatibility.COMPATIBLE : pack.getCompatibility();
        boolean hidden = override.hidden().orElse(ClientAbstractions.INSTANCE.isPackHidden(pack));
        if (!Objects.equals(description, pack.getDescription()) || !Objects.equals(compatibility,
                pack.getCompatibility()) || hidden != ClientAbstractions.INSTANCE.isPackHidden(pack)) {
            pack.metadata = ClientAbstractions.INSTANCE.createPackInfo(description,
                    compatibility,
                    pack.getRequestedFeatures(),
                    pack.metadata.overlays(),
                    hidden);
            ClientAbstractions.INSTANCE.setPackHidden(pack, hidden);
        }
    }
}
