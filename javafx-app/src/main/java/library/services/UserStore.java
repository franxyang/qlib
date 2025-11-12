package library.services;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import library.models.UserRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Very small JSON-backed store for account information.
 *
 * <p>This class keeps the on-disk format as a JSON array with objects of the
 * form {"username":"...","password":"...","fullName":"...","role":"...","active":true}.
 * The JSON is intentionally simple so it can be parsed with a regular
 * expression without depending on additional libraries.</p>
 */
public final class UserStore {

    private static final UserStore INSTANCE = new UserStore();

    private static final Pattern ENTRY_PATTERN = Pattern.compile(
        "\\{\\s*\\\"username\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"\\s*,\\s*" +
        "\\\"password\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"\\s*,\\s*" +
        "\\\"fullName\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"\\s*,\\s*" +
        "\\\"role\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"\\s*,\\s*" +
        "\\\"active\\\"\\s*:\\s*(true|false)\\s*\\}");

    private final Path storePath;
    private final ObservableList<UserRecord> observableUsers = FXCollections.observableArrayList();
    private List<UserRecord> cache = new ArrayList<>();

    private UserStore() {
        Path directory = Path.of(System.getProperty("user.home"), ".library_app");
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create data directory", e);
        }
        this.storePath = directory.resolve("users.json");
        ensureFileExists();
        reloadCache();
    }

    public static UserStore getInstance() {
        return INSTANCE;
    }

    public synchronized boolean validateCredentials(String role, String username, String password) {
        Optional<UserRecord> record = findByRoleAndUsername(role, username);
        return record.filter(UserRecord::isActive)
                     .map(r -> r.getPassword().equals(password))
                     .orElse(false);
    }

    public synchronized UserRecord registerUser(UserRecord record) {
        requireNonBlank(record.getRole(), "role");
        requireNonBlank(record.getUsername(), "username");
        requireNonBlank(record.getFullName(), "full name");
        requireNonBlank(record.getPassword(), "password");

        Optional<UserRecord> existing = findByRoleAndUsername(record.getRole(), record.getUsername());
        if (existing.isPresent()) {
            throw new IllegalStateException("An account with the same role and username already exists.");
        }

        UserRecord sanitized = record.isActive() ? record : record.withActive(true);
        cache.add(sanitized);
        persistAndBroadcast();
        return sanitized;
    }

    public synchronized Optional<UserRecord> findUser(String role, String username) {
        return findByRoleAndUsername(role, username);
    }

    public synchronized List<UserRecord> snapshot() {
        return List.copyOf(cache);
    }

    public synchronized ObservableList<UserRecord> getObservableUsers() {
        return FXCollections.unmodifiableObservableList(observableUsers);
    }

    public synchronized UserRecord updateProfile(String role, String username, String newFullName, String newPassword) {
        requireNonBlank(role, "role");
        requireNonBlank(username, "username");
        requireNonBlank(newFullName, "full name");
        requireNonBlank(newPassword, "password");

        UserRecord existing = findByRoleAndUsername(role, username)
                .orElseThrow(() -> new IllegalStateException("User does not exist."));

        UserRecord updated = existing.withCredentials(newPassword, newFullName);
        replaceRecord(existing, updated);
        persistAndBroadcast();
        return updated;
    }

    public synchronized UserRecord updateActiveState(String actingRole, String targetRole, String username, boolean active) {
        requireNonBlank(actingRole, "acting role");
        requireNonBlank(targetRole, "target role");
        requireNonBlank(username, "username");

        if (!"librarian".equalsIgnoreCase(actingRole)) {
            throw new SecurityException("Only librarians can change activation state.");
        }
        if ("librarian".equalsIgnoreCase(targetRole)) {
            throw new SecurityException("Librarian accounts cannot be deactivated by peers.");
        }

        UserRecord existing = findByRoleAndUsername(targetRole, username)
                .orElseThrow(() -> new IllegalStateException("User does not exist."));

        UserRecord updated = existing.withActive(active);
        replaceRecord(existing, updated);
        persistAndBroadcast();
        return updated;
    }

    private Optional<UserRecord> findByRoleAndUsername(String role, String username) {
        String normalizedRole = normalize(role);
        String normalizedUsername = normalize(username);
        return cache.stream()
                .filter(r -> normalize(r.getRole()).equals(normalizedRole)
                          && normalize(r.getUsername()).equals(normalizedUsername))
                .findFirst();
    }

    private void ensureFileExists() {
        if (Files.exists(storePath)) {
            return;
        }
        try {
            Files.writeString(storePath, "{\"users\":[]}", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to initialize user store", e);
        }
    }

    private List<UserRecord> readAllFromDisk() {
        try {
            if (!Files.exists(storePath)) {
                ensureFileExists();
            }
            String content = Files.readString(storePath, StandardCharsets.UTF_8);
            return parse(content);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read user store", e);
        }
    }

    private void reloadCache() {
        this.cache = readAllFromDisk();
        observableUsers.setAll(cache);
    }

    private void replaceRecord(UserRecord existing, UserRecord updated) {
        for (int i = 0; i < cache.size(); i++) {
            UserRecord r = cache.get(i);
            if (r == existing) {
                cache.set(i, updated);
                return;
            }
        }
        throw new IllegalStateException("Existing user record could not be replaced.");
    }

    private void persistAndBroadcast() {
        writeAll(cache);
        observableUsers.setAll(cache);
    }

    private void writeAll(List<UserRecord> records) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"users\":[");
        for (int i = 0; i < records.size(); i++) {
            UserRecord r = records.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append('{')
              .append("\"username\":\"").append(escape(r.getUsername())).append('\"')
              .append(',')
              .append("\"password\":\"").append(escape(r.getPassword())).append('\"')
              .append(',')
              .append("\"fullName\":\"").append(escape(r.getFullName())).append('\"')
              .append(',')
              .append("\"role\":\"").append(escape(r.getRole())).append('\"')
              .append(',')
              .append("\"active\":").append(r.isActive())
              .append('}');
        }
        sb.append("]}");

        try {
            Files.writeString(storePath, sb.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to persist user store", e);
        }
    }

    private List<UserRecord> parse(String json) {
        List<UserRecord> records = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return records;
        }

        Matcher matcher = ENTRY_PATTERN.matcher(json);
        while (matcher.find()) {
            String username = unescape(matcher.group(1));
            String password = unescape(matcher.group(2));
            String fullName = unescape(matcher.group(3));
            String role = unescape(matcher.group(4));
            boolean active = Boolean.parseBoolean(matcher.group(5));
            records.add(new UserRecord(username, password, fullName, role, active));
        }
        return records;
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String unescape(String value) {
        return value.replace("\\\\", "\\").replace("\\\"", "\"");
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private void requireNonBlank(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
