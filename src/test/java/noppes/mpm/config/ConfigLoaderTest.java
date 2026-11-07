package noppes.mpm.config;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ConfigLoaderTest {
    public static class Cfg {
        @ConfigProp public static boolean BackItem = true;
        @ConfigProp public static boolean Bubbles = true;
        @ConfigProp public static int HeadWear = 1;
        @ConfigProp(serverDefault=false) public static float ScaleMax = 2.0f;
    }

    @TempDir Path dir;

    private ConfigLoader load() {
        Cfg.BackItem = true; Cfg.Bubbles = true; Cfg.HeadWear = 1; Cfg.ScaleMax = 2.0f;
        ConfigLoader loader = new ConfigLoader(Cfg.class, dir.toFile(), "Test");
        loader.loadConfig();
        return loader;
    }

    private List<String> file() throws Exception {
        return Files.readAllLines(new File(dir.toFile(), "Test.cfg").toPath());
    }

    @Test void serverDefaultsNeverLeakIntoTheFileAndPlayerChoicesWin() throws Exception {
        ConfigLoader loader = load();
        Map<String, String> server = Map.of("BackItem", "false", "Bubbles", "false", "HeadWear", "-1", "ScaleMax", "9");
        assertTrue(loader.applyServerDefaults(server));
        assertFalse(Cfg.BackItem);
        assertEquals(1, Cfg.HeadWear); // negative ints are rejected
        assertEquals(2.0f, Cfg.ScaleMax); // not a server default

        Cfg.Bubbles = true; // player toggles one setting back on while connected
        loader.updateConfig();
        assertTrue(file().containsAll(List.of("BackItem=true", "Bubbles=true", "CustomSettings=Bubbles")));
        assertFalse(Cfg.BackItem); // the other default stays shown for this session

        assertTrue(loader.restoreLocal());
        assertTrue(Cfg.BackItem);
        assertFalse(loader.restoreLocal());

        loader = load(); // next launch: the custom marker survives a reload
        loader.applyServerDefaults(server);
        assertFalse(Cfg.BackItem);
        assertTrue(Cfg.Bubbles);
        loader.applyServerDefaults(Map.of("HeadWear", "x"));
        assertEquals(1, Cfg.HeadWear);
    }

    @Test void valuesChangedBeforeTrackingCountAsThePlayers() throws Exception {
        Files.writeString(dir.resolve("Test.cfg"), "BackItem=false\n");
        Cfg.BackItem = true; Cfg.Bubbles = true;
        ConfigLoader loader = new ConfigLoader(Cfg.class, dir.toFile(), "Test");
        loader.loadConfig();
        loader.applyServerDefaults(Map.of("BackItem", "true", "Bubbles", "false"));
        assertFalse(Cfg.BackItem);
        assertFalse(Cfg.Bubbles);
    }
}
