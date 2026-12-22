package fuzs.resourcepackoverrides.common.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.util.CodecExtras;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.packs.repository.Pack;

import java.util.Optional;

public record PackOverride(Optional<Component> title,
                           Optional<Component> description,
                           Optional<Pack.Position> defaultPosition,
                           Optional<Boolean> forceCompatible,
                           Optional<Boolean> fixedPosition,
                           Optional<Boolean> hidden,
                           Optional<PackSelectionMode> selection) {
    public static final PackOverride EMPTY = new PackOverride(Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());
    private static final Codec<Pack.Position> POSITION_CODEC = CodecExtras.fromEnum(Pack.Position::values);
    public static final Codec<PackOverride> CODEC = RecordCodecBuilder.create((RecordCodecBuilder.Instance<PackOverride> instance) -> {
        return instance.group(ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(PackOverride::title),
                        ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(PackOverride::description),
                        POSITION_CODEC.optionalFieldOf("default_position").forGetter(PackOverride::defaultPosition),
                        Codec.BOOL.optionalFieldOf("force_compatible").forGetter(PackOverride::forceCompatible),
                        Codec.BOOL.optionalFieldOf("fixed_position").forGetter(PackOverride::fixedPosition),
                        Codec.BOOL.optionalFieldOf("hidden").forGetter(PackOverride::hidden),
                        PackSelectionMode.CODEC.optionalFieldOf("selection").forGetter(PackOverride::selection))
                .apply(instance, PackOverride::new);
    });

    public Optional<PackSelectionMode> effectiveSelection() {
        if (this.fixedPosition.orElse(false)) {
            return Optional.of(PackSelectionMode.ALWAYS_ON);
        }

        return this.selection;
    }

    public boolean isHidden() {
        return this.hidden().orElse(false)
                || this.effectiveSelection().orElse(PackSelectionMode.EDITABLE) == PackSelectionMode.ALWAYS_OFF;
    }

    public PackOverride merge(PackOverride other) {
        Optional<Pack.Position> defaultPosition =
                other.defaultPosition.isPresent() ? other.defaultPosition : this.defaultPosition;
        Optional<Boolean> fixedPosition = other.fixedPosition.isPresent() ? other.fixedPosition : this.fixedPosition;
        Optional<PackSelectionMode> selection = other.selection.isPresent() ? other.selection : this.selection;

        return new PackOverride(other.title.isPresent() ? other.title : this.title,
                other.description.isPresent() ? other.description : this.description,
                defaultPosition,
                other.forceCompatible.isPresent() ? other.forceCompatible : this.forceCompatible,
                fixedPosition,
                other.hidden.isPresent() ? other.hidden : this.hidden,
                selection);
    }
}
