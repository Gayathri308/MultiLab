package com.multilab.client;

import com.multilab.client.network.ClientConnection;

public class Main {
    public static void main(String[] args) {
        ClientConnection client = new ClientConnection();
        client.start();
    }
}
