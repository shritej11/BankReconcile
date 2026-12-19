package com.bankreconcile.dto;

import java.math.BigDecimal;

public record DisputeAnalyticsDTO(

        long totalDisputes,
        long openDisputes,
        long inProgressDisputes,
        long resolvedDisputes,
        long rejectedDisputes,
        BigDecimal resolutionRate

) {}