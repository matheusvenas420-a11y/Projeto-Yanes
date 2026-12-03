package com.yanes.dto;

public record DispositivoResponseDTO(
        String id,
        String identificadorBLE,
        String modelo,
        String salaId,
        boolean ativo,
        String descricao,
        String criadoEm
) {
}
