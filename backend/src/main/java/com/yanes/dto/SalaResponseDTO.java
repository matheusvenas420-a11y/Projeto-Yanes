package com.yanes.dto;

public record SalaResponseDTO(
        String id,
        String codigo,
        String nome,
        String bloco,
        Integer andar,
        Integer capacidade,
        String descricao,
        Boolean ativo,
        String criadoEm
) {
}