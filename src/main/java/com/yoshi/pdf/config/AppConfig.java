package com.yoshi.pdf.config;

import java.io.*;
import java.util.Properties;

public class AppConfig {
    private static final String CONFIG_FILE = "app.properties";
    private static final Properties props = new Properties();
    
    // Default values
    public static final int DEFAULT_DPI = 150;
    public static final float DEFAULT_ZOOM = 1.0f;
    public static final float MIN_ZOOM = 0.25f;
    public static final float MAX_ZOOM = 5.0f;
    public static final float ZOOM_STEP = 0.25f;

    static {
        loadConfig();
    }
    
    private static void loadConfig() {
        File configFile = new File(CONFIG_FILE);
        if (configFile.exists()) {
            try (InputStream in = new FileInputStream(configFile)) {
                props.load(in);
            } catch (IOException e) {
                // Use defaults
            }
        }
    }
    
    public static void saveConfig() {
        try (OutputStream out = new FileOutputStream(CONFIG_FILE)) {
            props.store(out, "PDF Viewer Configuration");
        } catch (IOException e) {
            // Silently fail
        }
    }
    
    public static String get(String key, String defaultValue) {
        return props.getProperty(key, defaultValue);
    }
    
    public static void set(String key, String value) {
        props.setProperty(key, value);
    }
    
    public static int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
    
    public static float getFloat(String key, float defaultValue) {
        try {
            return Float.parseFloat(props.getProperty(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}