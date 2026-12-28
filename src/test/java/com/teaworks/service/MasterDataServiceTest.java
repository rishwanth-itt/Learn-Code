package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.RateCard;
import com.teaworks.model.RateCardRequest;
import com.teaworks.model.SeasonType;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MasterDataServiceTest {

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private AdvanceRepository advanceRepository;

    @Mock
    private SettingsRepository settingsRepository;

    private MasterDataService masterDataService;

    @BeforeEach
    void setUp() {
        masterDataService = new MasterDataService(
                masterDataRepository, rateCardRepository, advanceRepository, settingsRepository
        );
    }

    @Test
    void rejectsNewRateStartingInsideFinalisedWeek() {
        LocalDate start = LocalDate.of(2026, 12, 11);
        RateCardRequest request = peakRateRequest(start);
        when(rateCardRepository.isDateInsideFinalisedWeek(start)).thenReturn(true);

        assertThrows(ValidationException.class, () -> masterDataService.addRateCard(request));
    }

    @Test
    void closesPreviousOpenRateWhenAddingNewRate() {
        LocalDate newStart = LocalDate.of(2026, 12, 11);
        RateCard previous = new RateCard(
                1L, SeasonType.PEAK,
                new BigDecimal("25.00"), new BigDecimal("250.00"),
                new BigDecimal("6.00"), new BigDecimal("10.00"),
                LocalDate.of(2026, 4, 1), null
        );
        RateCardRequest request = peakRateRequest(newStart);
        when(rateCardRepository.isDateInsideFinalisedWeek(newStart)).thenReturn(false);
        when(rateCardRepository.findBySeasonType(SeasonType.PEAK)).thenReturn(List.of(previous));

        masterDataService.addRateCard(request);

        verify(rateCardRepository).closeRate(1L, LocalDate.of(2026, 12, 10));
        verify(rateCardRepository).insertRate(request);
    }

    @Test
    void rejectsWageRuleOrderWhenMinimumWageIsNotLast() {
        List<String> invalidOrder = List.of("BASE", "MINIMUM_WAGE", "INCENTIVE");

        assertThrows(ValidationException.class, () -> masterDataService.updateWageRuleOrder(invalidOrder));
    }

    private RateCardRequest peakRateRequest(LocalDate validFrom) {
        return new RateCardRequest(
                SeasonType.PEAK,
                new BigDecimal("25.00"),
                new BigDecimal("275.00"),
                new BigDecimal("6.00"),
                new BigDecimal("10.00"),
                validFrom
        );
    }
}
