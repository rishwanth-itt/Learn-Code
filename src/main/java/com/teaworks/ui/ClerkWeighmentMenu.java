package com.teaworks.ui;

import com.teaworks.model.User;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.service.WeighmentCorrectionService;
import org.springframework.stereotype.Component;

@Component
public class ClerkWeighmentMenu {

    private final WeighmentCorrectionService correctionService;
    private final SupervisorWeighmentMenu weighmentPrompt;

    public ClerkWeighmentMenu(
            WeighmentCorrectionService correctionService,
            SupervisorWeighmentMenu weighmentPrompt
    ) {
        this.correctionService = correctionService;
        this.weighmentPrompt = weighmentPrompt;
    }

    public void correctClosedDayWeighment(User clerk, ConsoleReader reader) {
        try {
            WeighmentCorrectionRequest request = weighmentPrompt.promptCorrection(clerk.getId(), reader);
            Weighment updated = correctionService.correctClosedDayByClerk(request);
            System.out.println("Closed-day correction saved (#" + updated.id()
                    + ") -> New net weight: " + updated.netKg() + " kg");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }
}
