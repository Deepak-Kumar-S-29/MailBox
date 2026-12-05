package mailbox;

import java.io.*;
import java.net.*;

/**
 * SMTP-style server on port 2525 (unprivileged mirror of port 25).
 * One thread per client (ServerSocket.accept() in a loop).
 *
 * Commands supported:
 *   HELO / EHLO <domain>        -> 250 Hello
 *   MAIL FROM:<user>            -> 250 OK
 *   RCPT TO:<user>              -> 250 OK, or 550 if the user does not exist
 *   DATA                        -> 354 End data with <CRLF>.<CRLF>
 *     (first line = Subject, rest = body, ends with a line containing only .)
 *   RSET                        -> 250 OK (reset the current mail)
 *   NOOP                        -> 250 OK
 *   REGISTER <user> <password>  -> 250 OK / 550 already exists
 *     (MailBox extension: real SMTP has no registration; this is how the
 *      client creates an account, purely over a socket.)
 *   QUIT                        -> 221 Bye
 */
public class SmtpServer extends Thread {
    public static final int SMTP_PORT = 2525;
    private ServerSocket serverSocket;

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(SMTP_PORT);
            System.out.println("[SMTP] Listening on port " + SMTP_PORT);
            while (true) {
                Socket client = serverSocket.accept();
                new SmtpHandler(client).start(); // one thread per client
            }
        } catch (IOException e) {
            System.err.println("[SMTP] " + e.getMessage());
        }
    }

    private static class SmtpHandler extends Thread {
        private final Socket socket;

        SmtpHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            String from = null, to = null;
            try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {

                out.println("220 MailBox SMTP Server Ready");
                String line;
                while ((line = in.readLine()) != null) {
                    String cmd = line.trim();
                    String upper = cmd.toUpperCase();

                    if (upper.startsWith("HELO") || upper.startsWith("EHLO")) {
                        out.println("250 Hello " + socket.getInetAddress().getHostAddress());
                    } else if (upper.startsWith("MAIL FROM:")) {
                        from = extractAddress(cmd.substring(10));
                        out.println("250 OK");
                    } else if (upper.startsWith("RCPT TO:")) {
                        to = extractAddress(cmd.substring(8));
                        if (!UserStore.exists(to)) {
                            out.println("550 No such user: " + to);
                            to = null;
                        } else {
                            out.println("250 OK");
                        }
                    } else if (upper.equals("DATA")) {
                        if (from == null || to == null) {
                            out.println("503 Need MAIL FROM and RCPT TO first");
                            continue;
                        }
                        out.println("354 End data with <CRLF>.<CRLF>");
                        String subject = "";
                        StringBuilder body = new StringBuilder();
                        boolean firstLine = true;
                        String dataLine;
                        while ((dataLine = in.readLine()) != null && !dataLine.equals(".")) {
                            if (firstLine) {
                                subject = dataLine; // first line of DATA is the subject
                                firstLine = false;
                            } else {
                                body.append(dataLine).append("\n");
                            }
                        }
                        MailStore.saveMail(from, to, subject, body.toString().trim());
                        MailStore.saveSentMail(from, to, subject, body.toString().trim());
                        System.out.println("[SMTP] Mail from " + from + " to " + to + " delivered.");
                        from = null;
                        to = null;
                        out.println("250 OK: Message accepted for delivery");
                    } else if (upper.startsWith("REGISTER ")) {
                        String[] parts = cmd.split("\\s+");
                        if (parts.length == 3 && UserStore.register(parts[1], parts[2])) {
                            out.println("250 OK: User registered");
                        } else {
                            out.println("550 Registration failed (user exists or bad name)");
                        }
                    } else if (upper.equals("RSET")) {
                        from = null;
                        to = null;
                        out.println("250 OK");
                    } else if (upper.equals("NOOP")) {
                        out.println("250 OK");
                    } else if (upper.equals("QUIT")) {
                        out.println("221 Bye");
                        break;
                    } else {
                        out.println("500 Unknown command");
                    }
                }
            } catch (IOException e) {
                System.err.println("[SMTP] Client error: " + e.getMessage());
            } finally {
                try { socket.close(); } catch (IOException ignored) {}
            }
        }

        /** "alice" or "<alice>" or "alice@localhost" -> "alice" */
        private String extractAddress(String raw) {
            String a = raw.trim().replace("<", "").replace(">", "").trim();
            if (a.contains("@")) a = a.substring(0, a.indexOf('@'));
            return a.toLowerCase();
        }
    }
}
