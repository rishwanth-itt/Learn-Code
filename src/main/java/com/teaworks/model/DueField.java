package com.teaworks.model;

public record DueField(Field field, long overdueDays) {

    public boolean isOverdue() {
        return overdueDays > 0;
    }
}
