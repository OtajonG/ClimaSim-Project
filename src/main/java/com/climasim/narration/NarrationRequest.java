package com.climasim.narration;

/** Narration data captured from the active issue panel at click time. */
public record NarrationRequest(
    String issueKey,
    int year,
    String selectedLocation,
    String fallbackText
) {}
