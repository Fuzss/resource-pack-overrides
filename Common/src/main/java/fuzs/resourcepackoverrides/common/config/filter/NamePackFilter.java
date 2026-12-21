package fuzs.resourcepackoverrides.common.config.filter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record NamePackFilter(String name) implements PackFilter {
    public static final MapCodec<NamePackFilter> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(NamePackFilter::name)).apply(instance, NamePackFilter::new));

    @Override
    public boolean matches(String packId) {
        return this.name.equals(packId);
    }

    @Override
    public MapCodec<? extends PackFilter> type() {
        return MAP_CODEC;
    }
}
