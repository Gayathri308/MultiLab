package com.multilab.common.util;

public class Constants {
    public static final String SERVER_IP = ConfigLoader.getProperty("server.ip", "localhost");
    public static final int SERVER_PORT = ConfigLoader.getIntProperty("server.port", 8888);
    public static final int CONTROL_PORT = ConfigLoader.getIntProperty("control.port", 8889);
    public static final int HEARTBEAT_INTERVAL_MS = ConfigLoader.getIntProperty("heartbeat.interval", 5000);
    public static final String SYSTEM_KEY = ConfigLoader.getProperty("system.key", "DEFAULT_KEY");
    
    // Database Config - H2 Embedded
    public static final String DB_URL = ConfigLoader.getProperty("db.url", "jdbc:h2:./db/lab_monitoring;DB_CLOSE_ON_EXIT=FALSE");
    public static final String DB_USER = ConfigLoader.getProperty("db.user", "sa");
    public static final String DB_PASSWORD = ConfigLoader.getProperty("db.password", "");
    
    // Hugging Face AI Config
    public static final String HF_API_KEY = ConfigLoader.getProperty("hf.api.key", "");
    public static final String HF_CHAT_URL = ConfigLoader.getProperty("hf.chat.url", "https://router.huggingface.co/v1/chat/completions");
    public static final String HF_MODEL_ID = ConfigLoader.getProperty("hf.model.id", "meta-llama/Meta-Llama-3-8B-Instruct");
}
