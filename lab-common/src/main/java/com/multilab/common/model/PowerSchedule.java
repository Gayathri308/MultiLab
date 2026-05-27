package com.multilab.common.model;

import java.io.Serializable;

public class PowerSchedule implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String actionType; // 'SHUTDOWN', 'REBOOT', 'SUSPEND'
    private String scheduleTime; // 'HH:MM'
    private String daysOfWeek; // e.g. 'MON,TUE,WED,THU,FRI'
    private boolean enabled;

    public PowerSchedule() {}

    public PowerSchedule(int id, String actionType, String scheduleTime, String daysOfWeek, boolean enabled) {
        this.id = id;
        this.actionType = actionType;
        this.scheduleTime = scheduleTime;
        this.daysOfWeek = daysOfWeek;
        this.enabled = enabled;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }

    public String getScheduleTime() { return scheduleTime; }
    public void setScheduleTime(String scheduleTime) { this.scheduleTime = scheduleTime; }

    public String getDaysOfWeek() { return daysOfWeek; }
    public void setDaysOfWeek(String daysOfWeek) { this.daysOfWeek = daysOfWeek; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
