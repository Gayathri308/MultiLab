package com.multilab.common.model;

import java.io.Serializable;

public class CommandData implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String command;
    private String targetHostname; // Optional, null means all

    public CommandData(String command) {
        this.command = command;
    }

    public CommandData(String command, String targetHostname) {
        this.command = command;
        this.targetHostname = targetHostname;
    }

    public String getCommand() {
        return command;
    }

    public String getTargetHostname() {
        return targetHostname;
    }

    @Override
    public String toString() {
        return "CommandData{command='" + command + "', target='" + targetHostname + "'}";
    }
}
