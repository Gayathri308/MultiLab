package com.multilab.common.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class ConfigLoader {
    private static final Properties properties = new Properties();

    static {
        java.io.File configFile = new java.io.File("config.properties");
        
        // In multi-module projects, the file might be in the parent directory
        if (!configFile.exists()) {
            configFile = new java.io.File("../config.properties");
        }

        if (configFile.exists()) {
            try (FileInputStream fis = new FileInputStream(configFile)) {
                properties.load(fis);
                System.out.println("Configuration loaded successfully from " + configFile.getAbsolutePath());
            } catch (IOException e) {
                System.err.println("Error reading config.properties: " + e.getMessage());
            }
        } else {
            System.err.println("Warning: Could not find config.properties in . or .., using defaults.");
        }
    }

    public static String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public static int getIntProperty(String key, int defaultValue) {
        String value = properties.getProperty(key);
        try {
            return value != null ? Integer.parseInt(value) : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
