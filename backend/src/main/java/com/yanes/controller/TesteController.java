package com.yanes.controller;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TesteController {

    private final Firestore firestore;

    public TesteController(Firestore firestore) {
        this.firestore = firestore;
    }

    @GetMapping("/teste")
    public List<Map<String, Object>> testarFirebase()
            throws InterruptedException, ExecutionException {

        QuerySnapshot resultado = firestore
                .collection("salas")
                .get()
                .get();

        List<Map<String, Object>> salas = new ArrayList<>();

        for (QueryDocumentSnapshot documento : resultado.getDocuments()) {

            Map<String, Object> dados = new HashMap<>(documento.getData());

            dados.put("id", documento.getId());

            salas.add(dados);
        }

        return salas;
    }
}