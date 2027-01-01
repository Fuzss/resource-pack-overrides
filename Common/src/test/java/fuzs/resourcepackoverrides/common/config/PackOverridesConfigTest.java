package fuzs.resourcepackoverrides.common.config;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.config.legacy.LegacyConfigReader;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.TestClientAbstractions;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PackOverridesConfigTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void decodesAndResolvesOverrides() {
        PackOverridesConfig config = decode("""
                {
                  "default_overrides": {
                    "description": { "text": "Default Description" },
                    "force_compatible": true
                  },
                  "pack_overrides": [
                    {
                      "packs": [
                        { "type": "pattern", "pattern": "file/Charm_.*\\\\.zip" },
                        "file/Base.zip"
                      ],
                      "overrides": {
                        "description": { "text": "Configured Description" },
                        "default_position": "bottom",
                        "placement": {
                          "type": "before",
                          "packs": "anchor"
                        },
                        "unlock_position": true,
                        "selection": {
                          "type": "always_on",
                          "hidden": true
                        }
                      }
                    },
                    {
                      "packs": "plain"
                    },
                    {
                      "packs": "disabled",
                      "overrides": { "selection": "disabled" }
                    }
                  ]
                }
                """);

        PackOverrideEntry entry = config.packOverrides().getFirst();
        assertEquals(2, entry.packs().size());
        assertTrue(entry.packs().get(0).matches("file/Charm_Foo.zip"));
        assertFalse(entry.packs().get(0).matches("file/Charm_Foo.txt"));
        assertTrue(entry.packs().get(1).matches("file/Base.zip"));
        assertEquals(PackOverride.EMPTY, config.packOverrides().get(1).overrides());

        ResolvedPackOverride resolved = config.resolveOverride("file/Charm_Foo.zip");
        assertEquals(Optional.of("Configured Description"), resolved.description().map(Component::getString));
        assertEquals(Optional.of(Pack.Position.BOTTOM), resolved.defaultPosition());
        assertEquals(new PackSelection.AlwaysOn(true), resolved.getPackSelection());
        assertEquals(Optional.of(true), resolved.isRequired());
        assertEquals(Optional.of(PackCompatibility.COMPATIBLE), resolved.compatibility());
        assertEquals(Optional.of(false), resolved.fixedPosition());
        PackPlacement.Anchor anchor = resolved.placement().flatMap(PackPlacement::anchor).orElseThrow();
        assertTrue(anchor.before());
        assertTrue(anchor.packs().getFirst().matches("anchor"));
        assertEquals(PackSelection.Disabled.DEFAULT, config.resolveOverride("disabled").getPackSelection());
        assertEquals(Optional.of("Default Description"),
                config.resolveOverride("other").description().map(Component::getString));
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
    void validatesFiltersAndWarnsOnce() {
        PackOverridesConfig config = decode("""
                {
                  "default_overrides": {
                    "placement": {
                      "type": "before",
                      "packs": "default.anchor"
                    }
                  },
                  "default_packs": [
                    "default.missing",
                    "pack.one"
                  ],
                  "pack_overrides": [
                    {
                      "packs": [
                        "pack.one",
                        { "type": "pattern", "pattern": "missing\\\\..*" }
                      ],
                      "overrides": {
                        "placement": {
                          "type": "before",
                          "packs": "anchor.missing"
                        }
                      }
                    },
                    {
                      "packs": { "type": "pattern", "pattern": "file/.*" }
                    },
                    {
                      "packs": "no.match",
                      "overrides": {
                        "placement": {
                          "type": "before",
                          "packs": "unmatched.anchor"
                        }
                      }
                    }
                  ]
                }
                """);
        List<String> availableIds = List.of("pack.one", "file/a.zip", "file/b.zip");
        List<String> warnings = new ArrayList<>();
        config.validate(availableIds, warnings::add);
        assertEquals(List.of(
                "Placement anchor filter default.anchor did not match any available pack",
                "Pack override filter missing\\..* did not match any available pack",
                "Placement anchor filter anchor.missing did not match any available pack",
                "Pack override filter no.match did not match any available pack",
                "Placement anchor filter unmatched.anchor did not match any available pack"), warnings);

        warnings.clear();
        assertEquals(List.of("pack.one"), config.resolveDefaultPacks(availableIds, warnings::add));
        assertEquals(List.of("Default pack filter default.missing did not match any available pack"), warnings);

        warnings.clear();
        config.validate(availableIds, warnings::add);
        config.resolveDefaultPacks(availableIds, warnings::add);
        assertEquals(1L,
                warnings.stream().filter(message -> message.startsWith("Default pack filter")).count(),
                "default pack warnings have a single owner");
    }

    @Test
    void protectedPackCanBeHidden() {
        PackOverride protectedOverride = new PackOverride(Optional.empty(),
                Optional.empty(),
                Optional.of(new PackSelection.AlwaysOn(true)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        PackOverride disabled = new PackOverride(Optional.empty(),
                Optional.empty(),
                Optional.of(PackSelection.Disabled.DEFAULT),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        PackOverridesConfig config = new PackOverridesConfig(Optional.empty(),
                PackOverride.EMPTY,
                List.of(),
                List.of(new PackOverrideEntry(List.of(new PackFilter.Name("vanilla")), protectedOverride),
                        new PackOverrideEntry(List.of(new PackFilter.Name("disabled_pack")), disabled)),
                false);
        assertTrue(config.resolveOverride("vanilla").getPackSelection().isHidden());
        assertTrue(config.resolveOverride("disabled_pack").getPackSelection().isHidden());
    }

    @Test
    void loadsInvalidAndValidFiles(@TempDir Path tempDir) throws IOException {
        TestClientAbstractions.setConfigDirectory(tempDir);
        Path path = tempDir.resolve(PackConfigLoader.FILE_NAME);
        Files.writeString(path, "{ invalid");
        List<String> warnings = new ArrayList<>();
        assertEquals(PackOverridesConfig.EMPTY, PackConfigLoader.load(warnings::add));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("Unable to read")));

        PackOverridesConfig config = new PackOverridesConfig(Optional.of(2),
                PackOverride.EMPTY,
                List.of(new PackFilter.Name("file/Base.zip")),
                List.of(),
                false);
        PackConfigLoader.write(config, path);
        warnings.clear();
        assertEquals(config, PackConfigLoader.load(warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void debugFlagDecodesAndRoundTrips(@TempDir Path tempDir) throws IOException {
        assertFalse(decode("{}").debug());
        assertTrue(decode("""
                {
                  "debug": true
                }
                """).debug());
        PackOverridesConfig legacy = new PackOverridesConfig(Optional.empty(),
                PackOverride.EMPTY,
                List.of(),
                List.of());
        assertFalse(legacy.debug());

        PackOverridesConfig config = new PackOverridesConfig(Optional.empty(),
                PackOverride.EMPTY,
                List.of(),
                List.of(),
                true);
        TestClientAbstractions.setConfigDirectory(tempDir);
        Path path = tempDir.resolve(PackConfigLoader.FILE_NAME);
        PackConfigLoader.write(config, path);
        List<String> warnings = new ArrayList<>();
        assertEquals(config, PackConfigLoader.load(warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void convertsLegacyConfigWhenV3Missing(@TempDir Path tempDir) throws IOException {
        TestClientAbstractions.setConfigDirectory(tempDir);
        Path legacyPath = tempDir.resolve(LegacyConfigReader.FILE_NAME);
        String legacyContent = """
                {
                  "schema_version": "2",
                  "failed_reloads_per_session": 4,
                  "default_packs": [
                    "pack.one",
                    "pack.two"
                  ],
                  "default_overrides": {
                    "force_compatible": true
                  }
                }
                """;
        Files.writeString(legacyPath, legacyContent);
        List<String> warnings = new ArrayList<>();
        PackOverridesConfig config = PackConfigLoader.load(warnings::add);
        assertEquals(Optional.of(4), config.failedReloadsPerSession());
        assertEquals(Optional.of(true), config.defaultOverrides().forceCompatible());
        assertEquals(List.of(new PackFilter.Name("pack.two"), new PackFilter.Name("pack.one")),
                config.defaultPacks());
        assertTrue(config.packOverrides().isEmpty());
        assertFalse(config.debug());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("Deprecated config file")));
        assertTrue(Files.exists(tempDir.resolve(PackConfigLoader.FILE_NAME)));
        assertEquals(legacyContent, Files.readString(legacyPath));

        warnings.clear();
        assertEquals(config, PackConfigLoader.load(warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void prefersV3ConfigOverLegacy(@TempDir Path tempDir) throws IOException {
        TestClientAbstractions.setConfigDirectory(tempDir);
        Files.writeString(tempDir.resolve(LegacyConfigReader.FILE_NAME), """
                {
                  "schema_version": "2",
                  "default_packs": [
                    "legacy.pack"
                  ]
                }
                """);
        PackOverridesConfig v3Config = new PackOverridesConfig(Optional.of(1),
                PackOverride.EMPTY,
                List.of(new PackFilter.Name("v3.pack")),
                List.of(),
                false);
        PackConfigLoader.write(v3Config, tempDir.resolve(PackConfigLoader.FILE_NAME));
        List<String> warnings = new ArrayList<>();
        assertEquals(v3Config, PackConfigLoader.load(warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void createsDefaultConfigWhenBothFilesMissing(@TempDir Path tempDir) {
        TestClientAbstractions.setConfigDirectory(tempDir);
        List<String> warnings = new ArrayList<>();
        PackOverridesConfig config = PackConfigLoader.load(warnings::add);
        assertEquals(Optional.of(PackOverridesConfig.DEFAULT_FAILED_RELOADS_PER_SESSION),
                config.failedReloadsPerSession());
        assertEquals(Optional.of(true), config.defaultOverrides().forceCompatible());
        assertTrue(config.defaultPacks().isEmpty());
        assertTrue(config.packOverrides().isEmpty());
        assertFalse(config.debug());
        assertTrue(Files.exists(tempDir.resolve(PackConfigLoader.FILE_NAME)));
        assertFalse(Files.exists(tempDir.resolve(LegacyConfigReader.FILE_NAME)));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void returnsEmptyAndDoesNotWriteV3OnInvalidLegacy(@TempDir Path tempDir) throws IOException {
        TestClientAbstractions.setConfigDirectory(tempDir);
        Path legacyPath = tempDir.resolve(LegacyConfigReader.FILE_NAME);
        Files.writeString(legacyPath, "{ invalid");
        List<String> warnings = new ArrayList<>();
        assertEquals(PackOverridesConfig.EMPTY, PackConfigLoader.load(warnings::add));
        assertFalse(Files.exists(tempDir.resolve(PackConfigLoader.FILE_NAME)));
        assertEquals("{ invalid", Files.readString(legacyPath));
        assertFalse(warnings.isEmpty());
    }

    private static PackOverridesConfig decode(String json) {
        return PackOverridesConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .resultOrPartial(message -> {
                    throw new AssertionError(message);
                })
                .orElseThrow();
    }
}
