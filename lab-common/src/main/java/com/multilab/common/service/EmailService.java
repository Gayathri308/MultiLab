package com.multilab.common.service;

import com.multilab.common.model.Alert;
import com.multilab.common.util.ConfigLoader;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.StringEntity;

import javax.mail.*;
import javax.mail.internet.*;
import java.util.Properties;
import java.util.List;

public class EmailService {
    
    private static final String BREVO_API_KEY = ConfigLoader.getProperty("brevo.api.key", "");
    private static final String SENDER_EMAIL = ConfigLoader.getProperty("brevo.sender.email", "");
    private static final String SENDER_NAME = ConfigLoader.getProperty("brevo.sender.name", "MultiLab Admin");
    private static final String SMTP_HOST = ConfigLoader.getProperty("smtp.host", "smtp-relay.brevo.com");
    private static final String SMTP_PORT = ConfigLoader.getProperty("smtp.port", "587");
    private static final String SMTP_USERNAME = ConfigLoader.getProperty("smtp.username", "");
    private static final String SMTP_PASSWORD = ConfigLoader.getProperty("smtp.password", "");
    
    public static boolean sendAlertEmail(List<String> recipients, Alert alert) {
        if (BREVO_API_KEY == null || BREVO_API_KEY.equals("YOUR_BREVO_API_KEY")) {
            System.err.println("Brevo API key not configured. Please update config.properties");
            return false;
        }
        
        try {
            // Try Brevo API first
            if (sendViaBrevoAPI(recipients, alert)) {
                return true;
            }
        } catch (Exception e) {
            System.err.println("Brevo API failed, trying SMTP: " + e.getMessage());
        }
        
        // Fallback to SMTP
        return sendViaSMTP(recipients, alert);
    }
    
    private static boolean sendViaBrevoAPI(List<String> recipients, Alert alert) throws Exception {
        CloseableHttpClient httpClient = HttpClients.createDefault();
        HttpPost httpPost = new HttpPost("https://api.brevo.com/v3/smtp/email");
        
        httpPost.setHeader("api-key", BREVO_API_KEY);
        httpPost.setHeader("Content-Type", "application/json");
        
        JsonObject emailBody = new JsonObject();
        JsonObject sender = new JsonObject();
        sender.addProperty("name", SENDER_NAME);
        sender.addProperty("email", SENDER_EMAIL);
        emailBody.add("sender", sender);
        
        JsonArray toArray = new JsonArray();
        for (String email : recipients) {
            JsonObject recipient = new JsonObject();
            recipient.addProperty("email", email);
            toArray.add(recipient);
        }
        emailBody.add("to", toArray);
        
        emailBody.addProperty("subject", getAlertSubject(alert));
        emailBody.addProperty("htmlContent", getAlertHtmlContent(alert));
        
        httpPost.setEntity(new StringEntity(emailBody.toString()));
        
        try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
            int statusCode = response.getCode();
            return statusCode >= 200 && statusCode < 300;
        }
    }
    
    private static boolean sendViaSMTP(List<String> recipients, Alert alert) {
        if (SMTP_HOST == null || SMTP_HOST.equals("smtp-relay.brevo.com")) {
            System.err.println("SMTP not configured properly");
            return false;
        }
        
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", SMTP_PORT);
        
        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(SMTP_USERNAME, SMTP_PASSWORD);
            }
        });
        
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(SENDER_EMAIL, SENDER_NAME));
            
            InternetAddress[] addresses = recipients.stream()
                    .map(email -> {
                        try {
                            return new InternetAddress(email);
                        } catch (Exception e) {
                            return null;
                        }
                    })
                    .filter(address -> address != null)
                    .toArray(InternetAddress[]::new);
            
            message.setRecipients(Message.RecipientType.TO, addresses);
            message.setSubject(getAlertSubject(alert));
            message.setContent(getAlertHtmlContent(alert), "text/html");
            
            Transport.send(message);
            return true;
            
        } catch (Exception e) {
            System.err.println("SMTP sending failed: " + e.getMessage());
            return false;
        }
    }
    
    private static String getAlertSubject(Alert alert) {
        return String.format("MultiLab Alert [%s]: %s - %s", 
                alert.getSeverity(), alert.getHostname(), alert.getAlertType());
    }
    
    private static String getAlertHtmlContent(Alert alert) {
        String severityColor = getSeverityColor(alert.getSeverity());
        
        return String.format(
            "<html><body style='font-family: Arial, sans-serif; margin: 20px;'>" +
            "<div style='border-left: 5px solid %s; padding: 20px; background-color: #f9f9f9;'>" +
            "<h2 style='color: %s; margin-top: 0;'>MultiLab System Alert</h2>" +
            "<table style='width: 100%%; border-collapse: collapse;'>" +
            "<tr><td style='padding: 8px; font-weight: bold; background-color: #f0f0f0;'>Severity:</td>" +
            "<td style='padding: 8px; color: %s; font-weight: bold;'>%s</td></tr>" +
            "<tr><td style='padding: 8px; font-weight: bold; background-color: #f0f0f0;'>Computer:</td>" +
            "<td style='padding: 8px;'>%s</td></tr>" +
            "<tr><td style='padding: 8px; font-weight: bold; background-color: #f0f0f0;'>Alert Type:</td>" +
            "<td style='padding: 8px;'>%s</td></tr>" +
            "<tr><td style='padding: 8px; font-weight: bold; background-color: #f0f0f0;'>Time:</td>" +
            "<td style='padding: 8px;'>%s</td></tr>" +
            "</table>" +
            "<h3 style='margin-top: 20px; color: #333;'>Message:</h3>" +
            "<p style='background-color: white; padding: 15px; border-radius: 4px; border: 1px solid #ddd;'>%s</p>" +
            "%s" +
            "<hr style='margin-top: 30px; border: none; border-top: 1px solid #ddd;'>" +
            "<p style='font-size: 12px; color: #666;'>This is an automated alert from MultiLab Monitoring System.</p>" +
            "</div></body></html>",
            severityColor, severityColor, severityColor, alert.getSeverity(),
            alert.getHostname(), alert.getAlertType(), 
            new java.util.Date(alert.getCreatedAt()),
            alert.getMessage(),
            alert.getDetails() != null && !alert.getDetails().isEmpty() ? 
                String.format("<h3 style='margin-top: 20px; color: #333;'>Details:</h3>" +
                             "<p style='background-color: white; padding: 15px; border-radius: 4px; border: 1px solid #ddd;'>%s</p>", 
                             alert.getDetails()) : ""
        );
    }
    
    private static String getSeverityColor(Alert.Severity severity) {
        switch (severity) {
            case CRITICAL: return "#dc3545";
            case HIGH: return "#fd7e14";
            case MEDIUM: return "#ffc107";
            case LOW: return "#28a745";
            default: return "#6c757d";
        }
    }
    
    public static boolean sendTestEmail(String recipient) {
        Alert testAlert = new Alert(0, "Test-Computer", Alert.AlertType.CUSTOM, 
                                  Alert.Severity.MEDIUM, "Test Alert", 
                                  "This is a test email from MultiLab system to verify email configuration.");
        return sendAlertEmail(List.of(recipient), testAlert);
    }
}
