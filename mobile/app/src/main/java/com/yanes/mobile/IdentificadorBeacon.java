package com.yanes.mobile;

final class IdentificadorBeacon {
    private IdentificadorBeacon() {
    }

    static String doNomeAnunciado(String nome) {
        return nome != null && !nome.isBlank() && nome.length() <= 64
                && nome.chars().noneMatch(Character::isISOControl) ? nome : null;
    }
}
