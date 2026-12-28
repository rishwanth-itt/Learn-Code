package com.teaworks.ui;

import com.teaworks.model.DueField;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DueFieldPrinter {

    public void print(List<DueField> dueFields) {
        if (dueFields.isEmpty()) {
            System.out.println("No fields are due or overdue on this date.");
            return;
        }
        System.out.printf("%-8s %-8s %-8s %-18s%n", "Field", "Yield", "Area", "Status");
        for (DueField df : dueFields) {
            String status = df.isOverdue()
                    ? "OVERDUE (" + df.overdueDays() + " days)"
                    : "DUE TODAY";
            System.out.printf("%-8s %-8s %-8s %-18s%n",
                    df.field().fieldCode(), df.field().yieldCategory(), df.field().areaHectares(), status);
        }
    }
}
