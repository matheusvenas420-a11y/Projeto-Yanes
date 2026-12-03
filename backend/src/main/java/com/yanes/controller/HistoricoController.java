package com.yanes.controller;

import com.google.cloud.firestore.Query;
import com.yanes.repository.Banco;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/historico")
public class HistoricoController {

    private final Banco banco;

    public HistoricoController(Banco banco) {
        this.banco = banco;
    }

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(defaultValue = "50") int limite,
            @RequestParam(required = false) String apos) throws InterruptedException, ExecutionException {
        if (limite < 1 || limite > 100) {
            throw Banco.invalido("O limite deve estar entre 1 e 100.");
        }
        String colecao = "historicoAlteracoes";
        Query consulta = banco.consulta(colecao).orderBy("dataHora", Query.Direction.DESCENDING);
        if (apos != null) {
            consulta = consulta.startAfter(Banco.existente(banco.documento(colecao, apos).get().get(), "Evento"));
        }
        return consulta.limit(limite).get().get().getDocuments().stream().map(Banco::resposta).toList();
    }
}
