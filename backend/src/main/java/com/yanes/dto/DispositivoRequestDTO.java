package com.yanes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DispositivoRequestDTO(
        @NotBlank String identificadorBLE,
        @NotBlank @Size(max = 100) String modelo,
        @NotBlank String salaId,
        @Size(max = 500) String descricao
) {
}
