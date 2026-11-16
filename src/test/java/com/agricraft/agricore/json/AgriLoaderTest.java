package com.agricraft.agricore.json;

import com.agricraft.agricore.registry.AgriMutations;
import com.agricraft.agricore.registry.AgriPlants;
import com.agricraft.agricore.registry.AgriSoils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class AgriLoaderTest {
    @TempDir
    Path tempDir;

    @Test
    void loadingAllDefinitionTypesPreservesBytesUnknownFieldsAndModificationTimes() throws IOException {
        String[] filenames = {"custom_soil.json", "custom_plant.json", "custom_mutation.json"};
        byte[][] contents = new byte[filenames.length][];
        FileTime[] times = new FileTime[filenames.length];
        for (int i = 0; i < filenames.length; i++) {
            Path file = tempDir.resolve(filenames[i]);
            contents[i] = ("{\"id\":\"test:custom\",\"_pack_note\":\"keep this\"}\r\n")
                    .getBytes(StandardCharsets.UTF_8);
            Files.write(file, contents[i]);
            Files.setLastModifiedTime(file, FileTime.fromMillis(1000000000000L));
            times[i] = Files.getLastModifiedTime(file);
        }
        AgriSoils soils = new AgriSoils();
        AgriPlants plants = new AgriPlants();
        AgriMutations mutations = new AgriMutations();

        AgriLoader.loadDirectory(tempDir, soils, plants, mutations);

        assertNotNull(soils.getSoil("test:custom"));
        assertNotNull(plants.getPlant("test:custom"));
        assertNotNull(mutations.getMutationById("test:custom"));
        assertEquals("custom_mutation.json", mutations.getMutationById("test:custom").getPath());
        for (int i = 0; i < filenames.length; i++) {
            Path file = tempDir.resolve(filenames[i]);
            assertArrayEquals(contents[i], Files.readAllBytes(file), filenames[i]);
            assertEquals(times[i], Files.getLastModifiedTime(file), filenames[i]);
        }
    }

    @Test
    void aMissingDefaultsDirectoryRemainsMissingAfterLoading() {
        Path defaults = tempDir.resolve("json/defaults");
        AgriSoils soils = new AgriSoils();

        AgriLoader.loadDirectory(defaults, soils, new AgriPlants(), new AgriMutations());

        assertTrue(soils.getAll().isEmpty());
        assertFalse(Files.exists(defaults));
        assertFalse(Files.exists(tempDir.resolve("json")));
    }

    @Test
    void malformedJsonIsSkippedWithoutRewritingIt() throws IOException {
        Path file = tempDir.resolve("broken_soil.json");
        byte[] contents = "{ broken JSON".getBytes(StandardCharsets.UTF_8);
        Files.write(file, contents);
        AgriSoils soils = new AgriSoils();

        AgriLoader.loadDirectory(tempDir, soils);

        assertTrue(soils.getAll().isEmpty());
        assertArrayEquals(contents, Files.readAllBytes(file));
    }
}
