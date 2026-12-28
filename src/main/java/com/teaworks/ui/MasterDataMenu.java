package com.teaworks.ui;

import com.teaworks.model.AdvanceRequest;
import com.teaworks.model.Field;
import com.teaworks.model.NewFieldRequest;
import com.teaworks.model.RateCard;
import com.teaworks.model.RateCardRequest;
import com.teaworks.model.SeasonType;
import com.teaworks.model.YieldCategory;
import com.teaworks.service.MasterDataService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@Component
public class MasterDataMenu {

    private final MasterDataService masterDataService;
    private final MasterDataExtraMenu extraMenu;

    public MasterDataMenu(MasterDataService masterDataService, MasterDataExtraMenu extraMenu) {
        this.masterDataService = masterDataService;
        this.extraMenu = extraMenu;
    }

    public void show(ConsoleReader reader) {
        System.out.println("\n--- MASTER DATA ---");
        System.out.println("1. List fields");
        System.out.println("2. Add field");
        System.out.println("3. View rate cards");
        System.out.println("4. Add new rate card");
        System.out.println("5. Give advance to plucker");
        System.out.println("6. Pluckers (List / Add)");
        System.out.println("7. Seasons (List / Add)");
        System.out.println("8. Baskets (List / Add)");
        System.out.println("9. System Settings");
        System.out.println("10. Back");
        int choice = reader.readInt("Enter choice: ");
        handleChoice(choice, reader);
    }

    public void manageWageRuleOrder(ConsoleReader reader) {
        System.out.println("Current rule order: " + masterDataService.getWageRuleOrder());
        String input = reader.readLine("Enter comma-separated order (MINIMUM_WAGE must be last), or blank to cancel: ");
        if (input.isBlank()) {
            return;
        }
        try {
            List<String> rules = Arrays.stream(input.split(","))
                    .map(String::trim)
                    .map(String::toUpperCase)
                    .toList();
            masterDataService.updateWageRuleOrder(rules);
            System.out.println("Rule order updated.");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void handleChoice(int choice, ConsoleReader reader) {
        try {
            switch (choice) {
                case 1 -> printFields(masterDataService.listFields());
                case 2 -> addField(reader);
                case 3 -> viewRates(reader);
                case 4 -> addRate(reader);
                case 5 -> giveAdvance(reader);
                case 6 -> extraMenu.managePluckers(reader);
                case 7 -> extraMenu.manageSeasons(reader);
                case 8 -> extraMenu.manageBaskets(reader);
                case 9 -> extraMenu.manageSettings(reader);
                case 10 -> { }
                default -> System.out.println("Invalid choice.");
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void printFields(List<Field> fields) {
        System.out.printf("%-8s %-10s %-8s %-8s %-6s %-12s%n",
                "Code", "Division", "Area(ha)", "Yield", "Cycle", "Last Plucked");
        for (Field f : fields) {
            System.out.printf("%-8s %-10s %-8s %-8s %-6d %-12s%n",
                    f.fieldCode(), f.division(), f.areaHectares(), f.yieldCategory(),
                    f.pluckingCycleDays(), f.lastPluckedDate());
        }
    }

    private void addField(ConsoleReader reader) {
        String code = reader.readLine("Field code (e.g. F14): ");
        String division = reader.readLine("Division: ");
        BigDecimal area = new BigDecimal(reader.readLine("Area (hectares): "));
        YieldCategory yield = YieldCategory.valueOf(reader.readLine("Yield (HIGH/MEDIUM/LOW): ").toUpperCase());
        int cycle = reader.readInt("Plucking cycle (days): ");
        masterDataService.addField(new NewFieldRequest(code, division, area, yield, cycle));
        System.out.println("Field added: " + code.toUpperCase());
    }

    private void viewRates(ConsoleReader reader) {
        SeasonType season = SeasonType.valueOf(reader.readLine("Season (PEAK/NORMAL/LEAN): ").toUpperCase());
        for (RateCard r : masterDataService.listRates(season)) {
            System.out.printf("%s | Target: %s kg | Base: Rs %s | Inc: Rs %s | Bonus: %s%% | %s to %s%n",
                    r.seasonType(), r.dailyTargetKg(), r.baseRatePerDay(), r.incentivePerKg(),
                    r.seasonBonusPct(), r.validFrom(), r.validTo() == null ? "OPEN" : r.validTo());
        }
    }

    private void addRate(ConsoleReader reader) {
        SeasonType season = SeasonType.valueOf(reader.readLine("Season (PEAK/NORMAL/LEAN): ").toUpperCase());
        BigDecimal target = new BigDecimal(reader.readLine("Daily target (kg): "));
        BigDecimal base = new BigDecimal(reader.readLine("Base rate (Rs/day): "));
        BigDecimal inc = new BigDecimal(reader.readLine("Incentive (Rs/kg): "));
        BigDecimal bonus = new BigDecimal(reader.readLine("Season bonus (%): "));
        LocalDate validFrom = LocalDate.parse(reader.readLine("Valid from (yyyy-MM-dd): "));
        masterDataService.addRateCard(new RateCardRequest(season, target, base, inc, bonus, validFrom));
        System.out.println("Rate card added.");
    }

    private void giveAdvance(ConsoleReader reader) {
        String code = reader.readLine("Plucker ID (e.g. P1019): ");
        BigDecimal amount = new BigDecimal(reader.readLine("Amount (Rs): "));
        BigDecimal instalment = new BigDecimal(reader.readLine("Weekly instalment (Rs): "));
        LocalDate date = LocalDate.parse(reader.readLine("Date given (yyyy-MM-dd): "));
        masterDataService.giveAdvance(new AdvanceRequest(code, amount, date, instalment));
        System.out.println("Advance recorded for " + code);
    }
}
