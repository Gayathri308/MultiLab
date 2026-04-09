package com.multilab.server.network;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;

public class ControlServerThread extends Thread {
    private static final int CONTROL_PORT = 8889;

    @Override
    public void run() {
        System.out.println("Control Server listening on port " + CONTROL_PORT);
        try (ServerSocket serverSocket = new ServerSocket(CONTROL_PORT)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept();
                     java.io.ObjectInputStream ois = new java.io.ObjectInputStream(clientSocket.getInputStream())) {
                    
                    Object received = ois.readObject();
                    if (received instanceof String) {
                        String command = (String) received;
                        System.out.println("Control received broadcast command: " + command);
                        ClientManager.broadcastCommand(command);
                    } else if (received instanceof com.multilab.common.model.FileData) {
                        com.multilab.common.model.FileData fileData = (com.multilab.common.model.FileData) received;
                        System.out.println("Control received broadcast file: " + fileData.getFileName());
                        ClientManager.broadcastFile(fileData.getFileName(), fileData.getFileContent());
                    }
                } catch (Exception e) {
                    System.err.println("Error in Control Server client handling: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Control Server failed: " + e.getMessage());
        }
    }
}
