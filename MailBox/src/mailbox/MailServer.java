package mailbox;

/**
 * MailBox server — starts both servers in one process:
 *   SMTP (sending) on port 2525
 *   POP3 (receiving) on port 1110
 *
 * Run:  java -cp out mailbox.MailServer
 * Stop: Ctrl+C
 *
 * Demo users are created on first run: alice / 1234 and bob / 1234.
 * All mail is stored under data/mailbox/<username>/inbox/
 */
public class MailServer {
    public static void main(String[] args) throws Exception {
        UserStore.init();
        UserStore.seedDemoUsers();
        System.out.println("==============================================");
        System.out.println("  MailBox Server starting...");
        System.out.println("  SMTP (send) : port " + SmtpServer.SMTP_PORT);
        System.out.println("  POP3 (read) : port " + Pop3Server.POP3_PORT);
        System.out.println("  Demo users  : alice / 1234 , bob / 1234");
        System.out.println("  Mail stored : data/mailbox/<user>/inbox/");
        System.out.println("  Press Ctrl+C to stop.");
        System.out.println("==============================================");

        new SmtpServer().start();
        new Pop3Server().start();
    }
}
