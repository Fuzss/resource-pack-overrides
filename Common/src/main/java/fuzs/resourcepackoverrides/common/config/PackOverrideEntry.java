package fuzs.resourcepackoverrides.common.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.config.filter.PackFilter;
import fuzs.resourcepackoverrides.common.config.filter.PackFilters;
import net.minecraft.util.ExtraCodecs;

import java.util.List;

public record PackOverrideEntry(List<PackFilter> packs, PackOverride overrides) {
    public static final Codec<PackOverrideEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.compactListCodec(PackFilters.CODEC, ExtraCodecs.nonEmptyList(PackFilters.CODEC.listOf()))
                    .fieldOf("packs")
                    .forGetter(PackOverrideEntry::packs),
            PackOverride.CODEC.fieldOf("overrides").forGetter(PackOverrideEntry::overrides))
            .apply(instance, PackOverrideEntry::new));

    public PackOverrideEntry {
        packs = List.copyOf(packs);
    }
}
