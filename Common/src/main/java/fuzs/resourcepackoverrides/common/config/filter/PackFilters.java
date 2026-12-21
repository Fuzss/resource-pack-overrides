package fuzs.resourcepackoverrides.common.config.filter;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Util;

import java.util.function.Function;

public final class PackFilters {
    private static final ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends PackFilter>> ID_MAPPER = Util.make(
            new ExtraCodecs.LateBoundIdMapper<>(),
            (ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends PackFilter>> idMapper) -> {
                idMapper.put(ResourcePackOverrides.id("name"), NamePackFilter.MAP_CODEC);
                idMapper.put(ResourcePackOverrides.id("pattern"), PatternPackFilter.MAP_CODEC);
            });
    public static final Codec<PackFilter> DISPATCH_CODEC = ID_MAPPER.codec(Identifier.CODEC)
            .dispatch(PackFilter::type, Function.identity());
    public static final Codec<PackFilter> CODEC = Codec.either(Codec.STRING, DISPATCH_CODEC)
            .xmap((Either<String, PackFilter> either) -> {
                return either.map(NamePackFilter::new, Function.identity());
            }, (PackFilter packFilter) -> {
                return packFilter instanceof NamePackFilter namePackFilter ? Either.left(namePackFilter.name()) :
                        Either.right(packFilter);
            });

    private PackFilters() {
        // NO-OP
    }
}
