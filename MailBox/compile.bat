@echo off
REM Compile all MailBox sources into the out\ folder.
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out src\mailbox\*.java
echo Compiled OK. Run the server with: run_server.bat
