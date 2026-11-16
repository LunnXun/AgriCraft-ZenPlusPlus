package com.agricraft.agricore.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class JsonDefaultsTest {
    private static final String SOIL = "json/defaults/vanilla/soils/farmland_soil.json";
    private static final String PLANT = "json/defaults/vanilla/plants/wheat_plant.json";
    private static final Set<String> RESOURCES = new LinkedHashSet<>(Arrays.asList(SOIL, PLANT));
    private static final Supplier<Set<String>> NO_SCAN = () -> {
        throw new AssertionError("Existing JSON directories must not scan or extract bundled defaults");
    };

    @TempDir
    Path tempDir;

    @Test
    void initializesMissingJsonDirectoryEvenWhenOtherConfigAlreadyExists() throws IOException {
        Path configDir = Files.createDirectory(tempDir.resolve("agricraft"));
        Path config = configDir.resolve("config.cfg");
        byte[] settings = "existing config".getBytes(StandardCharsets.UTF_8);
        Files.write(config, settings);

        assertTrue(ResourceHelper.initializeJsonDirectory(configDir, () -> RESOURCES));

        assertTrue(Files.isRegularFile(configDir.resolve(SOIL)));
        assertTrue(Files.isRegularFile(configDir.resolve(PLANT)));
        assertTrue(new String(Files.readAllBytes(configDir.resolve(SOIL)), StandardCharsets.UTF_8)
                .contains("farmland_soil"));
        assertArrayEquals(settings, Files.readAllBytes(config));
    }

    @Test
    void subsequentStartupPreservesEditsAndDoesNotRestoreDeletedFiles() throws IOException {
        Path configDir = tempDir.resolve("agricraft");
        ResourceHelper.initializeJsonDirectory(configDir, () -> RESOURCES);
        byte[] edited = "{\"id\":\"edited_soil\"}\r\n".getBytes(StandardCharsets.UTF_8);
        Files.write(configDir.resolve(SOIL), edited);
        Files.delete(configDir.resolve(PLANT));

        assertFalse(ResourceHelper.initializeJsonDirectory(configDir, NO_SCAN));

        assertArrayEquals(edited, Files.readAllBytes(configDir.resolve(SOIL)));
        assertFalse(Files.exists(configDir.resolve(PLANT)));
    }

    @Test
    void removingDefaultsLeavesAnEmptyJsonDirectoryWithoutRegeneration() throws IOException {
        Path configDir = tempDir.resolve("agricraft");
        ResourceHelper.initializeJsonDirectory(configDir, () -> RESOURCES);
        Files.move(configDir.resolve("json/defaults"), tempDir.resolve("removed-defaults"));

        assertFalse(ResourceHelper.initializeJsonDirectory(configDir, NO_SCAN));

        assertTrue(Files.isDirectory(configDir.resolve("json")));
        assertFalse(Files.exists(configDir.resolve("json/defaults")));
    }

    @Test
    void aPreexistingEmptyJsonDirectoryIsPreserved() throws IOException {
        Path configDir = tempDir.resolve("agricraft");
        Files.createDirectories(configDir.resolve("json"));

        assertFalse(ResourceHelper.initializeJsonDirectory(configDir, NO_SCAN));

        assertFalse(Files.exists(configDir.resolve("json/defaults")));
    }

    @Test
    void removingTheWholeJsonDirectoryAllowsDefaultsToBeGeneratedAgain() throws IOException {
        Path configDir = tempDir.resolve("agricraft");
        ResourceHelper.initializeJsonDirectory(configDir, () -> RESOURCES);
        Files.write(configDir.resolve(SOIL), "edited".getBytes(StandardCharsets.UTF_8));
        Files.move(configDir.resolve("json"), tempDir.resolve("removed-json"));

        assertTrue(ResourceHelper.initializeJsonDirectory(configDir, () -> RESOURCES));

        assertTrue(Files.isRegularFile(configDir.resolve(PLANT)));
        assertTrue(new String(Files.readAllBytes(configDir.resolve(SOIL)), StandardCharsets.UTF_8)
                .contains("farmland_soil"));
    }

    @Test
    void aFileAtTheJsonPathFailsWithoutOverwritingIt() throws IOException {
        Path configDir = Files.createDirectory(tempDir.resolve("agricraft"));
        Path json = configDir.resolve("json");
        byte[] contents = "keep this file".getBytes(StandardCharsets.UTF_8);
        Files.write(json, contents);

        assertThrows(IOException.class, () -> ResourceHelper.initializeJsonDirectory(configDir, NO_SCAN));

        assertArrayEquals(contents, Files.readAllBytes(json));
    }

    @Test
    void developmentResourceScanFindsOnlyBundledDefaultJson() throws IOException {
        Path root = Files.createDirectory(tempDir.resolve("resources"));
        Path soil = root.resolve(SOIL);
        Files.createDirectories(soil.getParent());
        Files.write(soil, "{}".getBytes(StandardCharsets.UTF_8));
        Files.write(soil.resolveSibling("notes.txt"), "notes".getBytes(StandardCharsets.UTF_8));
        Files.write(root.resolve("json/other.json"), "{}".getBytes(StandardCharsets.UTF_8));
        Set<String> found = new LinkedHashSet<>();

        ResourceHelper.scanDirectory(root, found);

        assertEquals(new LinkedHashSet<>(Arrays.asList(SOIL)), found);
    }
}
