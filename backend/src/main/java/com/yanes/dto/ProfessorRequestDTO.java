package com.yanes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfessorRequestDTO(
        @NotBlank @Size(max = 30) String matricula,
        @NotBlank @Size(max = 100) String nome
) {
}
