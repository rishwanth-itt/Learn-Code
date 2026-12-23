package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AssignFieldRequest;
import com.teaworks.model.AttendanceRecord;
import com.teaworks.model.DueField;
import com.teaworks.model.Field;
import com.teaworks.model.FieldAssignmentEntry;
import com.teaworks.model.PluckerGroup;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.FieldAssignmentRepository;
import com.teaworks.repository.MasterDataRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Service
public class FieldAssignmentService {

    private static final long NEVER_PLUCKED_PRIORITY = Long.MAX_VALUE;

    private final MasterDataRepository masterDataRepository;
    private final MasterDataService masterDataService;
    private final AttendanceRepository attendanceRepository;
    private final FieldAssignmentRepository fieldAssignmentRepository;
    private final WorkDayService workDayService;
    private final AuditService auditService;

    public FieldAssignmentService(
            MasterDataRepository masterDataRepository,
            MasterDataService masterDataService,
            AttendanceRepository attendanceRepository,
            FieldAssignmentRepository fieldAssignmentRepository,
            WorkDayService workDayService,
            AuditService auditService
    ) {
        this.masterDataRepository = masterDataRepository;
        this.masterDataService = masterDataService;
        this.attendanceRepository = attendanceRepository;
        this.fieldAssignmentRepository = fieldAssignmentRepository;
        this.workDayService = workDayService;
        this.auditService = auditService;
    }

    public List<DueField> listDueFields(LocalDate today) {
        return masterDataRepository.findActiveFields().stream()
                .map(field -> toDueField(field, today))
                .filter(dueField -> dueField.overdueDays() >= 0)
                .sorted(Comparator.comparingLong(DueField::overdueDays).reversed()
                        .thenComparing(d -> d.field().fieldCode()))
                .toList();
    }

    @Transactional
    public int assignGroupToField(AssignFieldRequest request) {
        PluckerGroup group = masterDataService.requireGroup(request.groupCode());
        Field field = masterDataService.requireActiveField(request.fieldCode());
        workDayService.requireOpenWorkDay(request.workDate(), group.division());
        List<AttendanceRecord> eligible = findEligiblePluckers(request.workDate(), group);
        assignEachPlucker(request, group.id(), field.id(), eligible);
        auditService.recordFieldAssignment(
                group.groupCode(), field.fieldCode(), eligible.size(), request.supervisorId()
        );
        return eligible.size();
    }

    private DueField toDueField(Field field, LocalDate today) {
        if (field.lastPluckedDate() == null) {
            return new DueField(field, NEVER_PLUCKED_PRIORITY);
        }
        LocalDate dueDate = field.lastPluckedDate().plusDays(field.pluckingCycleDays());
        long overdueDays = ChronoUnit.DAYS.between(dueDate, today);
        return new DueField(field, overdueDays);
    }

    private List<AttendanceRecord> findEligiblePluckers(LocalDate workDate, PluckerGroup group) {
        List<AttendanceRecord> attendance = attendanceRepository.findByDateAndGroup(workDate, group.id());
        if (attendance.isEmpty()) {
            throw new ValidationException(
                    "Take roll call for group " + group.groupCode() + " on " + workDate + " before assigning a field."
            );
        }
        List<AttendanceRecord> eligible = attendance.stream()
                .filter(record -> record.status().canBeAssigned())
                .toList();
        if (eligible.isEmpty()) {
            throw new ValidationException("No present pluckers in group " + group.groupCode() + " to assign.");
        }
        return eligible;
    }

    private void assignEachPlucker(
            AssignFieldRequest request,
            long groupId,
            long fieldId,
            List<AttendanceRecord> eligible
    ) {
        for (AttendanceRecord record : eligible) {
            if (fieldAssignmentRepository.isPluckerAssignedOnDate(request.workDate(), record.pluckerId())) {
                throw new ValidationException(
                        "Plucker " + record.pluckerCode() + " is already assigned to a field on " + request.workDate());
            }
            fieldAssignmentRepository.create(new FieldAssignmentEntry(
                    request.workDate(), groupId, record.pluckerId(), fieldId, request.supervisorId()
            ));
        }
    }
}
