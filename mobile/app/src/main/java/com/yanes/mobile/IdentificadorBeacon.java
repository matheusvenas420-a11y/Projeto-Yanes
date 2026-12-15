package com.yanes.mobile;

import java.nio.charset.StandardCharsets;

final class IdentificadorBeacon {
    private IdentificadorBeacon() {
    }

    static String doNomeAnunciado(String nome) {
        return nome != null && !nome.isBlank() && nome.getBytes(StandardCharsets.UTF_8).length <= 26
                && nome.chars().noneMatch(Character::isISOControl) ? nome : null;
    }
}
