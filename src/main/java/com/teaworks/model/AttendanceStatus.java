package com.teaworks.model;

public enum AttendanceStatus {
    PRESENT,
    ABSENT,
    HALF_DAY,
    LEAVE;

    public boolean canBeAssigned() {
        return this == PRESENT || this == HALF_DAY;
    }
}
