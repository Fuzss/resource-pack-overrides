package fuzs.resourcepackoverrides.common.config.filter;

import com.mojang.serialization.MapCodec;

public interface PackFilter {
    boolean matches(String packId);

    MapCodec<? extends PackFilter> type();
}
