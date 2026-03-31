# Centralized Multi-Lab Monitoring System

This project allows you to monitor the health of multiple computers from a central dashboard.

## Prerequisites
- **Java 17 or higher**
- **Maven**
- **MySQL Server**

## Setup Instructions

### 1. Database Setup
1. Open your MySQL client (Workbench, Command Line, etc.).
2. Execute the commands found in `schema.sql`.
3. Update `lab-common/src/main/java/com/multilab/common/util/Constants.java` with your MySQL `DB_USER` and `DB_PASSWORD`.

### 2. Build the Project
Open a terminal in the root folder (`multilab/`) and run:
```bash
mvn clean install
```

### 3. Run the Server
The Server must be running first to receive incoming connections.
```bash
cd lab-server
mvn exec:java -Dexec.mainClass="com.multilab.server.Main"
```

### 4. Run the Client(s)
Run this on every computer you want to monitor.
```bash
cd lab-client
mvn exec:java -Dexec.mainClass="com.multilab.client.Main"
```

### 5. Run the Admin Dashboard
Open the JavaFX dashboard to see the real-time status.
```bash
cd lab-admin
mvn javafx:run
```

## Features Implemented (Phase 1)
- [x] Client-Server Socket Communication.
- [x] Heartbeat mechanism (5 seconds).
- [x] Auto-reconnect logic in Client.
- [x] MySQL integration for data persistence.
- [x] Background task to mark computers as DOWN if inactive for >15s.
- [x] JavaFX Dashboard with auto-refreshing table.
