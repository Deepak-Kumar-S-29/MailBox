package mailbox;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.List;

/**
 * MailBox client — Java Swing GUI.
 * Talks to the server ONLY through sockets (SMTP on 2525, POP3 on 1110).
 * It never reads the server's files directly.
 *
 * Run:  java -cp out mailbox.MailClient
 *
 * Screens: Login -> Inbox / Sent (list, search, refresh, delete)
 *          Compose (new mail) -> sent via SMTP, copy saved in Sent
 *          Read mail (double-click a mail in the inbox or sent list)
 */
public class MailClient {

    public static final int SMTP_PORT = 2525;
    public static final int POP3_PORT = 1110;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }

    // ------------------------------------------------------------------
    // Socket helpers (the actual SMTP / POP3 protocol)
    // ------------------------------------------------------------------

    /** Check login with POP3: USER + PASS. Returns null on success, error text otherwise. */
    public static String checkLogin(String host, String user, String pass) {
        try (Socket s = new Socket(host, POP3_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine(); // +OK greeting
            out.println("USER " + user);
            String r1 = in.readLine();
            if (r1 == null || r1.startsWith("-ERR")) return "No such user.";
            out.println("PASS " + pass);
            String r2 = in.readLine();
            if (r2 == null || r2.startsWith("-ERR")) return "Wrong password.";
            out.println("QUIT");
            return null;
        } catch (IOException e) {
            return "Cannot connect to server (" + e.getMessage() + "). Is the server running?";
        }
    }

    /** Register a new account with the SMTP REGISTER extension. */
    public static String register(String host, String user, String pass) {
        try (Socket s = new Socket(host, SMTP_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine(); // 220 greeting
            out.println("REGISTER " + user + " " + pass);
            String r = in.readLine();
            out.println("QUIT");
            if (r != null && r.startsWith("250")) return null;
            return "Registration failed — username may already exist.";
        } catch (IOException e) {
            return "Cannot connect to server (" + e.getMessage() + "). Is the server running?";
        }
    }

    /** Fetch the whole inbox with POP3: STAT, LIST, RETR for each mail. */
    public static List<Mail> fetchInbox(String host, String user, String pass) throws IOException {
        List<Mail> mails = new ArrayList<>();
        try (Socket s = new Socket(host, POP3_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine();
            out.println("USER " + user);
            in.readLine();
            out.println("PASS " + pass);
            in.readLine();
            out.println("STAT");
            String stat = in.readLine();
            int count = 0;
            if (stat != null && stat.startsWith("+OK")) {
                count = Integer.parseInt(stat.split("\\s+")[1]);
            }
            for (int n = 1; n <= count; n++) {
                out.println("RETR " + n);
                String ok = in.readLine();
                if (ok == null || ok.startsWith("-ERR")) continue;
                String from = "", to = "", subject = "", date = "";
                StringBuilder body = new StringBuilder();
                boolean inBody = false;
                String l;
                while ((l = in.readLine()) != null && !l.equals(".")) {
                    if (!inBody) {
                        if (l.startsWith("From: ")) from = l.substring(6);
                        else if (l.startsWith("To: ")) to = l.substring(4);
                        else if (l.startsWith("Subject: ")) subject = l.substring(9);
                        else if (l.startsWith("Date: ")) date = l.substring(6);
                        else if (l.isEmpty()) inBody = true;
                    } else {
                        body.append(l).append("\n");
                    }
                }
                mails.add(new Mail("msg" + n, from, to, subject, date, body.toString().trim()));
            }
            out.println("QUIT");
        }
        return mails;
    }

    /** Send a mail with SMTP: HELO, MAIL FROM, RCPT TO, DATA, QUIT. */
    public static String sendMail(String host, String from, String to, String subject, String body) {
        try (Socket s = new Socket(host, SMTP_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine(); // 220 greeting
            out.println("HELO localhost");
            in.readLine();
            out.println("MAIL FROM:<" + from + ">");
            in.readLine();
            out.println("RCPT TO:<" + to + ">");
            String rcpt = in.readLine();
            if (rcpt != null && rcpt.startsWith("550")) {
                return "No such user: " + to;
            }
            out.println("DATA");
            in.readLine();
            out.println(subject);          // first DATA line = subject
            for (String line : body.split("\n")) out.println(line);
            out.println(".");              // end of DATA
            String done = in.readLine();
            out.println("QUIT");
            if (done != null && done.startsWith("250")) return null;
            return "Server did not accept the mail.";
        } catch (IOException e) {
            return "Cannot connect to server (" + e.getMessage() + "). Is the server running?";
        }
    }

    /** Fetch the Sent folder with the POP3 extension: SENTSTAT, SENTRETR. */
    public static List<Mail> fetchSent(String host, String user, String pass) throws IOException {
        List<Mail> mails = new ArrayList<>();
        try (Socket s = new Socket(host, POP3_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine();
            out.println("USER " + user);
            in.readLine();
            out.println("PASS " + pass);
            in.readLine();
            out.println("SENTSTAT");
            String stat = in.readLine();
            int count = 0;
            if (stat != null && stat.startsWith("+OK")) {
                count = Integer.parseInt(stat.split("\\s+")[1]);
            }
            for (int n = 1; n <= count; n++) {
                out.println("SENTRETR " + n);
                String ok = in.readLine();
                if (ok == null || ok.startsWith("-ERR")) continue;
                String from = "", to = "", subject = "", date = "";
                StringBuilder body = new StringBuilder();
                boolean inBody = false;
                String l;
                while ((l = in.readLine()) != null && !l.equals(".")) {
                    if (!inBody) {
                        if (l.startsWith("From: ")) from = l.substring(6);
                        else if (l.startsWith("To: ")) to = l.substring(4);
                        else if (l.startsWith("Subject: ")) subject = l.substring(9);
                        else if (l.startsWith("Date: ")) date = l.substring(6);
                        else if (l.isEmpty()) inBody = true;
                    } else {
                        body.append(l).append("\n");
                    }
                }
                mails.add(new Mail("msg" + n, from, to, subject, date, body.toString().trim()));
            }
            out.println("QUIT");
        }
        return mails;
    }

    /** Delete a sent mail with POP3 extension: SENTDELE n, then QUIT. */
    public static String deleteSentMail(String host, String user, String pass, int pop3Number) {
        try (Socket s = new Socket(host, POP3_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine();
            out.println("USER " + user); in.readLine();
            out.println("PASS " + pass); in.readLine();
            out.println("SENTDELE " + pop3Number);
            String r = in.readLine();
            out.println("QUIT");
            if (r != null && r.startsWith("+OK")) return null;
            return "Delete failed.";
        } catch (IOException e) {
            return "Cannot connect to server (" + e.getMessage() + ").";
        }
    }

    /** Delete a mail with POP3: DELE n, then QUIT (applies the deletion). n is 1-based. */
    public static String deleteMail(String host, String user, String pass, int pop3Number) {
        try (Socket s = new Socket(host, POP3_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true)) {
            in.readLine();
            out.println("USER " + user); in.readLine();
            out.println("PASS " + pass); in.readLine();
            out.println("DELE " + pop3Number);
            String r = in.readLine();
            out.println("QUIT");
            if (r != null && r.startsWith("+OK")) return null;
            return "Delete failed.";
        } catch (IOException e) {
            return "Cannot connect to server (" + e.getMessage() + ").";
        }
    }

    // ------------------------------------------------------------------
    // Login screen
    // ------------------------------------------------------------------

    static class LoginFrame extends JFrame {
        LoginFrame() {
            super("MailBox — Login");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setSize(380, 260);
            setLocationRelativeTo(null);

            JTextField hostField = new JTextField("localhost");
            JTextField userField = new JTextField();
            JPasswordField passField = new JPasswordField();
            JLabel msg = new JLabel("Demo users: alice / 1234 , bob / 1234", SwingConstants.CENTER);

            JButton loginBtn = new JButton("Login");
            JButton regBtn = new JButton("Register");

            loginBtn.addActionListener(e -> {
                String host = hostField.getText().trim();
                String user = userField.getText().trim().toLowerCase();
                String pass = new String(passField.getPassword());
                if (user.isEmpty() || pass.isEmpty()) { msg.setText("Enter username and password."); return; }
                String err = checkLogin(host, user, pass);
                if (err == null) {
                    dispose();
                    new InboxFrame(host, user, pass);
                } else {
                    msg.setText(err);
                }
            });
            regBtn.addActionListener(e -> {
                String host = hostField.getText().trim();
                String user = userField.getText().trim().toLowerCase();
                String pass = new String(passField.getPassword());
                if (user.isEmpty() || pass.isEmpty()) { msg.setText("Enter username and password."); return; }
                String err = register(host, user, pass);
                msg.setText(err == null ? "Registered! Now click Login." : err);
            });

            JPanel p = new JPanel(new GridLayout(5, 2, 8, 8));
            p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
            p.add(new JLabel("Server host:")); p.add(hostField);
            p.add(new JLabel("Username:")); p.add(userField);
            p.add(new JLabel("Password:")); p.add(passField);
            p.add(loginBtn); p.add(regBtn);
            p.add(new JLabel("")); p.add(new JLabel(""));
            add(p, BorderLayout.CENTER);
            add(msg, BorderLayout.SOUTH);
            setVisible(true);
        }
    }

    // ------------------------------------------------------------------
    // Inbox screen
    // ------------------------------------------------------------------

    static class InboxFrame extends JFrame {
        private final String host, user, pass;
        private final DefaultListModel<Mail> model = new DefaultListModel<>();
        private final JList<Mail> list = new JList<>(model);
        private final JLabel status = new JLabel(" ");
        private List<Mail> fullInbox = new ArrayList<>();
        private List<Mail> fullSent = new ArrayList<>();
        private String view = "inbox"; // "inbox" or "sent"

        private List<Mail> currentList() {
            return view.equals("sent") ? fullSent : fullInbox;
        }

        void refreshCurrent() {
            if (view.equals("sent")) loadSent(); else loadInbox();
        }

        InboxFrame(String host, String user, String pass) {
            super("MailBox — Inbox of " + user);
            this.host = host; this.user = user; this.pass = pass;
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setSize(680, 480);
            setLocationRelativeTo(null);

            JTextField searchField = new JTextField(18);
            JButton searchBtn = new JButton("Search");
            JButton refreshBtn = new JButton("Refresh");
            JButton composeBtn = new JButton("Compose");
            JButton deleteBtn = new JButton("Delete");
            JButton logoutBtn = new JButton("Logout");
            JButton inboxBtn = new JButton("Inbox");
            JButton sentBtn = new JButton("Sent");

            searchBtn.addActionListener(e -> showMails(filter(searchField.getText().trim())));
            searchField.addActionListener(e -> showMails(filter(searchField.getText().trim())));
            refreshBtn.addActionListener(e -> { searchField.setText(""); refreshCurrent(); });
            composeBtn.addActionListener(e -> new ComposeFrame(this));
            deleteBtn.addActionListener(e -> deleteSelected());
            inboxBtn.addActionListener(e -> { view = "inbox"; searchField.setText(""); loadInbox(); });
            sentBtn.addActionListener(e -> { view = "sent"; searchField.setText(""); loadSent(); });
            logoutBtn.addActionListener(e -> { dispose(); new LoginFrame(); });

            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2 && list.getSelectedValue() != null) {
                        new ReadFrame(list.getSelectedValue());
                    }
                }
            });

            JPanel top = new JPanel(new BorderLayout());
            JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
            row1.add(new JLabel("Logged in as: " + user));
            row1.add(logoutBtn);
            JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
            row2.add(new JLabel("Search:")); row2.add(searchField); row2.add(searchBtn);
            row2.add(refreshBtn); row2.add(deleteBtn);
            JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT));
            row3.add(composeBtn);
            row3.add(inboxBtn);
            row3.add(sentBtn);
            row3.add(new JLabel("Double-click a mail to read it."));
            JPanel rows = new JPanel(new GridLayout(3, 1));
            rows.add(row1); rows.add(row2); rows.add(row3);
            top.add(rows, BorderLayout.CENTER);

            add(top, BorderLayout.NORTH);
            add(new JScrollPane(list), BorderLayout.CENTER);
            add(status, BorderLayout.SOUTH);
            setVisible(true);
            loadInbox();
        }

        private List<Mail> filter(String key) {
            if (key.isEmpty()) return currentList();
            String k = key.toLowerCase();
            List<Mail> out = new ArrayList<>();
            for (Mail m : currentList()) {
                if (m.from.toLowerCase().contains(k) || m.to.toLowerCase().contains(k)
                        || m.subject.toLowerCase().contains(k)
                        || m.body.toLowerCase().contains(k)) out.add(m);
            }
            return out;
        }

        private void showMails(List<Mail> mails) {
            model.clear();
            for (Mail m : mails) model.addElement(m);
            status.setText((view.equals("sent") ? "Sent: " : "Inbox: ") + mails.size() + " mail(s) shown.");
        }

        void loadInbox() {
            new Thread(() -> {
                try {
                    fullInbox = fetchInbox(host, user, pass);
                    SwingUtilities.invokeLater(() -> showMails(fullInbox));
                } catch (IOException e) {
                    SwingUtilities.invokeLater(() -> status.setText("Error loading inbox: " + e.getMessage()));
                }
            }).start();
        }

        void loadSent() {
            new Thread(() -> {
                try {
                    fullSent = fetchSent(host, user, pass);
                    SwingUtilities.invokeLater(() -> showMails(fullSent));
                } catch (IOException e) {
                    SwingUtilities.invokeLater(() -> status.setText("Error loading sent: " + e.getMessage()));
                }
            }).start();
        }

        private void deleteSelected() {
            Mail selected = list.getSelectedValue();
            if (selected == null) { status.setText("Select a mail to delete."); return; }
            String err;
            if (view.equals("sent")) {
                int pop3Number = fullSent.indexOf(selected) + 1; // 1-based, SENTLIST order
                err = deleteSentMail(host, user, pass, pop3Number);
            } else {
                int pop3Number = fullInbox.indexOf(selected) + 1; // 1-based, LIST order
                err = deleteMail(host, user, pass, pop3Number);
            }
            status.setText(err == null ? "Mail deleted." : err);
            if (err == null) refreshCurrent();
        }
    }

    // ------------------------------------------------------------------
    // Compose window
    // ------------------------------------------------------------------

    static class ComposeFrame extends JFrame {
        ComposeFrame(InboxFrame parent) {
            super("MailBox — Compose");
            setSize(500, 380);
            setLocationRelativeTo(null);
            JTextField toField = new JTextField();
            JTextField subjField = new JTextField();
            JTextArea bodyArea = new JTextArea();
            JLabel msg = new JLabel(" ");
            JButton sendBtn = new JButton("Send");
            JButton backBtn = new JButton("Back");
            backBtn.addActionListener(e -> dispose());
            sendBtn.addActionListener(e -> {
                String to = toField.getText().trim().toLowerCase();
                String err = sendMail(parent.host, parent.user, to,
                        subjField.getText().trim(), bodyArea.getText());
                if (err == null) {
                    msg.setText("Mail sent!");
                    parent.refreshCurrent();
                    dispose();
                } else {
                    msg.setText(err);
                }
            });
            JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
            p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            p.add(new JLabel("To:")); p.add(toField);
            p.add(new JLabel("Subject:")); p.add(subjField);
            add(p, BorderLayout.NORTH);
            add(new JScrollPane(bodyArea), BorderLayout.CENTER);
            JPanel bottom = new JPanel(new BorderLayout());
            bottom.add(backBtn, BorderLayout.WEST);
            bottom.add(sendBtn, BorderLayout.EAST);
            bottom.add(msg, BorderLayout.CENTER);
            add(bottom, BorderLayout.SOUTH);
            setVisible(true);
        }
    }

    // ------------------------------------------------------------------
    // Read-mail window
    // ------------------------------------------------------------------

    static class ReadFrame extends JFrame {
        ReadFrame(Mail m) {
            super("MailBox — " + m.subject);
            setSize(500, 380);
            setLocationRelativeTo(null);
            JTextArea area = new JTextArea();
            area.setEditable(false);
            area.setText("From: " + m.from + "\nTo: " + m.to + "\nSubject: " + m.subject
                    + "\nDate: " + m.date + "\n\n" + m.body);
            add(new JScrollPane(area), BorderLayout.CENTER);
            JButton backBtn = new JButton("Back");
            backBtn.addActionListener(e -> dispose());
            JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
            bottom.add(backBtn);
            add(bottom, BorderLayout.SOUTH);
            setVisible(true);
        }
    }
}
