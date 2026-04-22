import com.multilab.common.service.EmailService;
import com.multilab.common.model.Alert;
import com.multilab.common.model.Alert.Severity;
import java.util.Arrays;
import java.util.Date;

public class TestEmail {
    public static void main(String[] args) {
        System.out.println("Testing Brevo Email Configuration...");
        
        // Create a test alert
        Alert testAlert = new Alert();
        testAlert.setId(1);
        testAlert.setHostname("test-computer");
        testAlert.setAlertType(com.multilab.common.model.Alert.AlertType.HIGH_CPU);
        testAlert.setSeverity(Severity.HIGH);
        testAlert.setMessage("CPU usage exceeded 80% threshold");
        testAlert.setCreatedAt(new Date().getTime());
        testAlert.setResolved(false);
        
        // Send test email to your configured email address
        boolean success = EmailService.sendAlertEmail(
            Arrays.asList("gayathrimuthu.cse@gmail.com"), 
            testAlert
        );
        
        if (success) {
            System.out.println("SUCCESS: Test email sent successfully!");
            System.out.println("Check your inbox at gayathrimuthu.cse@gmail.com");
        } else {
            System.out.println("FAILED: Could not send test email");
            System.out.println("Please check your Brevo configuration");
        }
    }
}
