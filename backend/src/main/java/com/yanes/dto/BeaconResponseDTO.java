package com.yanes.dto;

import com.yanes.service.AulaService.AulaPublica;
import java.util.List;

public record BeaconResponseDTO(
        String identificadorBLE,
        SalaResponseDTO sala,
        boolean disponivel,
        AulaPublica aulaAtual,
        List<AulaPublica> proximasAulas
) {
}
