package fuzs.resourcepackoverrides.common.config.override;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

public record PackOverrideEntry(List<PackFilter> packs, PackOverride overrides) {
    public static final Codec<PackOverrideEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(PackFilter.LIST_CODEC.fieldOf(
                            "packs").forGetter(PackOverrideEntry::packs),
                    PackOverride.CODEC.optionalFieldOf("overrides", PackOverride.EMPTY).forGetter(PackOverrideEntry::overrides))
            .apply(instance, PackOverrideEntry::new));

    public PackOverrideEntry {
        if (packs.isEmpty()) {
            throw new IllegalArgumentException("Pack override filter must not be empty");
        }

        packs = List.copyOf(packs);
    }

    public boolean matches(String packId) {
        return this.packs.stream().anyMatch(filter -> filter.matches(packId));
    }

    public void validate(Collection<String> availableIds, Consumer<String> warnings) {
        for (PackFilter filter : this.packs) {
            if (availableIds.stream().noneMatch(filter::matches)) {
                warnings.accept("Pack override filter " + filter.displayValue() + " did not match any available pack");
            }
        }

        this.overrides.validate(availableIds, warnings);
    }
}
