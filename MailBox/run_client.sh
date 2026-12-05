#!/bin/bash
# Start the MailBox GUI client (run the server first, in another terminal).
cd "$(dirname "$0")"
if [ ! -d out ]; then ./compile.sh; fi
java -cp out mailbox.MailClient
