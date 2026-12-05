package mailbox;

import java.io.*;
import java.net.*;
import java.util.*;

/**
 * POP3-style server on port 1110 (unprivileged mirror of port 110).
 * One thread per client (ServerSocket.accept() in a loop).
 *
 * Commands supported (standard POP3):
 *   USER <username>   -> +OK (if the user exists) / -ERR
 *   PASS <password>   -> +OK (login ok) / -ERR (wrong password)
 *   STAT              -> +OK <count> <total bytes>
 *   LIST              -> +OK, then "n size" lines, then "."
 *   RETR <n>          -> +OK, then the full mail, then "."
 *   DELE <n>          -> +OK (marked for deletion; applied on QUIT)
 *   RSET              -> +OK (unmark all deletions)
 *   QUIT              -> +OK (applies deletions, closes connection)
 *
 * MailBox extension for the Sent folder (same idea as above, for sent mail):
 *   SENTSTAT          -> +OK <count> <total bytes>
 *   SENTLIST          -> +OK, then "n size" lines, then "."
 *   SENTRETR <n>      -> +OK, then the full sent mail, then "."
 *   SENTDELE <n>      -> +OK (marked for deletion; applied on QUIT)
 *
 * Mail numbers are 1-based, in the same order as LIST shows them.
 */
public class Pop3Server extends Thread {
    public static final int POP3_PORT = 1110;
    private ServerSocket serverSocket;

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(POP3_PORT);
            System.out.println("[POP3] Listening on port " + POP3_PORT);
            while (true) {
                Socket client = serverSocket.accept();
                new Pop3Handler(client).start(); // one thread per client
            }
        } catch (IOException e) {
            System.err.println("[POP3] " + e.getMessage());
        }
    }

    private static class Pop3Handler extends Thread {
        private final Socket socket;

        Pop3Handler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            String user = null;
            boolean authed = false;
            List<Mail> mails = new ArrayList<>();
            List<Mail> sentMails = new ArrayList<>();
            Set<Integer> toDelete = new HashSet<>();
            Set<Integer> toDeleteSent = new HashSet<>();

            try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {

                out.println("+OK MailBox POP3 Server Ready");
                String line;
                while ((line = in.readLine()) != null) {
                    String cmd = line.trim();
                    String upper = cmd.toUpperCase();

                    if (upper.startsWith("USER ")) {
                        String name = cmd.substring(5).trim().toLowerCase();
                        if (UserStore.exists(name)) {
                            user = name;
                            out.println("+OK User accepted");
                        } else {
                            out.println("-ERR No such user");
                        }
                    } else if (upper.startsWith("PASS ")) {
                        if (user == null) {
                            out.println("-ERR Send USER first");
                        } else if (UserStore.authenticate(user, cmd.substring(5).trim())) {
                            authed = true;
                            mails = MailStore.listMails(user);
                            sentMails = MailStore.listSentMails(user);
                            out.println("+OK Logged in, " + mails.size() + " message(s)");
                        } else {
                            out.println("-ERR Wrong password");
                        }
                    } else if (!authed) {
                        out.println("-ERR Please login first (USER + PASS)");
                    } else if (upper.equals("STAT")) {
                        long bytes = 0;
                        for (int i = 0; i < mails.size(); i++) {
                            if (!toDelete.contains(i)) bytes += mails.get(i).body.length();
                        }
                        int count = mails.size() - toDelete.size();
                        out.println("+OK " + count + " " + bytes);
                    } else if (upper.equals("LIST")) {
                        out.println("+OK " + (mails.size() - toDelete.size()) + " messages");
                        for (int i = 0; i < mails.size(); i++) {
                            if (!toDelete.contains(i)) {
                                out.println((i + 1) + " " + mails.get(i).body.length());
                            }
                        }
                        out.println(".");
                    } else if (upper.startsWith("RETR ")) {
                        int n = parseNumber(cmd);
                        if (n < 1 || n > mails.size() || toDelete.contains(n - 1)) {
                            out.println("-ERR No such message");
                        } else {
                            Mail m = mails.get(n - 1);
                            out.println("+OK Message follows");
                            out.println("From: " + m.from);
                            out.println("To: " + m.to);
                            out.println("Subject: " + m.subject);
                            out.println("Date: " + m.date);
                            out.println("");
                            out.println(m.body);
                            out.println(".");
                        }
                    } else if (upper.startsWith("DELE ")) {
                        int n = parseNumber(cmd);
                        if (n < 1 || n > mails.size()) {
                            out.println("-ERR No such message");
                        } else {
                            toDelete.add(n - 1);
                            out.println("+OK Message " + n + " marked for deletion");
                        }
                    } else if (upper.equals("RSET")) {
                        toDelete.clear();
                        toDeleteSent.clear();
                        out.println("+OK Deletion marks cleared");
                    } else if (upper.equals("SENTSTAT")) {
                        long bytes = 0;
                        for (int i = 0; i < sentMails.size(); i++) {
                            if (!toDeleteSent.contains(i)) bytes += sentMails.get(i).body.length();
                        }
                        out.println("+OK " + (sentMails.size() - toDeleteSent.size()) + " " + bytes);
                    } else if (upper.equals("SENTLIST")) {
                        out.println("+OK " + (sentMails.size() - toDeleteSent.size()) + " messages");
                        for (int i = 0; i < sentMails.size(); i++) {
                            if (!toDeleteSent.contains(i)) {
                                out.println((i + 1) + " " + sentMails.get(i).body.length());
                            }
                        }
                        out.println(".");
                    } else if (upper.startsWith("SENTRETR ")) {
                        int n = parseNumber(cmd);
                        if (n < 1 || n > sentMails.size() || toDeleteSent.contains(n - 1)) {
                            out.println("-ERR No such message");
                        } else {
                            Mail m = sentMails.get(n - 1);
                            out.println("+OK Message follows");
                            out.println("From: " + m.from);
                            out.println("To: " + m.to);
                            out.println("Subject: " + m.subject);
                            out.println("Date: " + m.date);
                            out.println("");
                            out.println(m.body);
                            out.println(".");
                        }
                    } else if (upper.startsWith("SENTDELE ")) {
                        int n = parseNumber(cmd);
                        if (n < 1 || n > sentMails.size()) {
                            out.println("-ERR No such message");
                        } else {
                            toDeleteSent.add(n - 1);
                            out.println("+OK Message " + n + " marked for deletion");
                        }
                    } else if (upper.equals("QUIT")) {
                        for (int i : toDelete) {
                            MailStore.deleteMail(user, mails.get(i).id);
                        }
                        for (int i : toDeleteSent) {
                            MailStore.deleteSentMail(user, sentMails.get(i).id);
                        }
                        out.println("+OK Bye");
                        break;
                    } else {
                        out.println("-ERR Unknown command");
                    }
                }
            } catch (IOException e) {
                System.err.println("[POP3] Client error: " + e.getMessage());
            } finally {
                try { socket.close(); } catch (IOException ignored) {}
            }
        }

        private int parseNumber(String cmd) {
            try {
                return Integer.parseInt(cmd.split("\\s+")[1]);
            } catch (Exception e) {
                return -1;
            }
        }
    }
}
