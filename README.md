# MailBox — Email Client-Server System Using SMTP/POP3 Sockets in Java

A LAN-based email system built with Java socket programming. No internet
needed. Registered users can send, receive, store, search and delete emails
using SMTP for sending and POP3 for receiving — the same two protocols real
email uses, simplified for a college project.

**Java only, standard library only. No external jars. No Python.**

## Architecture

```
                +------------------+
                |  MailBox Server  |   (one process, two threads)
                |                  |
  Client A ---- |  SMTP  port 2525 | --+  (sending)
  (Swing GUI)   |  POP3  port 1110 |   |  (receiving)
                +------------------+  |
                       |                v
                       |        data/mailbox/<user>/inbox/*.txt
                       |        data/users.txt  (username:password)
                       v
                MailStore + UserStore (files on the server only)
```

- **Server** — `MailServer` starts two servers: `SmtpServer` (port 2525)
  and `Pop3Server` (port 1110). Each client connection gets its own
  thread (`ServerSocket.accept()` in a loop, `new Handler(socket).start()`).
- **Client** — `MailClient` (Swing GUI) talks to the server **only through
  sockets**. It never reads the server's files.
- **Storage** — one folder per user: `data/mailbox/<username>/inbox/`,
  one text file per mail. Accounts live in `data/users.txt`. Every mail
  you send is also saved in your own Sent folder:
  `data/mailbox/<username>/sent/` — open it with the **Sent** button
  in the client.

## Ports — why 2525 and 1110?

Real SMTP uses port 25 and real POP3 uses port 110, but those ports are
below 1024 and need administrator/root rights. This project uses the
standard unprivileged mirrors **2525 (SMTP)** and **1110 (POP3)** so it
runs on any student laptop without admin rights. The protocol is the
same, only the port numbers differ.

## Protocols implemented

**SMTP (sending)** — `HELO`, `MAIL FROM:<user>`, `RCPT TO:<user>`,
`DATA` (first line = Subject, ends with a line containing only `.`),
`RSET`, `NOOP`, `QUIT`. Mail to an unknown user is rejected with
`550 No such user`. Plus one MailBox extension: `REGISTER <user> <pass>`
creates an account (real SMTP has no registration command).

**POP3 (receiving)** — `USER`, `PASS`, `STAT`, `LIST`, `RETR <n>`,
`DELE <n>`, `RSET`, `QUIT` (deletions are applied on QUIT).

**Sent folder (MailBox extension)** — when SMTP delivers a mail it also
saves a copy in the sender's Sent folder. The client reads it with the
POP3 extension commands `SENTSTAT`, `SENTLIST`, `SENTRETR <n>`,
`SENTDELE <n>`. Only mails sent *after* this version was installed
appear in Sent — older sent mails were never saved there.

## File layout

```
MailBox/
├── README.md
├── compile.sh / run_server.sh / run_client.sh        (Linux / Mac)
├── compile.bat / run_server.bat / run_client.bat      (Windows)
└── src/mailbox/
    ├── MailServer.java     — starts SMTP + POP3 servers
    ├── SmtpServer.java     — SMTP server (port 2525), thread per client
    ├── Pop3Server.java     — POP3 server (port 1110), thread per client
    ├── MailStore.java      — saves / lists / reads / deletes / searches mail
    ├── UserStore.java      — register, login, accounts in data/users.txt
    ├── Mail.java           — one email message
    ├── MailClient.java     — Swing GUI (login, inbox, compose, read mail)
    └── MailTestClient.java — headless end-to-end test (no GUI)
```

## Requirements

- Java 17 or newer (JDK, not just JRE) — check with `java -version`
- No other software needed

## How to run

**1. Compile** (once)

```
Linux/Mac:  ./compile.sh
Windows:    compile.bat
```

**2. Start the server** (in the first terminal/window — keep it running)

```
Linux/Mac:  ./run_server.sh
Windows:    run_server.bat
```

You should see:

```
MailBox Server starting...
SMTP (send) : port 2525
POP3 (read) : port 1110
Demo users  : alice / 1234 , bob / 1234
```

**3. Start the client** (in a second terminal/window — start it twice for the demo)

```
Linux/Mac:  ./run_client.sh
Windows:    run_client.bat
```

**4. Headless test** (optional, proves everything works without the GUI)

```
java -cp out mailbox.MailTestClient
```


**If two computers are on the same Wi-Fi (LAN):** start the server on
one computer, and in the client on the other computer type that
computer's IP address in the "Server host" box instead of `localhost`.

