package com.multilab.server.service;

import com.multilab.common.model.User;
import com.multilab.common.util.ConfigLoader;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.*;
import java.security.Key;
import java.util.*;
import java.util.Date;

public class AuthService {
    
    private static final String JWT_SECRET = ConfigLoader.getProperty("jwt.secret", "default-secret-change-in-production");
    private static final long JWT_EXPIRATION_MS = 86400000; // 24 hours
    private static final Key JWT_KEY = Keys.hmacShaKeyFor(JWT_SECRET.getBytes());
    
    private Connection conn;
    
    public AuthService(Connection connection) {
        this.conn = connection;
        initializeDefaultAdmin();
    }
    
    private void initializeDefaultAdmin() {
        try {
            // Check if admin user exists
            String checkSql = "SELECT COUNT(*) FROM users WHERE username = 'admin'";
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(checkSql)) {
                
                if (rs.next() && rs.getInt(1) == 0) {
                    // Create default admin user
                    String passwordHash = BCrypt.hashpw("admin123", BCrypt.gensalt());
                    String insertSql = "INSERT INTO users (username, password_hash, email, role, is_active, created_at) " +
                                     "VALUES (?, ?, ?, 'ADMIN', TRUE, CURRENT_TIMESTAMP)";
                    
                    try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                        pstmt.setString(1, "admin");
                        pstmt.setString(2, passwordHash);
                        pstmt.setString(3, "admin@multilab.local");
                        pstmt.executeUpdate();
                        
                        System.out.println("Default admin user created: admin/admin123");
                        
                        // Create notification settings for admin
                        String notifSql = "INSERT INTO notification_settings (user_id, email_alerts, desktop_alerts) " +
                                        "VALUES (?, TRUE, TRUE)";
                        try (PreparedStatement notifPstmt = conn.prepareStatement(notifSql)) {
                            notifPstmt.setInt(1, getLastInsertId());
                            notifPstmt.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Failed to initialize default admin: " + e.getMessage());
        }
    }
    
    private int getLastInsertId() throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT LAST_INSERT_ID()")) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        return -1;
    }
    
    public AuthResult authenticate(String username, String password, String ipAddress) {
        try {
            String sql = "SELECT id, username, password_hash, email, role, is_active FROM users " +
                        "WHERE username = ? AND is_active = TRUE";
            
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, username);
                
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        String storedHash = rs.getString("password_hash");
                        
                        if (BCrypt.checkpw(password, storedHash)) {
                            // Authentication successful
                            User user = new User();
                            user.setId(rs.getInt("id"));
                            user.setUsername(rs.getString("username"));
                            user.setEmail(rs.getString("email"));
                            user.setRole(User.Role.valueOf(rs.getString("role")));
                            user.setActive(rs.getBoolean("is_active"));
                            
                            // Update last login
                            updateLastLogin(user.getId());
                            
                            // Log the login
                            logAuditAction(user.getId(), username, "LOGIN", null, "User logged in", ipAddress);
                            
                            // Generate JWT token
                            String token = generateJwtToken(user);
                            
                            return new AuthResult(true, "Authentication successful", user, token);
                        }
                    }
                }
            }
            
            // Authentication failed
            logAuditAction(null, username, "LOGIN_FAILED", null, "Invalid credentials", ipAddress);
            return new AuthResult(false, "Invalid username or password", null, null);
            
        } catch (SQLException e) {
            System.err.println("Authentication error: " + e.getMessage());
            return new AuthResult(false, "Authentication service error", null, null);
        }
    }
    
    private void updateLastLogin(int userId) {
        String sql = "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to update last login: " + e.getMessage());
        }
    }
    
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(JWT_KEY).build().parse(token);
            return true;
        } catch (JwtException e) {
            return false;
        }
    }
    
    public User getUserFromToken(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(JWT_KEY)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            
            String username = claims.getSubject();
            return getUserByUsername(username);
            
        } catch (JwtException e) {
            return null;
        }
    }
    
    private User getUserByUsername(String username) {
        String sql = "SELECT id, username, email, role, is_active FROM users WHERE username = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    User user = new User();
                    user.setId(rs.getInt("id"));
                    user.setUsername(rs.getString("username"));
                    user.setEmail(rs.getString("email"));
                    user.setRole(User.Role.valueOf(rs.getString("role")));
                    user.setActive(rs.getBoolean("is_active"));
                    return user;
                }
            }
        } catch (SQLException e) {
            System.err.println("Failed to get user: " + e.getMessage());
        }
        return null;
    }
    
    private String generateJwtToken(User user) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + JWT_EXPIRATION_MS);
        
        return Jwts.builder()
                .setSubject(user.getUsername())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(JWT_KEY)
                .compact();
    }
    
    public boolean createUser(String username, String password, String email, User.Role role, int createdBy) {
        try {
            // Check if user already exists
            if (getUserByUsername(username) != null) {
                return false;
            }
            
            String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt());
            String sql = "INSERT INTO users (username, password_hash, email, role, is_active, created_at) " +
                        "VALUES (?, ?, ?, ?, TRUE, CURRENT_TIMESTAMP)";
            
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, username);
                pstmt.setString(2, passwordHash);
                pstmt.setString(3, email);
                pstmt.setString(4, role.name());
                
                int result = pstmt.executeUpdate();
                
                if (result > 0) {
                    // Create notification settings
                    String notifSql = "INSERT INTO notification_settings (user_id, email_alerts, desktop_alerts) " +
                                    "VALUES (?, TRUE, TRUE)";
                    try (PreparedStatement notifPstmt = conn.prepareStatement(notifSql)) {
                        notifPstmt.setInt(1, getLastInsertId());
                        notifPstmt.executeUpdate();
                    }
                    
                    logAuditAction(createdBy, username, "CREATE_USER", null, "User created", null);
                    return true;
                }
            }
        } catch (SQLException e) {
            System.err.println("Failed to create user: " + e.getMessage());
        }
        return false;
    }
    
    public boolean updateUser(int userId, String email, User.Role role, int updatedBy) {
        String sql = "UPDATE users SET email = ?, role = ? WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, email);
            pstmt.setString(2, role.name());
            pstmt.setInt(3, userId);
            
            int result = pstmt.executeUpdate();
            
            if (result > 0) {
                User user = getUserById(userId);
                if (user != null) {
                    logAuditAction(updatedBy, user.getUsername(), "UPDATE_USER", null, 
                                 String.format("Updated email=%s, role=%s", email, role), null);
                }
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Failed to update user: " + e.getMessage());
        }
        return false;
    }
    
    public boolean deleteUser(int userId, int deletedBy) {
        User user = getUserById(userId);
        if (user == null) {
            return false;
        }
        
        // Don't allow deletion of the last admin
        if (user.getRole() == User.Role.ADMIN && getAdminCount() <= 1) {
            return false;
        }
        
        String sql = "UPDATE users SET is_active = FALSE WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            
            int result = pstmt.executeUpdate();
            
            if (result > 0) {
                logAuditAction(deletedBy, user.getUsername(), "DELETE_USER", null, "User deactivated", null);
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Failed to delete user: " + e.getMessage());
        }
        return false;
    }
    
    private User getUserById(int userId) {
        String sql = "SELECT id, username, email, role, is_active FROM users WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    User user = new User();
                    user.setId(rs.getInt("id"));
                    user.setUsername(rs.getString("username"));
                    user.setEmail(rs.getString("email"));
                    user.setRole(User.Role.valueOf(rs.getString("role")));
                    user.setActive(rs.getBoolean("is_active"));
                    return user;
                }
            }
        } catch (SQLException e) {
            System.err.println("Failed to get user by ID: " + e.getMessage());
        }
        return null;
    }
    
    private int getAdminCount() {
        String sql = "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND is_active = TRUE";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("Failed to get admin count: " + e.getMessage());
        }
        return 0;
    }
    
    public List<User> getAllUsers() {
        List<User> users = new ArrayList<>();
        String sql = "SELECT id, username, email, role, is_active, created_at, last_login FROM users " +
                    "ORDER BY created_at DESC";
        
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                User user = new User();
                user.setId(rs.getInt("id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setRole(User.Role.valueOf(rs.getString("role")));
                user.setActive(rs.getBoolean("is_active"));
                user.setCreatedAt(rs.getTimestamp("created_at").getTime());
                
                Timestamp lastLogin = rs.getTimestamp("last_login");
                if (lastLogin != null) {
                    user.setLastLogin(lastLogin.getTime());
                }
                
                users.add(user);
            }
            
        } catch (SQLException e) {
            System.err.println("Failed to get all users: " + e.getMessage());
        }
        
        return users;
    }
    
    public void logAuditAction(Integer userId, String username, String action, String target, String details, String ipAddress) {
        String sql = "INSERT INTO audit_logs (user_id, action, target, details, ip_address) " +
                    "VALUES (?, ?, ?, ?, ?)";
        
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (userId != null) {
                pstmt.setInt(1, userId);
            } else {
                pstmt.setNull(1, Types.INTEGER);
            }
            pstmt.setString(2, action);
            pstmt.setString(3, target);
            pstmt.setString(4, details);
            pstmt.setString(5, ipAddress);
            
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
            System.err.println("Failed to log audit action: " + e.getMessage());
        }
    }
    
    public static class AuthResult {
        private final boolean success;
        private final String message;
        private final User user;
        private final String token;
        
        public AuthResult(boolean success, String message, User user, String token) {
            this.success = success;
            this.message = message;
            this.user = user;
            this.token = token;
        }
        
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public User getUser() { return user; }
        public String getToken() { return token; }
    }
}
