#!/usr/bin/env bash
set -euo pipefail

echo "=== Compiling chennai-ride-core with javac --release 17 ==="
rm -rf chennai-ride-core/out
mkdir -p chennai-ride-core/out

find chennai-ride-core/src -name "*.java" > sources.txt
javac --release 17 -encoding UTF-8 -d chennai-ride-core/out @sources.txt
rm -f sources.txt
echo "Core compilation SUCCEEDED."

echo ""
echo "=== Running ChennaiRideApp (Simulated Day) ==="
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp chennai-ride-core/out com.ridehailing.app.ChennaiRideApp

echo ""
echo "=== Running SelfCheck (Automated Suite) ==="
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp chennai-ride-core/out com.ridehailing.check.SelfCheck

echo ""
echo "=== Building chennai-ride-api (Spring Boot) ==="
(cd chennai-ride-api && ./mvnw test)
echo "Build and verification complete."
