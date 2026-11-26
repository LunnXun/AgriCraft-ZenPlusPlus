package com.infinityraider.agricraft.items;

import com.agricraft.agricore.config.AgriConfigCategory;
import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.infinityraider.agricraft.core.ModProvider;
import java.lang.reflect.Field;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import net.minecraft.init.Bootstrap;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ItemTrowelConfigTest {
    @TempDir
    Path tempDir;
    private Field minecraftHome;
    private Object originalHome;

    @BeforeEach
    void setUpForgeConfigHome() throws Exception {
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        originalHome = minecraftHome.get(null);
        minecraftHome.set(null, tempDir.toFile());
    }

    @AfterEach
    void resetCore() throws Exception {
        minecraftHome.set(null, originalHome);
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
    }

    @Test
    void classInitializationRegistersAndReloadsAllThreeToolSettings() throws Exception {
        Bootstrap.register();
        Path file = tempDir.resolve("config.cfg");
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new ModProvider(new Configuration(file.toFile())));

        String className = ItemTrowel.class.getName();
        URL location = ItemTrowel.class.getProtectionDomain().getCodeSource().getLocation();
        try (URLClassLoader loader = new URLClassLoader(new URL[]{location}, ItemTrowel.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!className.equals(name)) {
                    return super.loadClass(name, resolve);
                }
                synchronized (getClassLoadingLock(name)) {
                    Class<?> type = findLoadedClass(name);
                    if (type == null) {
                        type = findClass(name);
                    }
                    if (resolve) {
                        resolveClass(type);
                    }
                    return type;
                }
            }
        }) {
            Class<?> trowel = Class.forName(className, true, loader);
            AgriCore.getConfig().save();
            Configuration saved = new Configuration(file.toFile());
            String tools = AgriConfigCategory.TOOLS.name();
            assertTrue(saved.hasKey(tools, "Enable Trowel"));
            assertTrue(saved.hasKey(tools, "Trowel Debuff"));
            assertTrue(saved.hasKey(tools, "Trowel Preserve Script Data"));

            saved.get(tools, "Enable Trowel", true).set(false);
            saved.get(tools, "Trowel Debuff", 1).set(3);
            saved.get(tools, "Trowel Preserve Script Data", false).set(true);
            saved.save();
            AgriCore.getConfig().load();

            assertFalse(trowel.getField("enableTrowel").getBoolean(null));
            assertEquals(3, trowel.getField("trowelDebuff").getInt(null));
            assertTrue(trowel.getField("preserveScriptData").getBoolean(null));
        }
    }
}
