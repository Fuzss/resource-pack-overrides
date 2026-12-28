package fuzs.resourcepackoverrides.common.config.override;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import net.minecraft.util.ExtraCodecs;

import java.util.List;

public record PackOverrideEntry(List<PackFilter> packs, PackOverride overrides) {
    public static final Codec<PackOverrideEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.compactListCodec(PackFilter.CODEC, ExtraCodecs.nonEmptyList(PackFilter.CODEC.listOf()))
                    .fieldOf("packs")
                    .forGetter(PackOverrideEntry::packs),
            PackOverride.CODEC.optionalFieldOf("overrides", PackOverride.EMPTY)
                    .forGetter(PackOverrideEntry::overrides))
            .apply(instance, PackOverrideEntry::new));

    public PackOverrideEntry {
        packs = List.copyOf(packs);
    }
}
