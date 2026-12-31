package fuzs.resourcepackoverrides.common.config.override;

import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public record ResolvedPackOverride(Optional<Component> title,
                                   Optional<Component> description,
                                   Optional<Pack.Position> defaultPosition,
                                   Optional<PackPlacement> placement,
                                   Optional<Boolean> fixedPosition,
                                   Optional<PackCompatibility> compatibility,
                                   Optional<PackSelection> selection) {
    public static final ResolvedPackOverride EMPTY = from(PackOverride.EMPTY);

    public static ResolvedPackOverride from(PackOverride override) {
        Optional<PackCompatibility> compatibility =
                override.forceCompatible().orElse(false) ? Optional.of(PackCompatibility.COMPATIBLE) : Optional.empty();
        Optional<Boolean> fixedPosition =
                override.unlockPosition().orElse(false) ? Optional.of(false) : Optional.empty();
        return new ResolvedPackOverride(override.title(),
                override.description(),
                override.defaultPosition(),
                override.placement(),
                fixedPosition,
                compatibility,
                override.selection());
    }

    public PackSelection getPackSelection() {
        return this.selection.orElse(PackSelection.Editable.DEFAULT);
    }

    public Optional<Boolean> isRequired() {
        return this.selection.map(PackSelection::isRequired);
    }

    public void apply(Pack pack, boolean includeConfiguredPacks, Consumer<String> warnings) {
        boolean protectedPack = ClientAbstractions.INSTANCE.getProtectedIds().contains(pack.getId());
        Optional<PackSelection> selection = this.selection();
        if (protectedPack && selection.isPresent() && !selection.get().isRequired()) {
            warnings.accept(
                    "Ignoring unsafe selection override " + selection.get() + " for protected pack " + pack.getId()
                            + "; protected packs must remain required");
        }

        if (this.title().isPresent() && !Objects.equals(this.title().get(), pack.getTitle())) {
            pack.location = new PackLocationInfo(pack.location.id(),
                    this.title().get(),
                    pack.location.source(),
                    pack.location.knownPackInfo());
        }

        // Suppressed always-on overrides keep the original required flag so failed reloads do not re-insert configured packs.
        boolean required = protectedPack || (!includeConfiguredPacks
                && this.getPackSelection().type() == PackSelection.Type.ALWAYS_ON) ? pack.isRequired() :
                this.isRequired().orElse(pack.isRequired());
        Pack.Position defaultPosition = this.defaultPosition().orElse(pack.getDefaultPosition());
        boolean fixedPosition = this.fixedPosition().orElse(pack.isFixedPosition());
        if (required != pack.isRequired() || defaultPosition != pack.getDefaultPosition()
                || fixedPosition != pack.isFixedPosition()) {
            pack.selectionConfig = new PackSelectionConfig(required, defaultPosition, fixedPosition);
        }

        Component description = this.description().orElse(pack.getDescription());
        PackCompatibility compatibility = this.compatibility().orElse(pack.getCompatibility());
        if (!Objects.equals(description, pack.getDescription()) || !Objects.equals(compatibility,
                pack.getCompatibility())) {
            pack.metadata = ClientAbstractions.INSTANCE.createPackMetadata(description, compatibility, pack.metadata);
        }
    }
}
