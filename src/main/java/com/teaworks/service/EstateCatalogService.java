package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Basket;
import com.teaworks.model.NewPluckerRequest;
import com.teaworks.model.NewSeasonRequest;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.Season;
import com.teaworks.model.Setting;
import com.teaworks.model.User;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class EstateCatalogService {

    private final MasterDataRepository masterDataRepository;
    private final MasterDataService masterDataService;
    private final SettingsRepository settingsRepository;
    private final UserRepository userRepository;

    public EstateCatalogService(
            MasterDataRepository masterDataRepository,
            MasterDataService masterDataService,
            SettingsRepository settingsRepository,
            UserRepository userRepository
    ) {
        this.masterDataRepository = masterDataRepository;
        this.masterDataService = masterDataService;
        this.settingsRepository = settingsRepository;
        this.userRepository = userRepository;
    }

    public List<Plucker> listPluckers() {
        return masterDataRepository.findAllActivePluckers();
    }

    public void addPlucker(String pluckerCode, String fullName, String groupCode) {
        String normalizedCode = pluckerCode.trim().toUpperCase();
        if (masterDataRepository.findPluckerByCode(normalizedCode).isPresent()) {
            throw new ValidationException("Plucker already exists: " + normalizedCode);
        }
        PluckerGroup group = masterDataService.requireGroup(groupCode);
        Long basketId = masterDataRepository.findDefaultBasketId();
        Optional<Long> userId = userRepository.findByUsername(normalizedCode).map(User::getId);
        masterDataRepository.createPlucker(new NewPluckerRequest(
                normalizedCode, userId, fullName.trim(), group.id(), basketId, LocalDate.now()
        ));
    }

    public List<Basket> listBaskets() {
        return masterDataRepository.findAllBaskets();
    }

    public void addBasket(String basketType, BigDecimal tareWeightKg) {
        if (tareWeightKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Basket tare weight must be positive.");
        }
        masterDataRepository.createBasket(basketType.trim().toUpperCase(), tareWeightKg);
    }

    public List<Season> listSeasons() {
        return masterDataRepository.findAllSeasons();
    }

    public void addSeason(NewSeasonRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new ValidationException("Season name is required.");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new ValidationException("Season end date cannot be before start date.");
        }
        masterDataRepository.createSeason(new NewSeasonRequest(
                request.name().trim(), request.seasonType(), request.startDate(), request.endDate()
        ));
    }

    public List<Setting> listSettings() {
        return settingsRepository.findAllSettings();
    }

    public void updateSetting(String key, String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Setting value cannot be empty.");
        }
        settingsRepository.updateSetting(key.trim(), value.trim());
    }
}
