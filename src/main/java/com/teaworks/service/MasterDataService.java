package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceRequest;
import com.teaworks.model.Field;
import com.teaworks.model.NewFieldRequest;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.RateCard;
import com.teaworks.model.RateCardRequest;
import com.teaworks.model.SeasonType;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class MasterDataService {

    private static final String MINIMUM_WAGE_RULE = "MINIMUM_WAGE";

    private final MasterDataRepository masterDataRepository;
    private final RateCardRepository rateCardRepository;
    private final AdvanceRepository advanceRepository;
    private final SettingsRepository settingsRepository;

    public MasterDataService(
            MasterDataRepository masterDataRepository,
            RateCardRepository rateCardRepository,
            AdvanceRepository advanceRepository,
            SettingsRepository settingsRepository
    ) {
        this.masterDataRepository = masterDataRepository;
        this.rateCardRepository = rateCardRepository;
        this.advanceRepository = advanceRepository;
        this.settingsRepository = settingsRepository;
    }

    public List<PluckerGroup> listGroups() {
        return masterDataRepository.findAllGroups();
    }

    public List<Field> listFields() {
        return masterDataRepository.findAllFields();
    }

    public void addField(NewFieldRequest request) {
        String code = request.fieldCode().trim().toUpperCase();
        if (masterDataRepository.findFieldByCode(code).isPresent()) {
            throw new ValidationException("Field already exists: " + code);
        }
        masterDataRepository.createField(new NewFieldRequest(
                code, request.division().trim(), request.areaHectares(),
                request.yieldCategory(), request.cycleDays()
        ));
    }

    public List<RateCard> listRates(SeasonType seasonType) {
        return rateCardRepository.findBySeasonType(seasonType);
    }

    @Transactional
    public void addRateCard(RateCardRequest request) {
        if (rateCardRepository.isDateInsideFinalisedWeek(request.validFrom())) {
            throw new ValidationException("New rate cannot start inside a finalised week: " + request.validFrom());
        }
        closePreviousOpenRateIfAny(request.seasonType(), request.validFrom());
        rateCardRepository.insertRate(request);
    }

    public void giveAdvance(AdvanceRequest request) {
        validateAdvance(request);
        Plucker plucker = requirePlucker(request.pluckerCode());
        advanceRepository.createAdvance(
                plucker.id(), request.amount(), request.dateGiven(), request.weeklyInstalment()
        );
    }

    public List<Advance> listActiveAdvances(String pluckerCode) {
        Plucker plucker = requirePlucker(pluckerCode);
        return advanceRepository.findActiveByPlucker(plucker.id());
    }

    public PluckerGroup requireGroup(String groupCode) {
        return masterDataRepository.findGroupByCode(groupCode.trim().toUpperCase())
                .orElseThrow(() -> new ValidationException("Plucker group not found: " + groupCode));
    }

    public PluckerGroup requireGroupById(long groupId) {
        return masterDataRepository.findAllGroups().stream()
                .filter(g -> g.id() == groupId)
                .findFirst()
                .orElseThrow(() -> new ValidationException("Plucker group not found for id: " + groupId));
    }

    public Plucker requirePlucker(String pluckerCode) {
        return masterDataRepository.findPluckerByCode(pluckerCode.trim())
                .orElseThrow(() -> new ValidationException("Plucker not found: " + pluckerCode));
    }

    public Field requireActiveField(String fieldCode) {
        Field field = masterDataRepository.findFieldByCode(fieldCode.trim().toUpperCase())
                .orElseThrow(() -> new ValidationException("Field not found: " + fieldCode));
        if (!field.active()) {
            throw new ValidationException("Field is inactive: " + field.fieldCode());
        }
        return field;
    }

    public List<String> getWageRuleOrder() {
        return settingsRepository.getEnabledRuleOrder();
    }

    public void updateWageRuleOrder(List<String> orderedRules) {
        if (orderedRules == null || orderedRules.isEmpty()) {
            throw new ValidationException("Rule order cannot be empty.");
        }
        if (!MINIMUM_WAGE_RULE.equals(orderedRules.getLast())) {
            throw new ValidationException("MINIMUM_WAGE must always be the last rule.");
        }
        settingsRepository.updateRuleOrder(orderedRules);
    }

    private void closePreviousOpenRateIfAny(SeasonType seasonType, LocalDate newValidFrom) {
        List<RateCard> existing = rateCardRepository.findBySeasonType(seasonType);
        if (existing.isEmpty()) {
            return;
        }
        RateCard latest = existing.getLast();
        validateRateDates(latest, newValidFrom);
        if (latest.validTo() == null) {
            rateCardRepository.closeRate(latest.id(), newValidFrom.minusDays(1));
        }
    }

    private void validateRateDates(RateCard latest, LocalDate newValidFrom) {
        if (!newValidFrom.isAfter(latest.validFrom())) {
            throw new ValidationException(
                    "New rate valid_from (" + newValidFrom + ") must be after latest rate (" + latest.validFrom() + ")."
            );
        }
        if (latest.validTo() != null && !newValidFrom.equals(latest.validTo().plusDays(1))) {
            throw new ValidationException(
                    "New rate must start immediately after previous valid_to (" + latest.validTo() + ") with no gaps."
            );
        }
    }

    private void validateAdvance(AdvanceRequest request) {
        if (request.amount().compareTo(BigDecimal.ZERO) <= 0
                || request.weeklyInstalment().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Advance amount and weekly instalment must be positive.");
        }
        if (request.weeklyInstalment().compareTo(request.amount()) > 0) {
            throw new ValidationException("Weekly instalment cannot exceed advance amount.");
        }
    }
}
