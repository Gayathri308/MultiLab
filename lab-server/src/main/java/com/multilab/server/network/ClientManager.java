package com.multilab.server.network;

import com.multilab.common.model.CommandData;
import java.io.ObjectOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientManager {
    private static final Map<String, ObjectOutputStream> clients = new ConcurrentHashMap<>();

    public static void registerClient(String hostname, ObjectOutputStream out) {
        clients.put(hostname, out);
        System.out.println("Client registered: " + hostname);
    }

    public static void unregisterClient(String hostname) {
        clients.remove(hostname);
        System.out.println("Client unregistered: " + hostname);
    }

    public static void broadcastCommand(String command) {
        CommandData data = new CommandData(command);
        clients.forEach((hostname, out) -> {
            try {
                out.writeObject(data);
                out.flush();
                out.reset();
                System.out.println("Sent command [" + command + "] to " + hostname);
            } catch (IOException e) {
                System.err.println("Failed to send command to " + hostname + ": " + e.getMessage());
                unregisterClient(hostname);
            }
        });
    }

    public static void broadcastFile(String fileName, byte[] content) {
        com.multilab.common.model.FileData data = new com.multilab.common.model.FileData(fileName, content);
        clients.forEach((hostname, out) -> {
            try {
                out.writeObject(data);
                out.flush();
                out.reset();
                System.out.println("Sent file [" + fileName + "] to " + hostname);
            } catch (IOException e) {
                System.err.println("Failed to send file to " + hostname + ": " + e.getMessage());
                unregisterClient(hostname);
            }
        });
    }
}
