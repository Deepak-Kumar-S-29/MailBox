package mailbox;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Stores user accounts in a text file: data/users.txt
 * One line per user:  username:password
 * (Plain text passwords are fine for a college LAN demo; a real system
 * would store password hashes. This is noted in the README.)
 */
public class UserStore {
    private static final Path USERS_FILE = Paths.get("data", "users.txt");

    /** Create the file (and the data folder) if they do not exist yet. */
    public static synchronized void init() throws IOException {
        Files.createDirectories(USERS_FILE.getParent());
        if (!Files.exists(USERS_FILE)) {
            Files.createFile(USERS_FILE);
        }
    }

    /** Does this username exist? */
    public static synchronized boolean exists(String username) throws IOException {
        return load().containsKey(username);
    }

    /** Check username + password. */
    public static synchronized boolean authenticate(String username, String password) throws IOException {
        String stored = load().get(username);
        return stored != null && stored.equals(password);
    }

    /** Add a new user. Returns false if the username is already taken. */
    public static synchronized boolean register(String username, String password) throws IOException {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return false;
        }
        username = username.trim().toLowerCase();
        if (username.contains(":") || username.contains(" ") || username.contains("/")) {
            return false; // keep usernames safe to use as folder names
        }
        Map<String, String> users = load();
        if (users.containsKey(username)) {
            return false;
        }
        users.put(username, password);
        save(users);
        MailStore.createUserFolder(username);
        return true;
    }

    /** Seed demo users (alice / bob, password 1234) on a fresh server. */
    public static synchronized void seedDemoUsers() throws IOException {
        init();
        if (!exists("alice")) {
            register("alice", "1234");
        }
        if (!exists("bob")) {
            register("bob", "1234");
        }
    }

    private static Map<String, String> load() throws IOException {
        init();
        Map<String, String> users = new LinkedHashMap<>();
        for (String line : Files.readAllLines(USERS_FILE)) {
            line = line.trim();
            if (line.isEmpty() || !line.contains(":")) continue;
            int i = line.indexOf(':');
            users.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
        }
        return users;
    }

    private static void save(Map<String, String> users) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> e : users.entrySet()) {
            lines.add(e.getKey() + ":" + e.getValue());
        }
        Files.write(USERS_FILE, lines);
    }
}
