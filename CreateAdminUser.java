import org.mindrot.jbcrypt.BCrypt;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class CreateAdminUser {
    public static void main(String[] args) {
        System.out.println("Creating default admin user...");
        
        try {
            // Connect to MySQL database
            Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/lab_monitoring", 
                "root", 
                ""
            );
            
            Statement stmt = conn.createStatement();
            
            // Check if admin user already exists
            var rs = stmt.executeQuery("SELECT COUNT(*) FROM users WHERE username = 'admin'");
            rs.next();
            int count = rs.getInt(1);
            
            if (count == 0) {
                // Create admin user with BCrypt password
                String hashedPassword = BCrypt.hashpw("admin123", BCrypt.gensalt());
                
                String sql = String.format(
                    "INSERT INTO users (username, password_hash, email, role, is_active) VALUES " +
                    "('admin', '%s', 'admin@multilab.local', 'ADMIN', true)",
                    hashedPassword
                );
                
                stmt.executeUpdate(sql);
                System.out.println("SUCCESS: Default admin user created");
                System.out.println("Username: admin");
                System.out.println("Password: admin123");
                System.out.println("Role: ADMIN");
            } else {
                System.out.println("Admin user already exists");
            }
            
            conn.close();
            
        } catch (Exception e) {
            System.out.println("Error creating admin user: " + e.getMessage());
        }
    }
}
