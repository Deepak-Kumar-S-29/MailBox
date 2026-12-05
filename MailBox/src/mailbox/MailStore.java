package mailbox;

import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Mail storage: one folder per user under data/mailbox/<username>/inbox/
 * Each mail is one text file:
 *   From: alice
 *   To: bob
 *   Subject: Hello
 *   Date: 24 Nov 2026, 10:30
 *   <blank line>
 *   <body>
 */
public class MailStore {
    private static final Path BASE = Paths.get("data", "mailbox");

    public static void createUserFolder(String username) throws IOException {
        Files.createDirectories(inboxDir(username));
    }

    private static Path inboxDir(String username) {
        return BASE.resolve(username).resolve("inbox");
    }

    private static Path sentDir(String username) {
        return BASE.resolve(username).resolve("sent");
    }

    /** Save a mail into the recipient's inbox. Returns the mail id (file name). */
    public static synchronized String saveMail(String from, String to, String subject, String body) throws IOException {
        createUserFolder(to);
        String date = new SimpleDateFormat("dd MMM yyyy, HH:mm").format(new Date());
        String id = System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + ".txt";
        String content = "From: " + from + "\n"
                + "To: " + to + "\n"
                + "Subject: " + subject + "\n"
                + "Date: " + date + "\n"
                + "\n" + body;
        Files.write(inboxDir(to).resolve(id), content.getBytes("UTF-8"));
        return id;
    }

    /** Save a copy into the sender's Sent folder (same mail, same date). */
    public static synchronized String saveSentMail(String from, String to, String subject, String body) throws IOException {
        Files.createDirectories(sentDir(from));
        String date = new SimpleDateFormat("dd MMM yyyy, HH:mm").format(new Date());
        String id = System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + ".txt";
        String content = "From: " + from + "\n"
                + "To: " + to + "\n"
                + "Subject: " + subject + "\n"
                + "Date: " + date + "\n"
                + "\n" + body;
        Files.write(sentDir(from).resolve(id), content.getBytes("UTF-8"));
        return id;
    }

    /** All mails in a user's Sent folder, newest first. */
    public static synchronized List<Mail> listSentMails(String username) throws IOException {
        List<Mail> mails = new ArrayList<>();
        Path dir = sentDir(username);
        if (!Files.exists(dir)) {
            return mails;
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.txt")) {
            for (Path p : ds) files.add(p);
        }
        files.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        for (Path p : files) {
            Mail m = readMailFile(p);
            if (m != null) mails.add(m);
        }
        return mails;
    }

    /** Delete one mail from the Sent folder by its id. */
    public static synchronized boolean deleteSentMail(String username, String id) throws IOException {
        return Files.deleteIfExists(sentDir(username).resolve(id));
    }

    /** All mails in a user's inbox, newest first. */
    public static synchronized List<Mail> listMails(String username) throws IOException {
        List<Mail> mails = new ArrayList<>();
        Path dir = inboxDir(username);
        if (!Files.exists(dir)) {
            return mails;
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.txt")) {
            for (Path p : ds) files.add(p);
        }
        files.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        for (Path p : files) {
            Mail m = readMailFile(p);
            if (m != null) mails.add(m);
        }
        return mails;
    }

    /** Read one mail by its id (file name). */
    public static synchronized Mail readMail(String username, String id) throws IOException {
        return readMailFile(inboxDir(username).resolve(id));
    }

    /** Delete one mail by its id. Returns true if it was deleted. */
    public static synchronized boolean deleteMail(String username, String id) throws IOException {
        return Files.deleteIfExists(inboxDir(username).resolve(id));
    }

    /** Search a user's inbox (subject / sender / body, case-insensitive). */
    public static synchronized List<Mail> search(String username, String keyword) throws IOException {
        String key = keyword.toLowerCase();
        List<Mail> found = new ArrayList<>();
        for (Mail m : listMails(username)) {
            if (m.from.toLowerCase().contains(key)
                    || m.subject.toLowerCase().contains(key)
                    || m.body.toLowerCase().contains(key)) {
                found.add(m);
            }
        }
        return found;
    }

    private static Mail readMailFile(Path p) throws IOException {
        if (!Files.exists(p)) return null;
        List<String> lines = Files.readAllLines(p, java.nio.charset.StandardCharsets.UTF_8);
        String from = "", to = "", subject = "", date = "";
        StringBuilder body = new StringBuilder();
        boolean inBody = false;
        for (String line : lines) {
            if (!inBody) {
                if (line.startsWith("From: ")) from = line.substring(6).trim();
                else if (line.startsWith("To: ")) to = line.substring(4).trim();
                else if (line.startsWith("Subject: ")) subject = line.substring(9).trim();
                else if (line.startsWith("Date: ")) date = line.substring(6).trim();
                else if (line.isEmpty()) inBody = true;
            } else {
                body.append(line).append("\n");
            }
        }
        return new Mail(p.getFileName().toString(), from, to, subject, date, body.toString().trim());
    }
}
