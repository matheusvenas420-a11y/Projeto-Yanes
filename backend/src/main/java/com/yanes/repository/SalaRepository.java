package com.yanes.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.yanes.model.Sala;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Repository;

@Repository
public class SalaRepository {

    private final CollectionReference colecao;

    public SalaRepository(Firestore firestore) {
        this.colecao = firestore.collection("salas");
    }

    public List<Sala> listarTodas()
            throws InterruptedException, ExecutionException {

        QuerySnapshot resultado = colecao.get().get();

        List<Sala> salas = new ArrayList<>();

        for (QueryDocumentSnapshot documento : resultado.getDocuments()) {

            Sala sala = documento.toObject(Sala.class);
            sala.setId(documento.getId());

            salas.add(sala);
        }

        return salas;
    }

    public Optional<Sala> buscarPorId(String id)
            throws InterruptedException, ExecutionException {

        DocumentSnapshot documento = colecao.document(id).get().get();

        if (!documento.exists()) {
            return Optional.empty();
        }

        Sala sala = documento.toObject(Sala.class);
        sala.setId(documento.getId());

        return Optional.of(sala);
    }

    public Optional<Sala> buscarPorCodigo(String codigo)
            throws InterruptedException, ExecutionException {

        QuerySnapshot resultado = colecao
                .whereEqualTo("codigo", codigo)
                .limit(1)
                .get()
                .get();

        if (resultado.isEmpty()) {
            return Optional.empty();
        }

        QueryDocumentSnapshot documento =
                resultado.getDocuments().get(0);

        Sala sala = documento.toObject(Sala.class);
        sala.setId(documento.getId());

        return Optional.of(sala);
    }

    public Sala cadastrar(Sala sala)
            throws InterruptedException, ExecutionException {

        DocumentReference documento = colecao.document();

        Map<String, Object> dados = montarDados(sala);

        dados.put("ativo", sala.getAtivo());
        dados.put("criadoEm", sala.getCriadoEm());

        documento.create(dados).get();

        sala.setId(documento.getId());

        return sala;
    }

    public Sala atualizar(Sala sala)
            throws InterruptedException, ExecutionException {

        DocumentReference documento =
                colecao.document(sala.getId());

        documento.update(montarDados(sala)).get();

        return sala;
    }

    public void alterarStatus(String id, Boolean ativo)
            throws InterruptedException, ExecutionException {

        colecao.document(id)
                .update("ativo", ativo)
                .get();
    }

    private Map<String, Object> montarDados(Sala sala) {

        Map<String, Object> dados = new HashMap<>();

        dados.put("codigo", sala.getCodigo());
        dados.put("nome", sala.getNome());
        dados.put("bloco", sala.getBloco());
        dados.put("andar", sala.getAndar());
        dados.put("capacidade", sala.getCapacidade());
        dados.put("descricao", sala.getDescricao());

        return dados;
    }
}