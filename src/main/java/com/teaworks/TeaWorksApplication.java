package com.teaworks;

import com.teaworks.repository.HealthRepository;
import com.teaworks.ui.ConsoleApp;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TeaWorksApplication implements CommandLineRunner {

    private final HealthRepository healthRepository;
    private final ConsoleApp consoleApp;

    public TeaWorksApplication(HealthRepository healthRepository, ConsoleApp consoleApp) {
        this.healthRepository = healthRepository;
        this.consoleApp = consoleApp;
    }

    public static void main(String[] args) {
        SpringApplication.run(TeaWorksApplication.class, args);
    }

    @Override
    public void run(String... args) {
        boolean reachable = healthRepository.isDatabaseReachable();
        int tableCount = healthRepository.countTables();
        printStartupBanner(reachable, tableCount);
        consoleApp.start();
    }

    private void printStartupBanner(boolean reachable, int tableCount) {
        System.out.println("==========================================");
        System.out.println("   TeaWorks - Tea Estate Wage Calculator  ");
        System.out.println("==========================================");
        System.out.println("Database reachable: " + reachable + " (tables=" + tableCount + ")");
    }
}
