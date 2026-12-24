package com.eduludo.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Prints the line coverage and the branch coverage (white-box: every decision taken both ways) measured by JaCoCo,
 * per package and per layer, from the CSV report the build creates.
 * The same text is saved next to the HTML report ({@code build/coverage/summary.txt}).
 *
 * <pre>java -cp build/test-classes com.eduludo.tools.CoverageSummary build/coverage/coverage.csv</pre>
 */
public final class CoverageSummary {

    private CoverageSummary() {
    }

    public static void main(String[] args) throws IOException {
        Path csv = Path.of(args[0]);
        List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
        Map<String, long[]> packages = new TreeMap<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] f = line.split(",");
            // GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,...
            long[] counts = packages.computeIfAbsent(f[1], k -> new long[4]);
            counts[0] += Long.parseLong(f[7]);
            counts[1] += Long.parseLong(f[8]);
            counts[2] += Long.parseLong(f[5]);
            counts[3] += Long.parseLong(f[6]);
        }
        StringBuilder out = new StringBuilder("Line and branch coverage (JaCoCo): unit tests + Swing interaction checks\n");
        long[] all = new long[4];
        long[] logic = new long[4];
        for (Map.Entry<String, long[]> e : packages.entrySet()) {
            long[] c = e.getValue();
            out.append(row(e.getKey(), c));
            add(all, c);
            if (!e.getKey().endsWith(".View") && !e.getKey().endsWith(".Controller") && !e.getKey().equals("com.eduludo")) {
                add(logic, c);
            }
        }
        out.append(row("Model, services, persistence, security", logic));
        out.append(row("TOTAL (all code)", all));
        System.out.print(out);
        Files.writeString(csv.resolveSibling("summary.txt"), out.toString(), StandardCharsets.UTF_8);
    }

    private static String row(String name, long[] c) {
        return String.format(Locale.ROOT, "  %-32s %6.1f%%  (%d of %d lines)   branches %6.1f%%  (%d of %d)%n", name,
                pct(c[0], c[1]), c[1], c[0] + c[1], pct(c[2], c[3]), c[3], c[2] + c[3]);
    }

    private static void add(long[] into, long[] c) {
        for (int i = 0; i < into.length; i++) {
            into[i] += c[i];
        }
    }

    private static double pct(long missed, long covered) {
        return missed + covered == 0 ? 100 : 100.0 * covered / (missed + covered);
    }
}
