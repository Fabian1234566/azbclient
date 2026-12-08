package pl.azb.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class Config {
    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("azbclient.properties");
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException e) {
            return;
        }
        String hb = p.getProperty("_hotbar", "");
        if (!hb.isEmpty()) {
            String[] parts = hb.split("\\|", -1);
            for (int i = 0; i < 9 && i < parts.length; i++) ModuleManager.HOTBAR[i] = parts[i];
        }
        try { Colors.themeIndex = Integer.parseInt(p.getProperty("_theme", "0")) % Colors.COUNT; }
        catch (NumberFormatException ignored) {}
        for (Module m : ModuleManager.MODULES) {
            if (m.persist && p.containsKey(m.name)) {
                m.enabled = Boolean.parseBoolean(p.getProperty(m.name));
            }
            for (int i = 0; i < m.settings.size(); i++) {
                String k = m.name + ".s." + i;
                if (!p.containsKey(k)) continue;
                try {
                    Setting st = m.settings.get(i);
                    float v = Float.parseFloat(p.getProperty(k));
                    st.value = Math.max(st.min, Math.min(st.max, v));
                } catch (NumberFormatException ignored) {}
            }
            m.syncPrimary();
            if (m.hasColor && p.containsKey(m.name + ".color")) {
                try { m.colorIndex = Integer.parseInt(p.getProperty(m.name + ".color")) % Colors.COUNT; }
                catch (NumberFormatException ignored) {}
            }
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("_theme", Integer.toString(Colors.themeIndex));
        p.setProperty("_hotbar", String.join("|", ModuleManager.HOTBAR));
        for (Module m : ModuleManager.MODULES) {
            if (m.persist) p.setProperty(m.name, Boolean.toString(m.enabled));
            if (m.hasColor) p.setProperty(m.name + ".color", Integer.toString(m.colorIndex));
            for (int i = 0; i < m.settings.size(); i++) {
                p.setProperty(m.name + ".s." + i, Float.toString(m.settings.get(i).value));
            }
        }
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "azbclient");
        } catch (IOException ignored) {
        }
    }
}
