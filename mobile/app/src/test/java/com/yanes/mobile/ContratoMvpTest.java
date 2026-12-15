package com.yanes.mobile;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class ContratoMvpTest {
    @Test
    public void aceitaIdentificadoresLivresDeBeacon() {
        assertEquals("YANES-0001", IdentificadorBeacon.doNomeAnunciado("YANES-0001"));
        assertEquals("yanes-0002", IdentificadorBeacon.doNomeAnunciado("yanes-0002"));
        assertEquals("C303-LAB10-034", IdentificadorBeacon.doNomeAnunciado("C303-LAB10-034"));
        assertEquals("Sala 3 / Laboratório", IdentificadorBeacon.doNomeAnunciado("Sala 3 / Laboratório"));
        assertNull(IdentificadorBeacon.doNomeAnunciado(null));
        assertNull(IdentificadorBeacon.doNomeAnunciado("   "));
        assertNull(IdentificadorBeacon.doNomeAnunciado("x".repeat(65)));
    }

    @Test
    public void validaUrlDoBackendConformeAVersao() {
        assertEquals("http://127.0.0.1:8081", ApiYanes.validarUrl(" http://127.0.0.1:8081/ ", true));
        assertEquals("https://api.example/yanes", ApiYanes.validarUrl("https://api.example/yanes/", false));
        assertThrows(IllegalArgumentException.class, () -> ApiYanes.validarUrl("http://127.0.0.1:8081", false));
        assertThrows(IllegalArgumentException.class, () -> ApiYanes.validarUrl("https://api.example?param=1", true));
        assertThrows(IllegalArgumentException.class, () -> ApiYanes.validarUrl("https://api.example:99999", true));
        assertThrows(IllegalArgumentException.class, () -> ApiYanes.validarUrl("127.0.0.1:8081", true));
    }
}
