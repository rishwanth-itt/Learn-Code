package com.teaworks.util;

import com.teaworks.model.WageSlip;
import com.teaworks.model.WageSlipLine;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

@Component
public class WageSlipExporter {

    private static final Path EXPORT_DIR = Path.of("exports");

    public Path exportTxt(LocalDate weekStart, List<WageSlip> slips) {
        ensureExportDir();
        Path file = EXPORT_DIR.resolve("wage_slips_" + weekStart + ".txt");
        StringBuilder sb = new StringBuilder();
        for (WageSlip slip : slips) {
            sb.append(formatSlipText(slip)).append(System.lineSeparator());
        }
        writeString(file, sb.toString());
        return file;
    }

    public Path exportCsv(LocalDate weekStart, List<WageSlip> slips) {
        ensureExportDir();
        Path file = EXPORT_DIR.resolve("wage_slips_" + weekStart + ".csv");
        StringBuilder sb = new StringBuilder(
                "PluckerCode,Name,Group,WeekStart,WeekEnd,DaysPresent,TotalNetKg,NetPayable,AdvanceRecovered,AdvanceBalanceAfter,Status\n"
        );
        for (WageSlip s : slips) {
            sb.append(String.join(",",
                    s.pluckerCode(),
                    escapeCsv(s.pluckerName()),
                    s.groupCode(),
                    s.weekStart().toString(),
                    s.weekEnd().toString(),
                    s.daysPresent().toPlainString(),
                    s.totalNetKg().toPlainString(),
                    s.netPayable().toPlainString(),
                    s.advanceRecovered().toPlainString(),
                    s.advanceBalanceAfter().toPlainString(),
                    s.status().name()
            )).append('\n');
        }
        writeString(file, sb.toString());
        return file;
    }

    public String formatSlipText(WageSlip slip) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("WAGE SLIP - Week %s to %s   Status: %s%n",
                slip.weekStart(), slip.weekEnd(), slip.status()));
        sb.append(String.format("Plucker : %s - %s   Group: %s%n",
                slip.pluckerCode(), slip.pluckerName(), slip.groupCode()));
        sb.append(String.format("Days present: %s   Net leaf: %s kg%n",
                slip.daysPresent(), slip.totalNetKg()));
        sb.append("-------------------------------------------------------------------\n");
        for (WageSlipLine line : slip.lines()) {
            sb.append(String.format("%-14s %-42s %10s%n",
                    line.ruleCode(), line.description(), line.amount()));
        }
        sb.append("-------------------------------------------------------------------\n");
        sb.append(String.format("NET PAYABLE                                               Rs %s%n",
                slip.netPayable()));
        if (slip.advanceInstalmentDue().signum() > 0 || slip.advanceRecovered().signum() > 0) {
            sb.append(String.format("Advance due: Rs %s | Recovered: Rs %s | New balance: Rs %s%n",
                    slip.advanceInstalmentDue(), slip.advanceRecovered(), slip.advanceBalanceAfter()));
        }
        return sb.toString();
    }

    private void ensureExportDir() {
        try {
            Files.createDirectories(EXPORT_DIR);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create exports directory", e);
        }
    }

    private void writeString(Path file, String content) {
        try {
            Files.writeString(file, content);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write wage slip export: " + file, e);
        }
    }

    private String escapeCsv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
