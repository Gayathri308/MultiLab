package com.multilab.server.network;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;

import com.multilab.common.util.Constants;

public class ControlServerThread extends Thread {
    private static final int CONTROL_PORT = Constants.CONTROL_PORT;

    @Override
    public void run() {
        System.out.println("Control Server listening on port " + CONTROL_PORT);
        try (ServerSocket serverSocket = new ServerSocket(CONTROL_PORT)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept();
                     java.io.ObjectInputStream ois = new java.io.ObjectInputStream(clientSocket.getInputStream())) {
                    
                    Object received = ois.readObject();
                    if (received instanceof com.multilab.common.model.AdminRequest) {
                        com.multilab.common.model.AdminRequest request = (com.multilab.common.model.AdminRequest) received;
                        String target = request.getTargetHostname();
                        
                        if (request.getType() == com.multilab.common.model.AdminRequest.RequestType.COMMAND) {
                            String cmd = (String) request.getPayload();
                            ClientManager.sendCommandToClient(target, cmd);
                        } else if (request.getType() == com.multilab.common.model.AdminRequest.RequestType.FILE) {
                            com.multilab.common.model.FileData file = (com.multilab.common.model.FileData) request.getPayload();
                            ClientManager.sendFileToClient(target, file.getFileName(), file.getFileContent());
                        }
                    } else if (received instanceof String) {
                        // Legacy support for plain broadcast commands (optional)
                        ClientManager.broadcastCommand((String) received);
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
