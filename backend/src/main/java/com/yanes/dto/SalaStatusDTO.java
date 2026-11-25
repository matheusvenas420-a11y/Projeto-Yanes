package com.yanes.dto;

import jakarta.validation.constraints.NotNull;

public record SalaStatusDTO(

        @NotNull(message = "O status é obrigatório.")
        Boolean ativo

) {
}