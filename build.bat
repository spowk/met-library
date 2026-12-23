@echo off
rem ======================================================================
rem  Met-Library - build script for Windows
rem  Compiles the program, runs all tests, builds the runnable JAR
rem  and creates the Javadoc. Needs JDK 17 or newer on the PATH.
rem ======================================================================
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo ERROR: javac was not found. Install JDK 17 or newer and add it to the PATH.
    pause
    exit /b 1
)

if exist build rmdir /s /q build
mkdir build\classes
mkdir build\test-classes
if not exist dist mkdir dist
if not exist docs mkdir docs

echo [1/5] Compiling the program...
javac --release 17 -encoding UTF-8 -d build\classes -sourcepath src src\metlibrary\MetLibraryApp.java
if errorlevel 1 goto :error

echo [2/5] Compiling the tests...
javac --release 17 -encoding UTF-8 -cp "build\classes;lib\*" -d build\test-classes -sourcepath test test\metlibrary\TestRunner.java
if errorlevel 1 goto :error

echo [3/5] Running the tests (results also saved to docs\test-results.txt)...
java -cp "build\classes;build\test-classes;lib\*" metlibrary.TestRunner > docs\test-results.txt
set TESTS=%errorlevel%
type docs\test-results.txt
if not "%TESTS%"=="0" goto :error

echo [4/5] Building dist\MetLibrary.jar...
jar --create --file dist\MetLibrary.jar --main-class metlibrary.MetLibraryApp -C build\classes .
if errorlevel 1 goto :error

echo [5/5] Creating the Javadoc in docs\javadoc...
javadoc -quiet -encoding UTF-8 -Xdoclint:none -d docs\javadoc -sourcepath src -subpackages metlibrary
if errorlevel 1 goto :error

echo.
echo BUILD SUCCESSFUL. Start the program with run.bat or by double-clicking dist\MetLibrary.jar
pause
exit /b 0

:error
echo.
echo BUILD FAILED. See the messages above.
pause
exit /b 1
