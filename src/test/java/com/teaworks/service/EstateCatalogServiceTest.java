package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.NewPluckerRequest;
import com.teaworks.model.NewSeasonRequest;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.SeasonType;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EstateCatalogServiceTest {

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private AdvanceRepository advanceRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private UserRepository userRepository;

    private EstateCatalogService catalogService;

    @BeforeEach
    void setUp() {
        MasterDataService masterDataService = new MasterDataService(
                masterDataRepository, rateCardRepository, advanceRepository, settingsRepository
        );
        catalogService = new EstateCatalogService(
                masterDataRepository, masterDataService, settingsRepository, userRepository
        );
    }

    @Test
    void rejectsSeasonWithEndDateBeforeStartDate() {
        NewSeasonRequest invalid = new NewSeasonRequest(
                "Bad Season", SeasonType.PEAK,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)
        );

        assertThrows(ValidationException.class, () -> catalogService.addSeason(invalid));
    }

    @Test
    void rejectsBlankSettingValue() {
        assertThrows(ValidationException.class, () -> catalogService.updateSetting("wet_leaf_pct", "  "));
    }

    @Test
    void passesEmptyOptionalUserIdWhenPluckerHasNoLogin() {
        PluckerGroup g1 = new PluckerGroup(1L, "G1", "Group One", "North", true);
        when(masterDataRepository.findPluckerByCode("P1020")).thenReturn(Optional.empty());
        when(masterDataRepository.findGroupByCode("G1")).thenReturn(Optional.of(g1));
        when(masterDataRepository.findDefaultBasketId()).thenReturn(1L);
        when(userRepository.findByUsername("P1020")).thenReturn(Optional.empty());

        catalogService.addPlucker("P1020", "Kavya R", "G1");

        ArgumentCaptor<NewPluckerRequest> captor = ArgumentCaptor.forClass(NewPluckerRequest.class);
        verify(masterDataRepository).createPlucker(captor.capture());
        assertEquals(Optional.empty(), captor.getValue().userId());
    }
}
