@echo off
REM Start the MailBox server (SMTP on 2525, POP3 on 1110).
cd /d "%~dp0"
if not exist out call compile.bat
java -cp out mailbox.MailServer
