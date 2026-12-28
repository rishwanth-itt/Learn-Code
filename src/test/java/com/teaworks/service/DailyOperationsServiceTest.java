package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AssignFieldRequest;
import com.teaworks.model.AttendanceMark;
import com.teaworks.model.AttendanceRecord;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DueField;
import com.teaworks.model.Field;
import com.teaworks.model.FieldAssignmentEntry;
import com.teaworks.model.OpenWorkDayRequest;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.WorkDay;
import com.teaworks.model.YieldCategory;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.FieldAssignmentRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WorkDayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailyOperationsServiceTest {

    private static final LocalDate DEC_10 = LocalDate.of(2026, 12, 10);

    @Mock
    private WorkDayRepository workDayRepository;

    @Mock
    private FieldAssignmentRepository fieldAssignmentRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private AdvanceRepository advanceRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private AuditService auditService;

    private WorkDayService workDayService;
    private RollCallService rollCallService;
    private FieldAssignmentService fieldAssignmentService;

    @BeforeEach
    void setUp() {
        MasterDataService masterDataService = new MasterDataService(
                masterDataRepository, rateCardRepository, advanceRepository, settingsRepository
        );
        workDayService = new WorkDayService(workDayRepository, fieldAssignmentRepository, settingsRepository);
        rollCallService = new RollCallService(
                masterDataRepository, masterDataService, attendanceRepository, workDayService
        );
        fieldAssignmentService = new FieldAssignmentService(
                masterDataRepository, masterDataService, attendanceRepository,
                fieldAssignmentRepository, workDayService, auditService
        );
    }

    @Test
    void rejectsOpeningWorkDayForFutureDate() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        OpenWorkDayRequest request = new OpenWorkDayRequest(
                tomorrow, "North", new BigDecimal("5.00"), 3, 2L
        );

        assertThrows(ValidationException.class, () -> workDayService.openWorkDay(request));
    }

    @Test
    void closingWorkDayUpdatesLastPluckedDates() {
        when(workDayRepository.findByDateAndDivision(DEC_10, "North")).thenReturn(Optional.of(openNorthDay()));

        workDayService.closeWorkDay(DEC_10, "North", 2L);

        verify(workDayRepository).close(1L, 2L);
        verify(fieldAssignmentRepository).updateLastPluckedDates(DEC_10, "North");
    }

    @Test
    void rollCallMarksAllActivePluckersPresentByDefault() {
        Plucker p1 = new Plucker(10L, "P1004", 4L, "Lakshmi M", 1L, 1L, LocalDate.of(2024, 3, 15), true);
        when(masterDataRepository.findGroupByCode("G1")).thenReturn(Optional.of(groupG1()));
        when(workDayRepository.findByDateAndDivision(DEC_10, "North")).thenReturn(Optional.of(openNorthDay()));
        when(masterDataRepository.findActivePluckersByGroup(1L)).thenReturn(List.of(p1));

        rollCallService.startGroupRollCall(DEC_10, "G1", 2L);

        verify(attendanceRepository).upsert(new AttendanceMark(DEC_10, 10L, AttendanceStatus.PRESENT, 2L));
    }

    @Test
    void sortsOverdueFieldsBeforeDueToday() {
        Field f12 = activeField(1L, "F12", LocalDate.of(2026, 12, 3));
        Field f07 = activeField(2L, "F07", LocalDate.of(2026, 12, 1));
        when(masterDataRepository.findActiveFields()).thenReturn(List.of(f12, f07));

        List<String> orderedCodes = fieldAssignmentService.listDueFields(DEC_10).stream()
                .map(df -> df.field().fieldCode())
                .toList();

        assertEquals(List.of("F07", "F12"), orderedCodes);
    }

    @Test
    void calculatesOverdueDaysMatchingExample8() {
        Field f07 = activeField(2L, "F07", LocalDate.of(2026, 12, 1));
        when(masterDataRepository.findActiveFields()).thenReturn(List.of(f07));

        List<DueField> dueFields = fieldAssignmentService.listDueFields(DEC_10);

        assertEquals(2L, dueFields.getFirst().overdueDays());
    }

    @Test
    void excludesAbsentAndLeavePluckersWhenAssigningGroupToField() {
        Field f07 = activeField(2L, "F07", LocalDate.of(2026, 12, 1));
        List<AttendanceRecord> rollCall = List.of(
                new AttendanceRecord(10L, "P1004", "Lakshmi M", DEC_10, AttendanceStatus.PRESENT),
                new AttendanceRecord(11L, "P1005", "Absent Worker", DEC_10, AttendanceStatus.ABSENT),
                new AttendanceRecord(12L, "P1006", "Half Day Worker", DEC_10, AttendanceStatus.HALF_DAY),
                new AttendanceRecord(13L, "P1007", "Leave Worker", DEC_10, AttendanceStatus.LEAVE)
        );
        when(masterDataRepository.findGroupByCode("G1")).thenReturn(Optional.of(groupG1()));
        when(masterDataRepository.findFieldByCode("F07")).thenReturn(Optional.of(f07));
        when(workDayRepository.findByDateAndDivision(DEC_10, "North")).thenReturn(Optional.of(openNorthDay()));
        when(attendanceRepository.findByDateAndGroup(DEC_10, 1L)).thenReturn(rollCall);

        int assigned = fieldAssignmentService.assignGroupToField(new AssignFieldRequest(DEC_10, "G1", "F07", 2L));

        assertEquals(2, assigned);
        verify(fieldAssignmentRepository).create(new FieldAssignmentEntry(DEC_10, 1L, 10L, 2L, 2L));
        verify(fieldAssignmentRepository).create(new FieldAssignmentEntry(DEC_10, 1L, 12L, 2L, 2L));
        verify(fieldAssignmentRepository, never()).create(new FieldAssignmentEntry(DEC_10, 1L, 11L, 2L, 2L));
        verify(fieldAssignmentRepository, never()).create(new FieldAssignmentEntry(DEC_10, 1L, 13L, 2L, 2L));
    }

    @Test
    void rejectsAssigningToInactiveField() {
        Field inactiveField = new Field(3L, "F99", "North", new BigDecimal("2.00"),
                YieldCategory.LOW, 7, LocalDate.of(2026, 12, 1), false);
        when(masterDataRepository.findGroupByCode("G1")).thenReturn(Optional.of(groupG1()));
        when(masterDataRepository.findFieldByCode("F99")).thenReturn(Optional.of(inactiveField));

        assertThrows(ValidationException.class,
                () -> fieldAssignmentService.assignGroupToField(new AssignFieldRequest(DEC_10, "G1", "F99", 2L)));
    }

    private PluckerGroup groupG1() {
        return new PluckerGroup(1L, "G1", "Group 1", "North", true);
    }

    private WorkDay openNorthDay() {
        return new WorkDay(1L, DEC_10, "North", new BigDecimal("5.00"), 3, false);
    }

    private Field activeField(long id, String code, LocalDate lastPlucked) {
        return new Field(id, code, "North", new BigDecimal("3.50"), YieldCategory.MEDIUM, 7, lastPlucked, true);
    }
}
