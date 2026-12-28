package com.teaworks.ui;

import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.User;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.service.RecheckService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ClerkRecheckMenu {

    private final RecheckService recheckService;
    private final SupervisorWeighmentMenu weighmentPrompt;

    public ClerkRecheckMenu(RecheckService recheckService, SupervisorWeighmentMenu weighmentPrompt) {
        this.recheckService = recheckService;
        this.weighmentPrompt = weighmentPrompt;
    }

    public void processApprovedRechecks(User clerk, ConsoleReader reader) {
        try {
            List<RecheckRequestView> approved = recheckService.listApproved();
            if (approved.isEmpty()) {
                System.out.println("No approved re-checks awaiting correction.");
                return;
            }
            printApproved(approved);
            String code = reader.readLine("Request code to process (or blank to go back): ");
            if (code.isBlank()) {
                return;
            }
            RecheckRequestView selected = findSelected(approved, code);
            WeighmentCorrectionRequest correction = weighmentPrompt.promptCorrectionDetails(
                    selected.weighmentId(), clerk.getId(), reader
            );
            BigDecimal adjustment = recheckService.completeApprovedRecheck(selected.requestCode(), correction);
            printCompletion(selected.requestCode(), adjustment);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void printApproved(List<RecheckRequestView> approved) {
        System.out.println("\n--- APPROVED RE-CHECKS AWAITING CORRECTION ---");
        for (RecheckRequestView r : approved) {
            System.out.printf("%s | %s | %s | Weighment #%d | Gross:%s Rej:%s Net:%s | Reason: %s%n",
                    r.requestCode(), r.pluckerCode(), r.workDate(), r.weighmentId(),
                    r.grossKg(), r.rejectedKg(), r.netKg(), r.reason());
        }
    }

    private RecheckRequestView findSelected(List<RecheckRequestView> approved, String code) {
        return approved.stream()
                .filter(r -> r.requestCode().equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Approved request not found: " + code));
    }

    private void printCompletion(String requestCode, BigDecimal adjustment) {
        System.out.println("Re-check " + requestCode + " completed.");
        if (adjustment.signum() != 0) {
            System.out.println("Week already finalised -> Adjustment Rs " + adjustment + " queued for next slip.");
        }
    }
}
