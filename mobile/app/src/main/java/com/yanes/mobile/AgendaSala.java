package com.yanes.mobile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class AgendaSala {
    final String codigo;
    final String nome;
    final boolean disponivel;
    final Aula atual;
    final List<Aula> proximas;

    private AgendaSala(String codigo, String nome, boolean disponivel, Aula atual, List<Aula> proximas) {
        this.codigo = codigo;
        this.nome = nome;
        this.disponivel = disponivel;
        this.atual = atual;
        this.proximas = Collections.unmodifiableList(proximas);
    }

    static AgendaSala ler(String json, String identificador) throws JSONException {
        JSONObject resposta = new JSONObject(json);
        if (!identificador.equals(resposta.getString("identificadorBLE"))) {
            throw new JSONException("Identificador divergente na resposta.");
        }
        JSONObject sala = resposta.getJSONObject("sala");
        Aula atual = resposta.isNull("aulaAtual") ? null : lerAula(resposta.getJSONObject("aulaAtual"));
        JSONArray lista = resposta.getJSONArray("proximasAulas");
        List<Aula> proximas = new ArrayList<>();
        for (int i = 0; i < lista.length(); i++) {
            proximas.add(lerAula(lista.getJSONObject(i)));
        }
        return new AgendaSala(sala.getString("codigo"), sala.getString("nome"),
                resposta.getBoolean("disponivel"), atual, proximas);
    }

    private static Aula lerAula(JSONObject aula) throws JSONException {
        return new Aula(aula.getString("inicio"), aula.getString("fim"), nome(aula, "disciplina"),
                nome(aula, "professor"), nome(aula, "turma"));
    }

    private static String nome(JSONObject aula, String campo) {
        JSONObject referencia = aula.optJSONObject(campo);
        return referencia == null || referencia.isNull("nome") ? "" : referencia.optString("nome").trim();
    }

    static final class Aula {
        final String inicio;
        final String fim;
        final String disciplina;
        final String professor;
        final String turma;

        Aula(String inicio, String fim, String disciplina, String professor, String turma) {
            this.inicio = inicio;
            this.fim = fim;
            this.disciplina = disciplina;
            this.professor = professor;
            this.turma = turma;
        }
    }
}
