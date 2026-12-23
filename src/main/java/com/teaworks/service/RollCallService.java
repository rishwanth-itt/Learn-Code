package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceMark;
import com.teaworks.model.AttendanceRecord;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.RollCallExceptionRequest;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.MasterDataRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class RollCallService {

    private final MasterDataRepository masterDataRepository;
    private final MasterDataService masterDataService;
    private final AttendanceRepository attendanceRepository;
    private final WorkDayService workDayService;

    public RollCallService(
            MasterDataRepository masterDataRepository,
            MasterDataService masterDataService,
            AttendanceRepository attendanceRepository,
            WorkDayService workDayService
    ) {
        this.masterDataRepository = masterDataRepository;
        this.masterDataService = masterDataService;
        this.attendanceRepository = attendanceRepository;
        this.workDayService = workDayService;
    }

    @Transactional
    public List<AttendanceRecord> startGroupRollCall(LocalDate workDate, String groupCode, long supervisorId) {
        PluckerGroup group = masterDataService.requireGroup(groupCode);
        workDayService.requireOpenWorkDay(workDate, group.division());
        List<Plucker> pluckers = masterDataRepository.findActivePluckersByGroup(group.id());
        if (pluckers.isEmpty()) {
            throw new ValidationException("No active pluckers in group " + group.groupCode());
        }
        for (Plucker plucker : pluckers) {
            attendanceRepository.upsert(
                    new AttendanceMark(workDate, plucker.id(), AttendanceStatus.PRESENT, supervisorId)
            );
        }
        return attendanceRepository.findByDateAndGroup(workDate, group.id());
    }

    public void markException(RollCallExceptionRequest request) {
        Plucker plucker = masterDataService.requirePlucker(request.pluckerCode());
        PluckerGroup group = masterDataService.requireGroupById(plucker.groupId());
        workDayService.requireOpenWorkDay(request.workDate(), group.division());
        attendanceRepository.upsert(
                new AttendanceMark(request.workDate(), plucker.id(), request.status(), request.supervisorId())
        );
    }

    public List<AttendanceRecord> getGroupRollCall(LocalDate workDate, String groupCode) {
        PluckerGroup group = masterDataService.requireGroup(groupCode);
        return attendanceRepository.findByDateAndGroup(workDate, group.id());
    }
}
