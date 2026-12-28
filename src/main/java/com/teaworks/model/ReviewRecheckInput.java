package com.teaworks.model;

public record ReviewRecheckInput(
        String requestCode,
        boolean approved,
        String reviewNote,
        long managerId
) {
}
