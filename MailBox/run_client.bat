@echo off
REM Start the MailBox GUI client (run the server first, in another window).
cd /d "%~dp0"
if not exist out call compile.bat
java -cp out mailbox.MailClient
