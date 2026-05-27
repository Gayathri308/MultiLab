package com.multilab.common.model;

import java.io.Serializable;

/**
 * Encapsulates a request from the Admin Dashboard to the Server.
 */
public class AdminRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum RequestType { 
        COMMAND, FILE, INSTALL, GET_DATA, 
        AUTHENTICATE, GET_ALERTS, RESOLVE_ALERT, 
        GET_USERS, CREATE_USER, UPDATE_USER, DELETE_USER,
        GET_AUDIT_LOGS, GET_ANALYTICS,
        GET_POWER_SCHEDULES, SAVE_POWER_SCHEDULE, DELETE_POWER_SCHEDULE
    }

    private RequestType type;
    private String targetHostname; // null for broadcast
    private Object payload; // Command string or FileData object

    public AdminRequest(RequestType type, String targetHostname, Object payload) {
        this.type = type;
        this.targetHostname = targetHostname;
        this.payload = payload;
    }

    public RequestType getType() { return type; }
    public String getTargetHostname() { return targetHostname; }
    public Object getPayload() { return payload; }
}
