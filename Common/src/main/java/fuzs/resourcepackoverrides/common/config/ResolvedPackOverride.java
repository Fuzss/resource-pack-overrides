package fuzs.resourcepackoverrides.common.config;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.util.Optional;

public record ResolvedPackOverride(Optional<Component> title,
                                   Optional<Component> description,
                                   Optional<Pack.Position> defaultPosition,
                                   Optional<Boolean> fixedPosition,
                                   Optional<PackCompatibility> compatibility,
                                   Optional<Boolean> required,
                                   boolean hidden,
                                   PackSelectionMode selection) {
    public static ResolvedPackOverride from(PackOverride override) {
        Optional<PackSelectionMode> effectiveSelection =
                override.fixedPosition().orElse(false) ? Optional.of(PackSelectionMode.ALWAYS_ON) :
                        override.selection();
        Optional<PackCompatibility> compatibility =
                override.forceCompatible().orElse(false) ? Optional.of(PackCompatibility.COMPATIBLE) : Optional.empty();
        Optional<Boolean> required = effectiveSelection.map((PackSelectionMode selection) -> {
            return selection == PackSelectionMode.ALWAYS_ON;
        });
        return new ResolvedPackOverride(override.title(),
                override.description(),
                override.defaultPosition(),
                override.fixedPosition(),
                compatibility,
                required,
                override.hidden().orElse(false),
                effectiveSelection.orElse(PackSelectionMode.EDITABLE));
    }

    public boolean isHidden() {
        return this.hidden || this.selection() == PackSelectionMode.ALWAYS_OFF;
    }
}
