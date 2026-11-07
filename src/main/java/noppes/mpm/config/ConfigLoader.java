/*
 * Decompiled with CFR 0.152.
 */
package noppes.mpm.config;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import noppes.mpm.config.ConfigProp;

public class ConfigLoader {
    private static final String CUSTOM_KEY = "CustomSettings";
    private boolean updateFile = false;
    private File dir;
    private String fileName;
    private Class<?> configClass;
    private LinkedList<Field> configFields;
    private final HashMap<Field, Object> builtIn = new HashMap<Field, Object>();
    // The player's own values; this is what the file holds.
    private final HashMap<Field, Object> saved = new HashMap<Field, Object>();
    // Server defaults currently shown in place of the saved values.
    private final HashMap<Field, Object> serverValues = new HashMap<Field, Object>();
    // Settings the player changed themselves; server defaults never replace these.
    private final TreeSet<String> custom = new TreeSet<String>();

    public ConfigLoader(Class<?> clss, File dir, String fileName) {
        Field[] fields;
        if (!dir.exists()) {
            dir.mkdir();
        }
        this.dir = dir;
        this.configClass = clss;
        this.configFields = new LinkedList();
        this.fileName = fileName + ".cfg";
        for (Field field : fields = this.configClass.getDeclaredFields()) {
            if (!field.isAnnotationPresent(ConfigProp.class)) continue;
            this.configFields.add(field);
            this.builtIn.put(field, ConfigLoader.get(field));
        }
    }

    public void loadConfig() {
        try {
            File configFile = new File(this.dir, this.fileName);
            HashMap<String, Field> types = new HashMap<String, Field>();
            for (Field field : this.configFields) {
                types.put(ConfigLoader.name(field), field);
            }
            if (configFile.exists()) {
                HashMap<String, Object> properties = this.parseConfig(configFile, types);
                for (String string : properties.keySet()) {
                    Field field = types.get(string);
                    Object obj = properties.get(string);
                    if (obj.equals(field.get(null))) continue;
                    field.set(null, obj);
                }
                for (String string : types.keySet()) {
                    if (properties.containsKey(string)) continue;
                    this.updateFile = true;
                }
            } else {
                this.updateFile = true;
            }
        }
        catch (Exception e) {
            this.updateFile = true;
            System.err.println(e.getMessage());
        }
        for (Field field : this.configFields) {
            this.saved.put(field, ConfigLoader.get(field));
        }
        if (this.updateFile) {
            this.updateConfig();
        }
        this.updateFile = false;
    }

    private HashMap<String, Object> parseConfig(File file, HashMap<String, Field> types) throws Exception {
        String strLine;
        HashMap<String, Object> config = new HashMap<String, Object>();
        BufferedReader reader = new BufferedReader(new FileReader(file));
        while ((strLine = reader.readLine()) != null) {
            if (strLine.startsWith("#") || strLine.length() == 0) continue;
            int index = strLine.indexOf("=");
            if (index <= 0 || index == strLine.length()) {
                this.updateFile = true;
                continue;
            }
            String name = strLine.substring(0, index);
            String prop = strLine.substring(index + 1);
            if (name.equals(CUSTOM_KEY)) {
                for (String setting : prop.split(",")) {
                    if (!setting.isEmpty()) this.custom.add(setting);
                }
                continue;
            }
            if (!types.containsKey(name)) {
                this.updateFile = true;
                continue;
            }
            Object obj = ConfigLoader.parse(types.get(name).getType(), prop);
            if (obj == null) continue;
            config.put(name, obj);
        }
        reader.close();
        return config;
    }

    private static Object parse(Class<?> class2, String prop) {
        Object obj = null;
        if (class2.isAssignableFrom(String.class)) {
            obj = prop;
        } else if (class2.isAssignableFrom(Integer.TYPE)) {
            obj = Integer.parseInt(prop);
        } else if (class2.isAssignableFrom(Short.TYPE)) {
            obj = Short.parseShort(prop);
        } else if (class2.isAssignableFrom(Byte.TYPE)) {
            obj = Byte.parseByte(prop);
        } else if (class2.isAssignableFrom(Boolean.TYPE)) {
            obj = Boolean.parseBoolean(prop);
        } else if (class2.isAssignableFrom(Float.TYPE)) {
            obj = Float.valueOf(Float.parseFloat(prop));
        } else if (class2.isAssignableFrom(Double.TYPE)) {
            obj = Double.parseDouble(prop);
        }
        return obj;
    }

    public void updateConfig() {
        for (Field field : this.configFields) {
            Object value = ConfigLoader.get(field);
            if (this.serverValues.containsKey(field)) {
                // Still the server's default, so the file keeps the player's own value.
                if (value.equals(this.serverValues.get(field))) continue;
                this.serverValues.remove(field);
            } else if (Objects.equals(value, this.saved.get(field))) continue;
            this.custom.add(ConfigLoader.name(field));
            this.saved.put(field, value);
        }
        File file = new File(this.dir, this.fileName);
        try {
            if (!file.exists()) {
                file.createNewFile();
            }
            BufferedWriter out = new BufferedWriter(new FileWriter(file));
            for (Field field : this.configFields) {
                ConfigProp prop = field.getAnnotation(ConfigProp.class);
                if (prop.info().length() != 0) {
                    out.write("#" + prop.info() + System.getProperty("line.separator"));
                }
                out.write(ConfigLoader.name(field) + "=" + this.saved.get(field) + System.getProperty("line.separator"));
                out.write(System.getProperty("line.separator"));
            }
            if (!this.custom.isEmpty()) {
                out.write("#Settings you changed yourself, a server's defaults won't replace these" + System.getProperty("line.separator"));
                out.write(CUSTOM_KEY + "=" + String.join(",", this.custom) + System.getProperty("line.separator"));
            }
            out.close();
        }
        catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Values a server hands its players as their defaults. */
    public Map<String, String> serverDefaults() {
        HashMap<String, String> values = new HashMap<String, String>();
        for (Field field : this.configFields) {
            if (!field.getAnnotation(ConfigProp.class).serverDefault()) continue;
            values.put(ConfigLoader.name(field), String.valueOf(ConfigLoader.get(field)));
        }
        return values;
    }

    /** Shows a server's defaults for every setting the player never changed; returns whether any value changed. */
    public boolean applyServerDefaults(Map<String, String> values) {
        boolean changed = false;
        for (Field field : this.configFields) {
            Object target = this.serverValues.containsKey(field) ? this.saved.get(field) : ConfigLoader.get(field);
            this.serverValues.remove(field);
            Object server = this.isCustom(field) || !field.getAnnotation(ConfigProp.class).serverDefault() ? null : ConfigLoader.parseOrNull(field.getType(), values.get(ConfigLoader.name(field)));
            if (server != null) {
                this.serverValues.put(field, server);
                target = server;
            }
            if (Objects.equals(target, ConfigLoader.get(field))) continue;
            ConfigLoader.set(field, target);
            changed = true;
        }
        return changed;
    }

    /** Puts the player's own values back after leaving a server; returns whether any value changed. */
    public boolean restoreLocal() {
        return this.applyServerDefaults(Map.of());
    }

    private boolean isCustom(Field field) {
        // Before custom tracking existed, any value off the built-in default was the player's choice.
        return this.custom.contains(ConfigLoader.name(field)) || !Objects.equals(this.saved.get(field), this.builtIn.get(field));
    }

    private static Object parseOrNull(Class<?> type, String prop) {
        if (prop == null) {
            return null;
        }
        try {
            Object value = ConfigLoader.parse(type, prop);
            // Negative ints would index past the config screen's option arrays.
            return value instanceof Integer i && i < 0 ? null : value;
        }
        catch (NumberFormatException e) {
            return null;
        }
    }

    private static String name(Field field) {
        ConfigProp prop = field.getAnnotation(ConfigProp.class);
        return !prop.name().isEmpty() ? prop.name() : field.getName();
    }

    private static Object get(Field field) {
        try {
            return field.get(null);
        }
        catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Field field, Object value) {
        try {
            field.set(null, value);
        }
        catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
