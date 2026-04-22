import java.util.Properties;
import javax.mail.*;
import javax.mail.internet.*;

public class TestSMTP {
    public static void main(String[] args) {
        System.out.println("Testing Brevo SMTP Configuration...");
        
        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp-relay.brevo.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        
        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication("a1b3b8001@smtp-brevo.com", "G@yu3084");
            }
        });
        
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress("gayathrimuthu.cse@gmail.com"));
            message.setRecipients(
                Message.RecipientType.TO,
                InternetAddress.parse("gayathrimuthu.cse@gmail.com")
            );
            message.setSubject("MultiLab SMTP Test");
            message.setText("This is a test email from MultiLab SMTP configuration.");
            
            Transport.send(message);
            
            System.out.println("SUCCESS: SMTP email sent successfully!");
            System.out.println("Check your inbox at gayathrimuthu.cse@gmail.com");
            
        } catch (MessagingException e) {
            System.out.println("FAILED: Could not send SMTP email");
            System.out.println("Error: " + e.getMessage());
        }
    }
}
