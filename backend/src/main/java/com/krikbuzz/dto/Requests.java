package com.krikbuzz.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Unknown JSON properties are ignored, so a client cannot set fields such as role. */
public final class Requests {
    private Requests() { }

    public record Signup(@NotBlank @Size(max = 60) String name, @NotBlank @Email @Size(max = 120) String email,
                         @NotBlank @Size(min = 8, max = 72) String password) { }

    public record Login(@NotBlank @Email String email, @NotBlank String password) { }

    public record PredictionRequest(@Min(1) @Max(2) int innings, @Min(1) @Max(50) int over, @NotBlank String bucket) { }

    public record Chat(@NotBlank @Size(max = 300) String text) { }

    public record Ask(@NotBlank @Size(max = 200) String question) { }
}
