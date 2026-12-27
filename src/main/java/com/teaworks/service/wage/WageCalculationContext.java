package com.teaworks.service.wage;

import com.teaworks.model.Advance;
import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.PendingAdjustment;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerWeekData;
import com.teaworks.model.WageRunInput;
import com.teaworks.model.WageSlipLine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class WageCalculationContext {

    private static final int MONEY_SCALE = 2;

    private final PluckerWeekData weekData;
    private final WageRunInput runInput;

    private final List<WageSlipLine> lines = new ArrayList<>();
    private final List<Long> appliedAdjustmentIds = new ArrayList<>();

    private BigDecimal runningPay = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    private BigDecimal incentiveTotal = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    private BigDecimal advanceInstalmentDue = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    private BigDecimal advanceRecovered = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    private BigDecimal advanceBalanceAfter = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

    public WageCalculationContext(PluckerWeekData weekData, WageRunInput runInput) {
        this.weekData = weekData;
        this.runInput = runInput;
        weekData.activeAdvance().ifPresent(
                adv -> this.advanceBalanceAfter = adv.balance().setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        );
    }

    public Plucker plucker() {
        return weekData.plucker();
    }

    public String groupCode() {
        return weekData.groupCode();
    }

    public LocalDate weekStart() {
        return runInput.weekStart();
    }

    public LocalDate weekEnd() {
        return runInput.weekEnd();
    }

    public List<DailyPluckSummary> dailySummaries() {
        return weekData.dailySummaries();
    }

    public List<PendingAdjustment> pendingAdjustments() {
        return weekData.pendingAdjustments();
    }

    public Optional<Advance> activeAdvance() {
        return weekData.activeAdvance();
    }

    public BigDecimal daysPresent() {
        return weekData.dailySummaries().stream()
                .map(DailyPluckSummary::dayFraction)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalNetKg() {
        return weekData.dailySummaries().stream()
                .map(DailyPluckSummary::netKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal minimumWageFloor() {
        return runInput.minWagePerDay().multiply(daysPresent()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal runningPay() {
        return runningPay;
    }

    public BigDecimal incentiveTotal() {
        return incentiveTotal;
    }

    public void setIncentiveTotal(BigDecimal incentiveTotal) {
        this.incentiveTotal = incentiveTotal.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public void addToPay(BigDecimal amount) {
        this.runningPay = this.runningPay.add(amount).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public void addLine(String ruleCode, String description, BigDecimal amount) {
        int order = lines.size() + 1;
        lines.add(new WageSlipLine(
                0L, 0L, order, ruleCode, description, amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        ));
    }

    public void recordAdjustmentApplied(long adjustmentId) {
        appliedAdjustmentIds.add(adjustmentId);
    }

    public void recordAdvanceDeduction(BigDecimal instalmentDue, BigDecimal recovered, BigDecimal balanceAfter) {
        this.advanceInstalmentDue = instalmentDue.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        this.advanceRecovered = recovered.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        this.advanceBalanceAfter = balanceAfter.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal advanceInstalmentDue() {
        return advanceInstalmentDue;
    }

    public BigDecimal advanceRecovered() {
        return advanceRecovered;
    }

    public BigDecimal advanceBalanceAfter() {
        return advanceBalanceAfter;
    }

    public List<WageSlipLine> lines() {
        return Collections.unmodifiableList(lines);
    }

    public List<Long> appliedAdjustmentIds() {
        return Collections.unmodifiableList(appliedAdjustmentIds);
    }
}
