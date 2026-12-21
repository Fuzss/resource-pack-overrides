package fuzs.resourcepackoverrides.common.config;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum PackSelectionMode implements StringRepresentable {
    ALWAYS_ON,
    ALWAYS_OFF,
    EDITABLE;

    public static final StringRepresentable.EnumCodec<PackSelectionMode> CODEC =
            StringRepresentable.fromEnum(PackSelectionMode::values);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
