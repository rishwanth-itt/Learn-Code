package com.teaworks.ui;

import com.teaworks.model.Basket;
import com.teaworks.model.NewSeasonRequest;
import com.teaworks.model.Plucker;
import com.teaworks.model.Season;
import com.teaworks.model.SeasonType;
import com.teaworks.model.Setting;
import com.teaworks.service.EstateCatalogService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class MasterDataExtraMenu {

    private final EstateCatalogService catalogService;

    public MasterDataExtraMenu(EstateCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    public void managePluckers(ConsoleReader reader) {
        System.out.println("\n--- PLUCKERS ---");
        for (Plucker p : catalogService.listPluckers()) {
            System.out.printf("%-8s %-20s GroupId:%d Join:%s%n",
                    p.pluckerCode(), p.fullName(), p.groupId(), p.joinDate());
        }
        if (reader.readLine("Add new plucker? (Y/N): ").equalsIgnoreCase("Y")) {
            String code = reader.readLine("Plucker code (e.g. P1020): ");
            String name = reader.readLine("Full name: ");
            String groupCode = reader.readLine("Group code (e.g. G1): ");
            catalogService.addPlucker(code, name, groupCode);
            System.out.println("Plucker added: " + code.toUpperCase());
        }
    }

    public void manageSeasons(ConsoleReader reader) {
        System.out.println("\n--- SEASONS ---");
        for (Season s : catalogService.listSeasons()) {
            System.out.printf("%-26s %-8s %s to %s%n",
                    s.name(), s.seasonType(), s.startDate(), s.endDate());
        }
        if (reader.readLine("Add new season? (Y/N): ").equalsIgnoreCase("Y")) {
            String name = reader.readLine("Season name: ");
            SeasonType type = SeasonType.valueOf(reader.readLine("Type (PEAK/NORMAL/LEAN): ").toUpperCase());
            LocalDate start = LocalDate.parse(reader.readLine("Start date (yyyy-MM-dd): "));
            LocalDate end = LocalDate.parse(reader.readLine("End date (yyyy-MM-dd): "));
            catalogService.addSeason(new NewSeasonRequest(name, type, start, end));
            System.out.println("Season added.");
        }
    }

    public void manageBaskets(ConsoleReader reader) {
        System.out.println("\n--- BASKETS ---");
        for (Basket b : catalogService.listBaskets()) {
            System.out.printf("%-18s Tare: %s kg%n", b.basketType(), b.tareWeightKg());
        }
        if (reader.readLine("Add new basket type? (Y/N): ").equalsIgnoreCase("Y")) {
            String type = reader.readLine("Basket type: ");
            BigDecimal tare = new BigDecimal(reader.readLine("Tare weight (kg): "));
            catalogService.addBasket(type, tare);
            System.out.println("Basket added.");
        }
    }

    public void manageSettings(ConsoleReader reader) {
        System.out.println("\n--- SYSTEM SETTINGS ---");
        for (Setting s : catalogService.listSettings()) {
            System.out.printf("%-22s = %-10s (%s)%n", s.key(), s.value(), s.description());
        }
        String key = reader.readLine("Setting key to update (or blank to cancel): ");
        if (key.isBlank()) {
            return;
        }
        String value = reader.readLine("New value: ");
        catalogService.updateSetting(key, value);
        System.out.println("Updated setting: " + key);
    }
}
