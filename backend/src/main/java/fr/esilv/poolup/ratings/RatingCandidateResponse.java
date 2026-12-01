package fr.esilv.poolup.ratings;

import io.swagger.v3.oas.annotations.media.Schema;

public record RatingCandidateResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long userId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String firstName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String lastNameInitial) {
}
