package com.multilab.server.service;

import com.multilab.common.model.PowerSchedule;
import com.multilab.common.model.ComputerStatus;
import com.multilab.server.network.ClientManager;
import java.time.LocalTime;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.List;

public class PowerSchedulerService {
    
    private final HealthService healthService;
    private String lastTriggeredMinute = "";

    public PowerSchedulerService(HealthService healthService) {
        this.healthService = healthService;
    }

    public void checkAndTriggerSchedules() {
        try {
            LocalTime now = LocalTime.now();
            String currentMinute = String.format("%02d:%02d", now.getHour(), now.getMinute());
            
            // Prevent double triggers within the same minute
            if (currentMinute.equals(lastTriggeredMinute)) {
                return;
            }
            
            DayOfWeek dayOfWeek = LocalDate.now().getDayOfWeek();
            String dayStr = dayOfWeek.name().substring(0, 3); // "MON", "TUE", etc.
            
            List<PowerSchedule> schedules = healthService.getPowerSchedules();
            for (PowerSchedule schedule : schedules) {
                if (schedule.isEnabled() && schedule.getScheduleTime().equals(currentMinute)) {
                    // Check if day of week matches
                    boolean dayMatches = false;
                    String[] days = schedule.getDaysOfWeek().split(",");
                    for (String d : days) {
                        if (d.trim().equalsIgnoreCase(dayStr)) {
                            dayMatches = true;
                            break;
                        }
                    }
                    
                    if (dayMatches) {
                        executeScheduleAction(schedule);
                        lastTriggeredMinute = currentMinute;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error running power scheduler check: " + e.getMessage());
        }
    }

    private void executeScheduleAction(PowerSchedule schedule) {
        String action = schedule.getActionType(); // 'SHUTDOWN', 'REBOOT', 'SUSPEND'
        System.out.println("⏰ Triggering Scheduled Power Control action: " + action);
        
        List<ComputerStatus> computers = healthService.getAllComputers();
        for (ComputerStatus pc : computers) {
            if ("ACTIVE".equalsIgnoreCase(pc.getStatus())) {
                String cmd = null;
                boolean shouldSend = true;
                
                if ("SUSPEND".equalsIgnoreCase(action)) {
                    // Check if idle (CPU < 15%)
                    if (pc.getCpuUsage() < 15.0) {
                        cmd = "rundll32.exe powrprof.dll,SetSuspendState 0,1,0";
                    } else {
                        shouldSend = false;
                        System.out.println("Skipping SUSPEND for " + pc.getHostname() + " - CPU is active (" + pc.getCpuUsage() + "%)");
                    }
                } else if ("SHUTDOWN".equalsIgnoreCase(action)) {
                    cmd = "shutdown /s /t 0";
                } else if ("REBOOT".equalsIgnoreCase(action)) {
                    cmd = "shutdown /r /t 0";
                }
                
                if (shouldSend && cmd != null) {
                    System.out.println("Sending " + action + " command to " + pc.getHostname());
                    ClientManager.sendCommandToClient(pc.getHostname(), cmd);
                }
            }
        }
    }
}
