package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DateRange;
import com.teaworks.model.Field;
import com.teaworks.model.FieldYieldReportRow;
import com.teaworks.model.PluckerPerformanceRow;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.YieldCategory;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.ReportRepository;
import com.teaworks.repository.ReportRepository.PluckerDayWorkRow;
import com.teaworks.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private static final LocalDate DEC_01 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_02 = LocalDate.of(2026, 12, 2);

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private FieldAssignmentService fieldAssignmentService;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private ReportRepository reportRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService(
                masterDataRepository, fieldAssignmentService, rateCardRepository,
                settingsRepository, reportRepository
        );
    }

    @Test
    void ranksTopPluckerFirstByTotalNetKg() {
        DateRange range = new DateRange(DEC_01, DEC_02);
        when(reportRepository.findPluckerDailyWork(range)).thenReturn(List.of(
                new PluckerDayWorkRow(2L, "P1011", "Kavitha R", "G2",
                        Optional.of(DEC_01), Optional.of(AttendanceStatus.PRESENT), new BigDecimal("18.00")),
                new PluckerDayWorkRow(1L, "P1004", "Lakshmi M", "G1",
                        Optional.of(DEC_01), Optional.of(AttendanceStatus.PRESENT), new BigDecimal("28.00"))
        ));

        List<PluckerPerformanceRow> rows = reportService.getPluckerPerformanceReport(range);

        assertEquals(List.of("P1004", "P1011"), rows.stream().map(PluckerPerformanceRow::pluckerCode).toList());
    }

    @Test
    void countsTargetMissesUsingHalfTargetOnHalfDay() {
        DateRange range = new DateRange(DEC_01, DEC_02);
        RateCard peak = new RateCard(1L, SeasonType.PEAK, new BigDecimal("25.00"),
                new BigDecimal("250.00"), new BigDecimal("6.00"), new BigDecimal("10.00"),
                LocalDate.of(2026, 4, 1), null);
        when(reportRepository.findPluckerDailyWork(range)).thenReturn(List.of(
                new PluckerDayWorkRow(1L, "P1004", "Lakshmi M", "G1",
                        Optional.of(DEC_01), Optional.of(AttendanceStatus.PRESENT), new BigDecimal("20.00")),
                new PluckerDayWorkRow(1L, "P1004", "Lakshmi M", "G1",
                        Optional.of(DEC_02), Optional.of(AttendanceStatus.HALF_DAY), new BigDecimal("13.00"))
        ));
        when(rateCardRepository.findSeasonTypeOnDate(DEC_01)).thenReturn(Optional.of(SeasonType.PEAK));
        when(rateCardRepository.findSeasonTypeOnDate(DEC_02)).thenReturn(Optional.of(SeasonType.PEAK));
        when(rateCardRepository.findValidRateOnDate(SeasonType.PEAK, DEC_01)).thenReturn(Optional.of(peak));
        when(rateCardRepository.findValidRateOnDate(SeasonType.PEAK, DEC_02)).thenReturn(Optional.of(peak));

        List<PluckerPerformanceRow> rows = reportService.getPluckerPerformanceReport(range);

        assertEquals(1, rows.getFirst().targetMisses());
    }

    @Test
    void rejectsInvertedDateRange() {
        DateRange invalid = new DateRange(DEC_02, DEC_01);

        assertThrows(ValidationException.class, () -> reportService.getRotationFairnessReport(invalid));
    }

    @Test
    void buildsMonthlyFieldYieldComparingWithPreviousMonth() {
        YearMonth dec2026 = YearMonth.of(2026, 12);
        Field f12 = new Field(1L, "F12", "North", new BigDecimal("4.00"),
                YieldCategory.HIGH, 7, DEC_02, true);
        when(reportRepository.sumNetKgByField(new DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))))
                .thenReturn(Map.of(1L, new BigDecimal("1000.00")));
        when(reportRepository.sumNetKgByField(new DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))))
                .thenReturn(Map.of(1L, new BigDecimal("1200.00")));
        when(settingsRepository.getSetting("made_tea_pct", "22.00")).thenReturn("22.00");
        when(masterDataRepository.findAllFields()).thenReturn(List.of(f12));

        List<FieldYieldReportRow> report = reportService.getFieldYieldReport(dec2026);

        assertEquals(new BigDecimal("220.00"), report.getFirst().madeTeaKg());
    }
}
