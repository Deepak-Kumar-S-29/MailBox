package mailbox;

import java.util.List;

/**
 * Headless end-to-end test (no GUI) — run it while the server is running:
 *   java -cp out mailbox.MailTestClient
 *
 * Tests: login, send alice -> bob (SMTP), bob reads it (POP3),
 * send to an unknown user (must fail), delete the test mail.
 * Prints PASS / FAIL for each step and exits 0 only if all pass.
 */
public class MailTestClient {
    private static int passed = 0, failed = 0;

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + name);
        if (ok) passed++; else failed++;
    }

    public static void main(String[] args) throws Exception {
        String host = "localhost";
        System.out.println("MailBox end-to-end test against " + host);

        // 1. Login works for the seeded demo users
        check("alice login (POP3 USER/PASS)", MailClient.checkLogin(host, "alice", "1234") == null);
        check("bob login (POP3 USER/PASS)", MailClient.checkLogin(host, "bob", "1234") == null);
        check("wrong password is rejected", MailClient.checkLogin(host, "alice", "wrong") != null);

        // 2. Register a fresh user, then log in as them
        String fresh = "testuser" + (System.currentTimeMillis() % 10000);
        check("register new user " + fresh, MailClient.register(host, fresh, "1234") == null);
        check("new user can login", MailClient.checkLogin(host, fresh, "1234") == null);

        // 3. alice sends a mail to bob via SMTP
        String subject = "Hello Bob " + System.currentTimeMillis();
        String body = "This is a test mail from alice to bob.";
        check("alice -> bob send (SMTP)", MailClient.sendMail(host, "alice", "bob", subject, body) == null);

        // 4. bob receives and reads the exact mail via POP3
        List<Mail> inbox = MailClient.fetchInbox(host, "bob", "1234");
        Mail found = null;
        for (Mail m : inbox) if (m.subject.equals(subject)) found = m;
        check("bob inbox contains the mail (POP3)", found != null);
        check("mail body is intact", found != null && found.body.contains("test mail from alice"));
        check("mail sender is alice", found != null && found.from.equals("alice"));

        // 4b. alice's Sent folder holds a copy of the mail she sent
        List<Mail> sent = MailClient.fetchSent(host, "alice", "1234");
        Mail sentFound = null;
        for (Mail m : sent) if (m.subject.equals(subject)) sentFound = m;
        check("alice Sent contains the mail (SENTRETR)", sentFound != null);
        check("sent mail shows recipient bob", sentFound != null && sentFound.to.equals("bob"));

        // 5. Sending to an unknown user must fail cleanly
        String err = MailClient.sendMail(host, "alice", "nosuchuser999", "Hi", "test");
        check("send to unknown user fails", err != null && err.contains("No such user"));
        System.out.println("       (server replied: " + err + ")");

        // 6. Delete the test mail, confirm it is gone
        if (found != null) {
            int num = inbox.indexOf(found) + 1; // POP3 numbers are 1-based, LIST order
            check("delete test mail (POP3 DELE)", MailClient.deleteMail(host, "bob", "1234", num) == null);
            List<Mail> after = MailClient.fetchInbox(host, "bob", "1234");
            boolean gone = true;
            for (Mail m : after) if (m.subject.equals(subject)) gone = false;
            check("mail is gone after delete", gone);
        }

        System.out.println("--------------------------------");
        System.out.println("PASSED: " + passed + "  FAILED: " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
