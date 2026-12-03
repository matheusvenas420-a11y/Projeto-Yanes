package com.yanes.mobile;

import java.util.Locale;
import java.util.regex.Pattern;

final class IdentificadorBeacon {
    private static final Pattern FORMATO = Pattern.compile("YANES-[A-Z0-9][A-Z0-9:_-]{0,57}", Pattern.CASE_INSENSITIVE);

    private IdentificadorBeacon() {
    }

    static String doNomeAnunciado(String nome) {
        return nome != null && FORMATO.matcher(nome).matches() ? nome.toUpperCase(Locale.ROOT) : null;
    }
}
