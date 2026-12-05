#!/bin/bash
# Compile all MailBox sources into the out/ folder.
cd "$(dirname "$0")"
mkdir -p out
javac -encoding UTF-8 -d out src/mailbox/*.java
echo "Compiled OK. Run the server with: ./run_server.sh"
