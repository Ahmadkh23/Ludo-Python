#!/usr/bin/env sh
# =============================================================================
#  EduLudo build (macOS / Linux / Git Bash). Needs only a JDK 17 or newer.
#  The test tools (JUnit 5, JaCoCo) and the SQLite driver are in the lib folder.
#    ./build.sh        compile, run all JUnit 5 tests and the Swing checks with
#                      coverage, create dist/EduLudo.jar
# =============================================================================
set -e
cd "$(dirname "$0")"

command -v javac >/dev/null 2>&1 || { echo "[ERROR] javac not found. Install a JDK 17+."; exit 1; }
JUNIT=lib/junit-platform-console-standalone-1.11.4.jar
JACOCO_AGENT=lib/org.jacoco.agent-0.8.12-runtime.jar
JACOCO_CLI=lib/org.jacoco.cli-0.8.12-nodeps.jar
SQLITE=lib/sqlite-jdbc-3.55.0.0.jar
for f in "$JUNIT" "$JACOCO_AGENT" "$JACOCO_CLI" "$SQLITE"; do
    [ -f "$f" ] || { echo "[ERROR] Missing $f"; exit 1; }
done

echo "=== Cleaning"
# dist/EduLudo.jar is NOT deleted here: it is replaced only at the end, after every test and check has passed
rm -rf build
mkdir -p build/classes build/test-classes build/coverage dist

SEP=":"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac

echo "=== Compiling application"
find src/main/java -name "*.java" | sed 's/.*/"&"/' > build/main-sources.txt
javac --release 17 -encoding UTF-8 -Xlint:all -cp "$SQLITE" -d build/classes @build/main-sources.txt
cp -R src/main/resources/. build/classes/

echo "=== Compiling tests"
find src/test/java -name "*.java" | sed 's/.*/"&"/' > build/test-sources.txt
javac --release 17 -encoding UTF-8 -Xlint:all -cp "build/classes${SEP}${JUNIT}${SEP}${SQLITE}" -d build/test-classes @build/test-sources.txt

echo "=== Running JUnit 5 tests (with JaCoCo coverage)"
java -Djava.awt.headless=true -javaagent:"$JACOCO_AGENT"=destfile=build/coverage/jacoco.exec -jar "$JUNIT" execute \
    --class-path "build/classes${SEP}build/test-classes${SEP}${SQLITE}" --scan-class-path --disable-banner --details=tree \
    --reports-dir=build/test-reports

echo "=== Running Swing interaction checks"
for check in Iteration1Check Iteration2Check; do
    java -Djava.awt.headless=true -Deduludo.ui.out=build/ui \
        -javaagent:"$JACOCO_AGENT"=destfile=build/coverage/jacoco.exec,append=true \
        -cp "build/classes${SEP}build/test-classes${SEP}${SQLITE}" "com.eduludo.Model.$check"
done
# The dialog checks open real windows (they close themselves); without a display they report that they were skipped.
java -javaagent:"$JACOCO_AGENT"=destfile=build/coverage/jacoco.exec,append=true     -cp "build/classes${SEP}build/test-classes${SEP}${SQLITE}" com.eduludo.DialogDisplayCheck
java -Deduludo.ui.out=build/ui -javaagent:"$JACOCO_AGENT"=destfile=build/coverage/jacoco.exec,append=true \
    -cp "build/classes${SEP}build/test-classes${SEP}${SQLITE}" com.eduludo.View.BonusCheck
java -javaagent:"$JACOCO_AGENT"=destfile=build/coverage/jacoco.exec,append=true \
    -cp "build/classes${SEP}build/test-classes${SEP}${SQLITE}" com.eduludo.Controller.BonusPlayCheck build/ui dark

echo "=== Coverage report (build/coverage/index.html)"
java -jar "$JACOCO_CLI" report build/coverage/jacoco.exec --classfiles build/classes --sourcefiles src/main/java \
    --html build/coverage --csv build/coverage/coverage.csv --name EduLudo --quiet
java -cp build/test-classes com.eduludo.tools.CoverageSummary build/coverage/coverage.csv

echo "=== Creating dist/EduLudo.jar (the game and the SQLite driver in one file)"
mkdir -p build/jar-content
cp -R build/classes/. build/jar-content/
(cd build/jar-content && jar xf "../../$SQLITE" && rm -f META-INF/MANIFEST.MF)
# keep the SQLite native code for Windows, macOS and Linux (x86-64 / ARM64, 32-bit Windows); the rest only adds size
(cd build/jar-content/org/sqlite/native && rm -rf FreeBSD Linux-Musl Linux/ppc64 Linux/x86 Linux/arm Linux/armv6 Linux/armv7 Linux/riscv64 Windows/armv7)
jar --create --file build/EduLudo.jar --main-class com.eduludo.App -C build/jar-content .
mv -f build/EduLudo.jar dist/EduLudo.jar
echo "Done: dist/EduLudo.jar  (run with: java -jar dist/EduLudo.jar)"
