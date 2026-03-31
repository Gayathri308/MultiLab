package com.multilab.common.util;

public class Constants {
    public static final int SERVER_PORT = 8888;
    public static final String SERVER_IP = "localhost"; // Change this to actual server IP in production
    public static final int HEARTBEAT_INTERVAL_MS = 5000;
    
    // Database Config - H2 Embedded
    public static final String DB_URL = "jdbc:h2:C:/Users/Gaayu/OneDrive/Desktop/multilab/db/lab_monitoring;AUTO_SERVER=TRUE";
    public static final String DB_USER = "sa";
    public static final String DB_PASSWORD = "";
}
