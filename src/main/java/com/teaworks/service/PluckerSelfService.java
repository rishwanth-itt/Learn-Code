package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerAttendanceView;
import com.teaworks.model.PluckerWeighmentView;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.WageSlip;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RecheckRepository;
import com.teaworks.repository.WageSlipRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class PluckerSelfService {

    private final MasterDataRepository masterDataRepository;
    private final RecheckRepository recheckRepository;
    private final WageSlipRepository wageSlipRepository;

    public PluckerSelfService(
            MasterDataRepository masterDataRepository,
            RecheckRepository recheckRepository,
            WageSlipRepository wageSlipRepository
    ) {
        this.masterDataRepository = masterDataRepository;
        this.recheckRepository = recheckRepository;
        this.wageSlipRepository = wageSlipRepository;
    }

    public Optional<Plucker> findPluckerForUser(long userId) {
        return masterDataRepository.findPluckerByUserId(userId);
    }

    public Plucker requirePluckerForUser(long userId) {
        return findPluckerForUser(userId)
                .orElseThrow(() -> new ValidationException("No plucker profile linked to this user."));
    }

    public List<PluckerAttendanceView> getMyAttendance(long userId) {
        Plucker plucker = requirePluckerForUser(userId);
        return recheckRepository.findAttendanceByPlucker(plucker.id());
    }

    public List<PluckerWeighmentView> getMyWeighments(long userId) {
        Plucker plucker = requirePluckerForUser(userId);
        return recheckRepository.findWeighmentsByPlucker(plucker.id());
    }

    public List<WageSlip> getMyWageSlips(long userId) {
        Plucker plucker = requirePluckerForUser(userId);
        return wageSlipRepository.findSlipsByPlucker(plucker.id());
    }

    public List<RecheckRequestView> getMyRechecks(long userId) {
        Plucker plucker = requirePluckerForUser(userId);
        return recheckRepository.findByPlucker(plucker.id());
    }
}
