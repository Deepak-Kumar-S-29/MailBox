#!/bin/bash
# Start the MailBox server (SMTP on 2525, POP3 on 1110).
cd "$(dirname "$0")"
if [ ! -d out ]; then ./compile.sh; fi
java -cp out mailbox.MailServer
