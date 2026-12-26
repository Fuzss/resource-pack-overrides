package fuzs.resourcepackoverrides.common.config;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import org.junit.jupiter.api.Test;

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

    private static PackOverridesConfig decode(String json) {
        return PackOverridesConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .resultOrPartial(message -> {
                    throw new AssertionError(message);
                })
                .orElseThrow();
    }
}
