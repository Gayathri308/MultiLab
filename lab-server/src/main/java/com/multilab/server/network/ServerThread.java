package com.multilab.server.network;

import com.multilab.common.model.HealthData;
import com.multilab.server.service.HealthService;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class ServerThread implements Runnable {
    private Socket socket;
    private HealthService healthService;

    public ServerThread(Socket socket, HealthService healthService) {
        this.socket = socket;
        this.healthService = healthService;
    }

    @Override
    public void run() {
        String clientHostname = null;
        try (ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            
            while (true) {
                HealthData data = (HealthData) in.readObject();
                if (data != null) {
                    // Validate System Key
                    if (!com.multilab.common.util.Constants.SYSTEM_KEY.equals(data.getSystemKey())) {
                        System.err.println("Unauthorized connection attempt from: " + socket.getInetAddress() + " (Invalid Key)");
                        break; // Disconnect
                    }

                    if (clientHostname == null) {
                        clientHostname = data.getHostname();
                        com.multilab.server.network.ClientManager.registerClient(clientHostname, out);
                    }
                    System.out.println("Received: " + data);
                    healthService.updateComputerStatus(data);
                }
            }
        } catch (Exception e) {
            System.out.println("Client disconnected: " + socket.getInetAddress());
        } finally {
            if (clientHostname != null) {
                com.multilab.server.network.ClientManager.unregisterClient(clientHostname);
            }
            try {
                socket.close();
            } catch (Exception e) {
                // ignore
            }
        }
    }
}
