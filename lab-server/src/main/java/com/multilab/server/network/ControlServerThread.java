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
                     BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()))) {
                    
                    String command = in.readLine();
                    if (command != null && !command.isEmpty()) {
                        System.out.println("Control received broadcast request: " + command);
                        ClientManager.broadcastCommand(command);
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
