package com.teaworks.ui;

import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.ReviewRecheckInput;
import com.teaworks.model.User;
import com.teaworks.service.RecheckService;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ManagerRecheckMenu {

    private final RecheckService recheckService;

    public ManagerRecheckMenu(RecheckService recheckService) {
        this.recheckService = recheckService;
    }

    public void show(User manager, ConsoleReader reader) {
        try {
            List<RecheckRequestView> pending = recheckService.listPending();
            if (pending.isEmpty()) {
                System.out.println("No pending re-check requests.");
                return;
            }
            printPending(pending);
            String code = reader.readLine("Request code to review (or blank to go back): ");
            if (code.isBlank()) {
                return;
            }
            boolean approved = reader.readLine("Approve or Reject? (A/R): ").equalsIgnoreCase("A");
            String note = reader.readLine("Review note: ");
            recheckService.reviewRecheck(new ReviewRecheckInput(code, approved, note, manager.getId()));
            System.out.println("Re-check " + code.toUpperCase() + " marked " + (approved ? "APPROVED." : "REJECTED."));
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void printPending(List<RecheckRequestView> pending) {
        System.out.println("\n--- PENDING RE-CHECK REQUESTS ---");
        for (RecheckRequestView r : pending) {
            System.out.printf("%s | %s | %s R%d %s | Gross:%s Tare:%s Wet:%s Rej:%s Net:%s | Reason: %s%n",
                    r.requestCode(), r.pluckerCode(), r.workDate(), r.roundNo(), r.fieldCode(),
                    r.grossKg(), r.tareKg(), r.wetLeafKg(), r.rejectedKg(), r.netKg(), r.reason());
        }
    }
}
