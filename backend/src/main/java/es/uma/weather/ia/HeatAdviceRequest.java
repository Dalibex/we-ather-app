package es.uma.weather.ia;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos meteorológicos de una zona y consulta del usuario. */
public record HeatAdviceRequest(
        @NotBlank @Size(max = 120) String zoneName,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @NotNull @DecimalMin("-80.0") @DecimalMax("65.0") Double temperatureC,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Double relativeHumidityPct,
        @NotNull @DecimalMin("0.0") @DecimalMax("250.0") Double windSpeedKmh,
        @NotNull @DecimalMin("0.0") @DecimalMax("2000.0") Double radiationWm2,
        @NotNull @DecimalMin("0.0") @DecimalMax("30.0") Double uvIndex,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Double heatScore,
        @NotBlank @Size(max = 500) String question) {}
