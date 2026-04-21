package com.multilab.server.network;

import java.net.ServerSocket;
import java.net.Socket;
import com.multilab.common.util.Constants;

public class ControlServerThread extends Thread {
    private static final int CONTROL_PORT = Constants.CONTROL_PORT;
    private final com.multilab.server.service.HealthService healthService;

    public ControlServerThread(com.multilab.server.service.HealthService healthService) {
        this.healthService = healthService;
    }

    @Override
    public void run() {
        System.out.println("Control Server listening on port " + CONTROL_PORT);
        try (ServerSocket serverSocket = new ServerSocket(CONTROL_PORT)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept();
                     java.io.ObjectInputStream ois = new java.io.ObjectInputStream(clientSocket.getInputStream());
                     java.io.ObjectOutputStream oos = new java.io.ObjectOutputStream(clientSocket.getOutputStream())) {
                    
                    Object received = ois.readObject();
                    if (received instanceof com.multilab.common.model.AdminRequest) {
                        com.multilab.common.model.AdminRequest request = (com.multilab.common.model.AdminRequest) received;
                        
                        if (request.getType() == com.multilab.common.model.AdminRequest.RequestType.GET_DATA) {
                            oos.writeObject(healthService.getAllComputers());
                            oos.flush();
                        } else {
                            String target = request.getTargetHostname();
                            if (request.getType() == com.multilab.common.model.AdminRequest.RequestType.COMMAND) {
                                String cmd = (String) request.getPayload();
                                ClientManager.sendCommandToClient(target, cmd);
                            } else if (request.getType() == com.multilab.common.model.AdminRequest.RequestType.FILE || 
                                       request.getType() == com.multilab.common.model.AdminRequest.RequestType.INSTALL) {
                                com.multilab.common.model.FileData file = (com.multilab.common.model.FileData) request.getPayload();
                                ClientManager.sendFileToClient(target, file);
                            }
                        }
                    }
                } catch (Exception e) {
                    // Silent catch for disconnects
                }
            }
        } catch (Exception e) {
            System.err.println("Control Server failed: " + e.getMessage());
        }
    }
}
