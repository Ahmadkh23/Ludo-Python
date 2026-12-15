#!/usr/bin/env sh
# Re-creates the system-report screenshots in test-results/ui from real gameplay.
# Needs a graphical desktop (two dialogs open and close by themselves). Run sh build.sh first.
set -e
cd "$(dirname "$0")"
SEP=":"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
java -cp "build/classes${SEP}build/test-classes${SEP}lib/sqlite-jdbc-3.55.0.0.jar" com.eduludo.Model.ReportScreenshots test-results/ui
