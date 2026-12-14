@echo off
setlocal enabledelayedexpansion

echo === Compiling chennai-ride-core with javac --release 17 ===
if exist chennai-ride-core\out rmdir /s /q chennai-ride-core\out
mkdir chennai-ride-core\out

dir /s /b chennai-ride-core\src\*.java > sources.txt
javac --release 17 -encoding UTF-8 -d chennai-ride-core\out @sources.txt
if errorlevel 1 (
    del sources.txt
    echo Core compilation FAILED.
    exit /b 1
)
del sources.txt
echo Core compilation SUCCEEDED.

echo.
echo === Running ChennaiRideApp (Simulated Day) ===
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp chennai-ride-core\out com.ridehailing.app.ChennaiRideApp
if errorlevel 1 exit /b 1

echo.
echo === Running SelfCheck (Automated Suite) ===
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp chennai-ride-core\out com.ridehailing.check.SelfCheck
if errorlevel 1 exit /b 1

echo.
echo === Building chennai-ride-api (Spring Boot) ===
pushd chennai-ride-api
call mvnw.cmd test
if errorlevel 1 (
    popd
    exit /b 1
)
popd
echo Build and verification complete.
