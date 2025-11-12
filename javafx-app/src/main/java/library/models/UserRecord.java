package library.models;

import java.util.Objects;

/**
 * Simple immutable record describing a user account stored in the JSON file.
 */
public class UserRecord {
    private final String username;
    private final String password;
    private final String fullName;
    private final String role;
    private final boolean active;

    public UserRecord(String username, String password, String fullName, String role) {
        this(username, password, fullName, role, true);
    }

    public UserRecord(String username, String password, String fullName, String role, boolean active) {
        this.username = Objects.requireNonNull(username);
        this.password = Objects.requireNonNull(password);
        this.fullName = Objects.requireNonNull(fullName);
        this.role = Objects.requireNonNull(role);
        this.active = active;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public UserRecord withCredentials(String newPassword, String newFullName) {
        if (Objects.equals(password, newPassword) && Objects.equals(fullName, newFullName)) {
            return this;
        }
        return new UserRecord(username, newPassword, newFullName, role, active);
    }

    public UserRecord withActive(boolean newActive) {
        if (this.active == newActive) {
            return this;
        }
        return new UserRecord(username, password, fullName, role, newActive);
    }
}
