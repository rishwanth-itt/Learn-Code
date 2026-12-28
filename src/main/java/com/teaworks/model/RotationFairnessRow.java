package com.teaworks.model;

public record RotationFairnessRow(
        String pluckerCode,
        String fullName,
        String groupCode,
        int highCount,
        int mediumCount,
        int lowCount
) {
}
