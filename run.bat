@echo off
rem Starts Met-Library. The data files are kept in the "data" folder next to this script.
cd /d "%~dp0"
java -jar dist\MetLibrary.jar
if errorlevel 1 pause
