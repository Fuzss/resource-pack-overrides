package fuzs.resourcepackoverrides.common.config.filter;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;

import java.util.regex.Pattern;

public record PatternPackFilter(Pattern pattern) implements PackFilter {
    public static final MapCodec<PatternPackFilter> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.PATTERN.fieldOf("pattern").forGetter(PatternPackFilter::pattern))
            .apply(instance, PatternPackFilter::new));

    @Override
    public boolean matches(String packId) {
        return this.pattern.matcher(packId).matches();
    }

    @Override
    public MapCodec<? extends PackFilter> type() {
        return MAP_CODEC;
    }
}
