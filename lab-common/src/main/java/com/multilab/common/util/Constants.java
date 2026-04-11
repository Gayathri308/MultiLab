package com.multilab.common.util;

public class Constants {
    public static final String SERVER_IP = ConfigLoader.getProperty("server.ip", "localhost");
    public static final int SERVER_PORT = ConfigLoader.getIntProperty("server.port", 8888);
    public static final int CONTROL_PORT = ConfigLoader.getIntProperty("control.port", 8889);
    public static final int HEARTBEAT_INTERVAL_MS = ConfigLoader.getIntProperty("heartbeat.interval", 5000);
    public static final String SYSTEM_KEY = ConfigLoader.getProperty("system.key", "DEFAULT_KEY");
    
    // Database Config - H2 Embedded
    public static final String DB_URL = ConfigLoader.getProperty("db.url", "jdbc:h2:C:/Users/Gaayu/OneDrive/Desktop/multilab/db/lab_monitoring;AUTO_SERVER=TRUE");
    public static final String DB_USER = ConfigLoader.getProperty("db.user", "sa");
    public static final String DB_PASSWORD = ConfigLoader.getProperty("db.password", "");
}
