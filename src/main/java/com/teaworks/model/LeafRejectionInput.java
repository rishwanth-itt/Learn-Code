package com.teaworks.model;

public record LeafRejectionInput(
        long weighmentId,
        long pluckerId,
        String rejectedDetails,
        long supervisorId,
        String reason
) {
}
