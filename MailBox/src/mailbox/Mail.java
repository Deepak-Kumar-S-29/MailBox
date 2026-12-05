package mailbox;

/** One email message. Stored on disk as a plain text file (see MailStore). */
public class Mail {
    public final String id;        // file name, e.g. 20261124103000_1.txt
    public final String from;
    public final String to;
    public final String subject;
    public final String date;
    public final String body;

    public Mail(String id, String from, String to, String subject, String date, String body) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.subject = subject;
        this.date = date;
        this.body = body;
    }

    /** One line for the mail list, e.g. "alice -> bob — Hello (24 Nov 2026)". */
    @Override
    public String toString() {
        return from + " -> " + to + " — " + subject + "  (" + date + ")";
    }
}
