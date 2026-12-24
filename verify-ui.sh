#!/usr/bin/env sh
# Offscreen Swing interaction checks (Iteration 1 and 2). Run build.sh first. Screens go to test-results/ui.
set -e
cd "$(dirname "$0")"
SEP=":"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
java -Djava.awt.headless=true -cp "build/classes${SEP}build/test-classes${SEP}lib/sqlite-jdbc-3.55.0.0.jar" com.eduludo.Model.Iteration1Check
java -Djava.awt.headless=true -cp "build/classes${SEP}build/test-classes${SEP}lib/sqlite-jdbc-3.55.0.0.jar" com.eduludo.Model.Iteration2Check
