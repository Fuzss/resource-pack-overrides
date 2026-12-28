package fuzs.resourcepackoverrides.common.config;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.TestClientAbstractions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PackOverridesConfigTest {

    @Test
    void decodesNewSchema() {
        PackOverridesConfig config = decode("""
                {
                  "pack_overrides": [
                    {
                      "packs": [
                        {
                          "type": "pattern",
                          "pattern": "file/Charm_.*\\\\.zip"
                        },
                        "file/Base.zip"
                      ],
                      "overrides": {
                        "default_position": "bottom",
                        "placement": {
                          "type": "before",
                          "packs": "anchor"
                        },
                        "force_compatible": true,
                        "unlock_position": true,
                        "selection": {
                          "type": "always_on",
                          "hidden": true
                        }
                      }
                    }
                  ]
                }
                """);

        PackOverrideEntry entry = config.packOverrides().getFirst();
        assertEquals(2, entry.packs().size());
        assertTrue(entry.packs().get(0).matches("file/Charm_Foo.zip"));
        assertFalse(entry.packs().get(0).matches("file/Charm_Foo.txt"));
        assertTrue(entry.packs().get(1).matches("file/Base.zip"));
        assertFalse(entry.packs().get(1).matches("file/Base.zip2"));

        ResolvedPackOverride resolved = config.resolveOverride("file/Charm_Foo.zip");
        assertEquals(Optional.of(false), resolved.fixedPosition());
        assertEquals(Optional.of(PackCompatibility.COMPATIBLE), resolved.compatibility());
        assertEquals(Optional.of(true), resolved.isRequired());
        assertTrue(resolved.getPackSelection().isHidden());
        assertEquals(Optional.of(Pack.Position.BOTTOM), resolved.defaultPosition());
        PackPlacement placement = resolved.placement().orElseThrow();
        assertEquals(PackPlacement.Type.BEFORE, placement.type());
        PackPlacement.Anchor anchor = placement.anchor().orElseThrow();
        assertTrue(anchor.before());
        assertTrue(anchor.packs().getFirst().matches("anchor"));
    }

    @Test
    void decodesOptionalOverrides() {
        PackOverridesConfig config = decode("""
                {
                  "pack_overrides": [
                    {
                      "packs": "plain"
                    }
                  ]
                }
                """);

        PackOverrideEntry entry = config.packOverrides().getFirst();
        assertEquals(1, entry.packs().size());
        assertTrue(entry.packs().getFirst().matches("plain"));
        assertEquals(PackOverride.EMPTY, entry.overrides());
    }

    @Test
    void triStateMerge() {
        PackOverridesConfig config = decode("""
                {
                  "default_overrides": {
                    "force_compatible": true,
                    "unlock_position": true
                  },
                  "pack_overrides": [
                    {
                      "packs": "cleared",
                      "overrides": {
                        "force_compatible": false,
                        "unlock_position": false
                      }
                    },
                    {
                      "packs": "re-enabled",
                      "overrides": {
                        "force_compatible": false,
                        "unlock_position": false
                      }
                    },
                    {
                      "packs": "re-enabled",
                      "overrides": {
                        "force_compatible": true,
                        "unlock_position": true
                      }
                    }
                  ]
                }
                """);

        ResolvedPackOverride cleared = config.resolveOverride("cleared");
        assertEquals(Optional.empty(), cleared.compatibility());
        assertEquals(Optional.empty(), cleared.fixedPosition());

        ResolvedPackOverride reEnabled = config.resolveOverride("re-enabled");
        assertEquals(Optional.of(PackCompatibility.COMPATIBLE), reEnabled.compatibility());
        assertEquals(Optional.of(false), reEnabled.fixedPosition());
    }

    @Test
    void protectedPackCanBeHidden(@TempDir Path configDirectory) {
        TestClientAbstractions.setConfigDirectory(configDirectory);
        PackOverride disabled = new PackOverride(Optional.empty(),
                Optional.empty(),
                Optional.of(PackSelection.Disabled.DEFAULT),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        try {
            for (PackSelection selection : List.of(PackSelection.Disabled.DEFAULT, new PackSelection.AlwaysOn(true))) {
                PackOverride protectedOverride = new PackOverride(Optional.empty(),
                        Optional.empty(),
                        Optional.of(selection),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty());
                PackOverridesConfig config = new PackOverridesConfig(Optional.empty(),
                        Optional.empty(),
                        List.of(),
                        List.of(new PackOverrideEntry(List.of(new PackFilter.Name("vanilla")), protectedOverride),
                                new PackOverrideEntry(List.of(new PackFilter.Name("disabled_pack")), disabled)));
                PackConfigLoader.save(config);
                assertTrue(PackConfigLoader.isHidden("vanilla"));
                assertTrue(PackConfigLoader.isHidden("disabled_pack"));
            }
        } finally {
            PackConfigLoader.save(PackOverridesConfig.DEFAULT);
        }
    }

    @Test
    void resolvesDescriptionOverride() {
        Component description = Component.literal("Custom description");
        PackOverride override = new PackOverride(Optional.empty(),
                Optional.of(description),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        PackOverridesConfig config = new PackOverridesConfig(Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(new PackOverrideEntry(List.of(new PackFilter.Name("file/Base.zip")), override)));
        assertEquals(Optional.of(description), config.resolveOverride("file/Base.zip").description());
    }

    private static PackOverridesConfig decode(String json) {
        return PackOverridesConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .resultOrPartial(message -> {
                    throw new AssertionError(message);
                })
                .orElseThrow();
    }
}
