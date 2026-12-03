package com.yanes.mobile;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class AgendaSalaTest {
    @Test
    public void leSalaDisponivelComProximasAulas() throws JSONException {
        String json = "{\"identificadorBLE\":\"YANES-0001\",\"sala\":{\"codigo\":\"C303\",\"nome\":\"Laboratório\"},"
                + "\"disponivel\":true,\"aulaAtual\":null,\"proximasAulas\":[{\"id\":\"aula003\","
                + "\"inicio\":\"2026-11-25T21:30:00Z\",\"fim\":\"2026-11-26T01:00:00Z\","
                + "\"professor\":{\"id\":\"professor003\",\"nome\":\"Carlos\"},\"disciplina\":null,"
                + "\"turma\":{\"id\":\"turma003\",\"nome\":\"DS-03\"}}]}";
        AgendaSala agenda = AgendaSala.ler(json, "YANES-0001");
        assertEquals("C303", agenda.codigo);
        assertEquals("Laboratório", agenda.nome);
        assertTrue(agenda.disponivel);
        assertNull(agenda.atual);
        assertEquals(1, agenda.proximas.size());
        assertEquals("Carlos", agenda.proximas.get(0).professor);
        assertEquals("DS-03", agenda.proximas.get(0).turma);
        assertEquals("", agenda.proximas.get(0).disciplina);
    }

    @Test(expected = JSONException.class)
    public void rejeitaSalaDeOutroBeacon() throws JSONException {
        AgendaSala.ler("{\"identificadorBLE\":\"YANES-0002\"}", "YANES-0001");
    }
}
