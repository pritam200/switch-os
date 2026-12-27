package com.switchos.plan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record OnboardingInput(
        @NotBlank @Size(max = 64) String track,
        @Min(0) @Max(40) int years,
        @Size(max = 32) String variant,
        @Pattern(regexp = "service|product|gcc|startup") String companyType,
        @DecimalMin("1") @DecimalMax("60") double weeklyHours,
        LocalDate deadline,
        @NotNull Map<@Size(max = 64) String, @Min(0) @Max(5) Integer> ratings,
        @Size(max = 10000) String jdText,
        @Valid @NotNull Schedule schedule) {

    public record Schedule(
            @NotNull @Pattern(regexp = "windows|shift") String mode,
            @Size(max = 28) List<@Valid Window> windows,
            @Pattern(regexp = "\\d{2}:\\d{2}") String wake,
            @Pattern(regexp = "\\d{2}:\\d{2}") String shiftStart,
            @Min(15) @Max(480) Integer shiftMinutes,
            @Size(max = 60) List<LocalDate> switchDays,
            @Pattern(regexp = "MONDAY|TUESDAY|WEDNESDAY|THURSDAY|FRIDAY|SATURDAY|SUNDAY") String catchUpDay) {
    }

    public record Window(
            @NotNull @Pattern(regexp = "MONDAY|TUESDAY|WEDNESDAY|THURSDAY|FRIDAY|SATURDAY|SUNDAY") String day,
            @NotBlank @Size(max = 40) String label,
            @NotNull @Pattern(regexp = "\\d{2}:\\d{2}") String start,
            @Min(15) @Max(480) int minutes) {
    }
}
