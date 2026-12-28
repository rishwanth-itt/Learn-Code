package com.teaworks.ui;

import com.teaworks.model.User;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.model.WeighmentRequest;
import com.teaworks.model.WeighmentSummary;
import com.teaworks.service.WeighmentCorrectionService;
import com.teaworks.service.WeighmentService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
public class SupervisorWeighmentMenu {

    private static final String DATE_PROMPT = "Work date (yyyy-MM-dd, blank for today): ";

    private final WeighmentService weighmentService;
    private final WeighmentCorrectionService correctionService;

    public SupervisorWeighmentMenu(
            WeighmentService weighmentService,
            WeighmentCorrectionService correctionService
    ) {
        this.weighmentService = weighmentService;
        this.correctionService = correctionService;
    }

    public void enterWeighment(User supervisor, ConsoleReader reader) {
        try {
            LocalDate workDate = reader.readDateOrToday(DATE_PROMPT);
            int roundNo = reader.readInt("Round number: ");
            String fieldCode = reader.readLine("Field code (e.g. F12): ");
            String pluckerCode = reader.readLine("Plucker ID (e.g. P1004): ");
            BigDecimal grossKg = new BigDecimal(reader.readLine("Gross weight (kg): "));
            BigDecimal rejectedKg = new BigDecimal(reader.readLine("Rejected leaf (kg, 0 if none): "));
            String rejectionReason = rejectedKg.compareTo(BigDecimal.ZERO) > 0
                    ? reader.readLine("Rejection reason: ")
                    : "";

            WeighmentSummary summary = weighmentService.recordWeighment(new WeighmentRequest(
                    workDate, roundNo, fieldCode, pluckerCode, grossKg, rejectedKg, rejectionReason, supervisor.getId()
            ));
            printSummary(summary);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    public void correctSameDayWeighment(User supervisor, ConsoleReader reader) {
        try {
            WeighmentCorrectionRequest request = promptCorrection(supervisor.getId(), reader);
            Weighment updated = correctionService.correctSameDayBySupervisor(request);
            System.out.println("Updated weighment #" + updated.id() + " -> Net weight: " + updated.netKg() + " kg");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    public WeighmentCorrectionRequest promptCorrection(long userId, ConsoleReader reader) {
        LocalDate date = reader.readDateOrToday(DATE_PROMPT);
        String pluckerCode = reader.readLine("Plucker ID: ");
        printWeighmentList(weighmentService.listPluckerWeighments(pluckerCode, date));
        long id = reader.readInt("Weighment ID to correct: ");
        return promptCorrectionDetails(id, userId, reader);
    }

    public WeighmentCorrectionRequest promptCorrectionDetails(long weighmentId, long userId, ConsoleReader reader) {
        BigDecimal newGross = new BigDecimal(reader.readLine("New gross weight (kg): "));
        BigDecimal newRejected = new BigDecimal(reader.readLine("New rejected leaf (kg): "));
        String rejectionReason = newRejected.compareTo(BigDecimal.ZERO) > 0
                ? reader.readLine("Rejection reason: ")
                : "";
        String correctionReason = reader.readLine("Reason for correction: ");
        return new WeighmentCorrectionRequest(
                weighmentId, newGross, newRejected, rejectionReason, correctionReason, userId
        );
    }

    private void printSummary(WeighmentSummary s) {
        System.out.println("  Tare (basket) : " + s.tareKg() + " kg");
        System.out.println("  Leaf weight   : " + s.leafKg() + " kg");
        System.out.println("  Wet-leaf (" + s.wetLeafPct() + "%): " + s.wetLeafKg() + " kg");
        System.out.println("  Rejected leaf : " + s.rejectedKg() + " kg");
        System.out.println("  NET WEIGHT    : " + s.netKg() + " kg");
        System.out.println("Saved (#" + s.weighmentId() + "). " + s.pluckerCode()
                + " total today: " + s.dailyTotalKg() + " kg (target " + s.dailyTargetKg() + " kg)");
    }

    private void printWeighmentList(List<Weighment> list) {
        System.out.printf("%-6s %-7s %-8s %-8s %-8s %-8s%n",
                "ID", "Round", "Gross", "Wet", "Rejected", "Net");
        for (Weighment w : list) {
            System.out.printf("%-6d %-7d %-8s %-8s %-8s %-8s%n",
                    w.id(), w.roundNo(), w.grossKg(), w.wetLeafKg(), w.rejectedKg(), w.netKg());
        }
    }
}
