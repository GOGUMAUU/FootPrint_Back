package com.example.footprint.dto;

import java.math.BigDecimal;
import java.util.List;

public record CreateChallengeRequest(

        String badgeId,
        String region,
        String title,
        String description,
        List<ChallengeStepRequest> steps

) {

    public record ChallengeStepRequest(

            String title,
            String placeName,
            String address,
            BigDecimal latitude,
            BigDecimal longitude

    ) {
    }
}