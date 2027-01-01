package fuzs.resourcepackoverrides.common.config.legacy;

import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.repository.Pack;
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

class LegacyConfigReaderTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void convertsSchema2Config(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve(LegacyConfigReader.FILE_NAME);
        Files.writeString(path, """
                {
                  "schema_version": "2",
                  "failed_reloads_per_session": 3,
                  "default_packs": [
                    "pack.base",
                    "pack.top"
                  ],
                  "default_overrides": {
                    "title": "\\\"Default Title\\\"",
                    "force_compatible": true
                  },
                  "pack_overrides": {
                    "group.one": [
                      "pack.a",
                      "pack.b"
                    ],
                    "direct.pack": {
                      "description": "\\\"Configured Description\\\"",
                      "default_position": "bottom",
                      "force_compatible": true,
                      "fixed_position": false,
                      "required": true,
                      "hidden": true
                    },
                    "$$group.one": {
                      "title": "\\\"Group Title\\\"",
                      "default_position": "TOP",
                      "required": true
                    },
                    "fixed.true": {
                      "fixed_position": true
                    },
                    "hidden.only": {
                      "hidden": true
                    },
                    "$$missing": {
                      "title": "\\\"Missing Group\\\""
                    }
                  }
                }
                """);
        List<String> warnings = new ArrayList<>();
        PackOverridesConfig config = LegacyConfigReader.read(path, warnings::add);

        assertEquals(Optional.of(3), config.failedReloadsPerSession());
        assertEquals(List.of(new PackFilter.Name("pack.top"), new PackFilter.Name("pack.base")),
                config.defaultPacks());
        assertEquals(Optional.of("Default Title"),
                config.defaultOverrides().title().map(component -> component.getString()));
        assertEquals(Optional.of(true), config.defaultOverrides().forceCompatible());
        assertFalse(config.debug());

        assertEquals(4, config.packOverrides().size());
        PackOverrideEntry direct = config.packOverrides().get(0);
        assertEquals(List.of(new PackFilter.Name("direct.pack")), direct.packs());
        assertEquals(Optional.of("Configured Description"),
                direct.overrides().description().map(component -> component.getString()));
        assertEquals(Optional.of(new PackSelection.AlwaysOn(true)), direct.overrides().selection());
        assertEquals(Optional.of(Pack.Position.BOTTOM), direct.overrides().defaultPosition());
        assertEquals(Optional.empty(), direct.overrides().placement());
        assertEquals(Optional.of(true), direct.overrides().forceCompatible());
        assertEquals(Optional.of(true), direct.overrides().unlockPosition());

        PackOverrideEntry group = config.packOverrides().get(1);
        assertEquals(List.of(new PackFilter.Name("pack.a"), new PackFilter.Name("pack.b")), group.packs());
        assertEquals(Optional.of("Group Title"),
                group.overrides().title().map(component -> component.getString()));
        assertEquals(Optional.of(PackSelection.AlwaysOn.DEFAULT), group.overrides().selection());
        assertEquals(Optional.of(Pack.Position.TOP), group.overrides().defaultPosition());
        assertEquals(Optional.empty(), group.overrides().forceCompatible());
        assertEquals(Optional.empty(), group.overrides().unlockPosition());

        PackOverrideEntry fixedTrue = config.packOverrides().get(2);
        assertEquals(List.of(new PackFilter.Name("fixed.true")), fixedTrue.packs());
        assertEquals(PackOverride.EMPTY, fixedTrue.overrides());

        PackOverrideEntry hiddenOnly = config.packOverrides().get(3);
        assertEquals(List.of(new PackFilter.Name("hidden.only")), hiddenOnly.packs());
        assertEquals(Optional.of(new PackSelection.AlwaysOn(true)), hiddenOnly.overrides().selection());

        assertEquals(3, warnings.size());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("fixed_position")));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("hidden")));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("Unknown legacy pack override group")));
    }

    @Test
    void supportsSchema1GroupPrefix(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve(LegacyConfigReader.FILE_NAME);
        Files.writeString(path, """
                {
                  "schema_version": "1",
                  "pack_overrides": {
                    "legacy.group": [
                      "legacy.one",
                      "legacy.two"
                    ],
                    "$legacy.group": {
                      "title": "\\\"Legacy Title\\\""
                    }
                  }
                }
                """);
        List<String> warnings = new ArrayList<>();
        PackOverridesConfig config = LegacyConfigReader.read(path, warnings::add);

        assertEquals(Optional.empty(), config.failedReloadsPerSession());
        assertEquals(List.of(), config.defaultPacks());
        assertEquals(PackOverride.EMPTY, config.defaultOverrides());
        assertEquals(1, config.packOverrides().size());
        PackOverrideEntry entry = config.packOverrides().getFirst();
        assertEquals(List.of(new PackFilter.Name("legacy.one"), new PackFilter.Name("legacy.two")),
                entry.packs());
        assertEquals(Optional.of("Legacy Title"), entry.overrides().title().map(component -> component.getString()));
        assertTrue(warnings.isEmpty());
    }
}
