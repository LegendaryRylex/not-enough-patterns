package dev.rylex.nep;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NepClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DARK_GUIS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DARK_GUIS = builder.translation("nep.configuration.dark_guis").define("dark_guis", false);
        SPEC = builder.build();
    }

    private NepClientConfig() {}
}
