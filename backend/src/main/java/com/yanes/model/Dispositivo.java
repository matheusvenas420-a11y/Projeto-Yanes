package com.yanes.model;

import com.google.cloud.Timestamp;

public record Dispositivo(
        String id,
        String identificadorBLE,
        String modelo,
        String salaId,
        boolean ativo,
        String descricao,
        Timestamp criadoEm
) {
}
