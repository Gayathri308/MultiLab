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
        sendCommandToClient(null, command);
    }

    public static void sendCommandToClient(String targetHostname, String command) {
        CommandData data = new CommandData(command);
        if (targetHostname == null) {
            clients.forEach((host, out) -> sendObject(host, out, data));
        } else {
            ObjectOutputStream out = clients.get(targetHostname);
            if (out != null) sendObject(targetHostname, out, data);
        }
    }

    public static void broadcastFile(String fileName, byte[] content) {
        sendFileToClient(null, fileName, content);
    }

    public static void sendFileToClient(String targetHostname, String fileName, byte[] content) {
        com.multilab.common.model.FileData data = new com.multilab.common.model.FileData(fileName, content);
        if (targetHostname == null) {
            clients.forEach((host, out) -> sendObject(host, out, data));
        } else {
            ObjectOutputStream out = clients.get(targetHostname);
            if (out != null) sendObject(targetHostname, out, data);
        }
    }

    private static void sendObject(String hostname, ObjectOutputStream out, Object data) {
        try {
            out.writeObject(data);
            out.flush();
            out.reset();
            System.out.println("Sent " + data.getClass().getSimpleName() + " to " + hostname);
        } catch (IOException e) {
            System.err.println("Failed to send to " + hostname + ": " + e.getMessage());
            unregisterClient(hostname);
        }
    }
}
