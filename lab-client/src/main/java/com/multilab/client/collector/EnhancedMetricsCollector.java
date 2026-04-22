package com.multilab.client.collector;

import com.multilab.common.model.EnhancedHealthData;
import com.multilab.common.util.ConfigLoader;
import com.sun.management.OperatingSystemMXBean;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class EnhancedMetricsCollector {
    
    private static final String[] CRITICAL_PROCESSES = {
        "java", "chrome", "firefox", "explorer", "systemd", "kernel", "svchost"
    };
    
    public static EnhancedHealthData collectEnhanced(String systemKey) {
        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        
        String hostname = "Unknown";
        String ipAddress = "0.0.0.0";
        try {
            InetAddress addr = InetAddress.getLocalHost();
            hostname = addr.getHostName();
            ipAddress = addr.getHostAddress();
        } catch (UnknownHostException e) {
            e.printStackTrace();
        }

        // Basic metrics
        double cpuUsage = Math.max(0, osBean.getCpuLoad() * 100);
        long totalMemory = osBean.getTotalMemorySize();
        long freeMemory = osBean.getFreeMemorySize();
        double ramUsage = ((double) (totalMemory - freeMemory) / totalMemory) * 100;

        // Disk Usage (Root partition)
        File root = new File("/");
        long totalSpace = root.getTotalSpace();
        long freeSpace = root.getFreeSpace();
        double diskUsage = ((double) (totalSpace - freeSpace) / totalSpace) * 100;

        // Uptime
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        String uptime = (uptimeSeconds / 3600) + "h " + ((uptimeSeconds % 3600) / 60) + "m";

        // Create enhanced health data
        EnhancedHealthData data = new EnhancedHealthData(hostname, ipAddress, cpuUsage, ramUsage, diskUsage, uptime, systemKey);
        
        // Enhanced metrics
        data.setNetworkLatency(measureNetworkLatency());
        data.setProcessCount(getProcessCount());
        data.setCriticalProcesses(getCriticalProcessStatus());
        data.setNetworkConnected(checkNetworkConnectivity());
        data.setSystemLoad(getSystemLoadAverage());
        data.setFreeMemory(freeMemory);
        data.setTotalMemory(totalMemory);
        data.setErrorLogs(getRecentErrorLogs());
        
        return data;
    }
    
    private static double measureNetworkLatency() {
        try {
            String host = "8.8.8.8"; // Google DNS
            long startTime = System.nanoTime();
            
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(host, 53), 5000);
            long endTime = System.nanoTime();
            socket.close();
            
            return (endTime - startTime) / 1_000_000.0; // Convert to milliseconds
        } catch (Exception e) {
            return -1; // Network unreachable
        }
    }
    
    private static int getProcessCount() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            ProcessBuilder pb;
            
            if (os.contains("win")) {
                pb = new ProcessBuilder("tasklist");
            } else {
                pb = new ProcessBuilder("ps", "-e");
            }
            
            Process process = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            
            int count = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                count++;
            }
            
            process.waitFor();
            return Math.max(0, count - 1); // Subtract header line
        } catch (Exception e) {
            return -1;
        }
    }
    
    private static String[] getCriticalProcessStatus() {
        List<String> statusList = new ArrayList<>();
        String os = System.getProperty("os.name").toLowerCase();
        
        try {
            ProcessBuilder pb;
            if (os.contains("win")) {
                pb = new ProcessBuilder("tasklist", "/fo", "csv");
            } else {
                pb = new ProcessBuilder("ps", "-eo", "comm");
            }
            
            Process process = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            
            Set<String> runningProcesses = new HashSet<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (os.contains("win")) {
                    // Parse CSV format
                    if (line.contains("\"")) {
                        String[] parts = line.split(",");
                        if (parts.length > 0) {
                            String processName = parts[0].replaceAll("\"", "").toLowerCase();
                            runningProcesses.add(processName);
                        }
                    }
                } else {
                    String processName = line.trim().toLowerCase();
                    runningProcesses.add(processName);
                }
            }
            
            process.waitFor();
            
            for (String criticalProcess : CRITICAL_PROCESSES) {
                boolean found = runningProcesses.stream()
                    .anyMatch(running -> running.contains(criticalProcess.toLowerCase()));
                statusList.add(criticalProcess + ":" + (found ? "RUNNING" : "STOPPED"));
            }
            
        } catch (Exception e) {
            for (String criticalProcess : CRITICAL_PROCESSES) {
                statusList.add(criticalProcess + ":UNKNOWN");
            }
        }
        
        return statusList.toArray(new String[0]);
    }
    
    private static boolean checkNetworkConnectivity() {
        try {
            URL url = new URL("http://www.google.com");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            int responseCode = connection.getResponseCode();
            return responseCode == 200;
        } catch (Exception e) {
            return false;
        }
    }
    
    private static String getSystemLoadAverage() {
        try {
            double loadAverage = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
            if (loadAverage < 0) {
                return "Unknown";
            }
            
            int processors = ManagementFactory.getOperatingSystemMXBean().getAvailableProcessors();
            double loadPerCpu = loadAverage / processors;
            
            if (loadPerCpu < 1.0) {
                return "Normal";
            } else if (loadPerCpu < 2.0) {
                return "Moderate";
            } else {
                return "High";
            }
        } catch (Exception e) {
            return "Unknown";
        }
    }
    
    private static String[] getRecentErrorLogs() {
        List<String> errorLogs = new ArrayList<>();
        String os = System.getProperty("os.name").toLowerCase();
        
        try {
            ProcessBuilder pb;
            if (os.contains("win")) {
                // Check Windows Event Log for recent errors
                pb = new ProcessBuilder("wevtutil", "qe", "System", "/q:*[System[(Level=2)]]", "/c:5", "/f:text");
            } else if (os.contains("mac")) {
                // Check macOS system log
                pb = new ProcessBuilder("log", "show", "--last", "1h", "--predicate", "level == 'error'", "--style", "compact");
            } else {
                // Check Linux system log
                pb = new ProcessBuilder("journalctl", "-p", "err", "--since", "1 hour ago", "--no-pager", "-n", "5");
            }
            
            Process process = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()));
            
            String line;
            int count = 0;
            while ((line = reader.readLine()) != null && count < 5) {
                if (line.trim().length() > 10) {
                    errorLogs.add(line.trim());
                    count++;
                }
            }
            
            process.waitFor(10, TimeUnit.SECONDS);
            
        } catch (Exception e) {
            errorLogs.add("Unable to access system logs: " + e.getMessage());
        }
        
        if (errorLogs.isEmpty()) {
            errorLogs.add("No recent error logs found");
        }
        
        return errorLogs.toArray(new String[0]);
    }
    
    public static boolean isSystemCritical(EnhancedHealthData data) {
        double cpuThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.cpu.threshold", "80.0"));
        double ramThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.ram.threshold", "85.0"));
        double diskThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.disk.threshold", "90.0"));
        double networkThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.network.latency.threshold", "1000.0"));
        
        return data.getCpuUsage() > cpuThreshold ||
               data.getRamUsage() > ramThreshold ||
               data.getDiskUsage() > diskThreshold ||
               (data.getNetworkLatency() > networkThreshold && data.getNetworkLatency() > 0) ||
               !data.isNetworkConnected();
    }
}
