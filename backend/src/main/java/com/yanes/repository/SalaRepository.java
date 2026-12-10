package com.yanes.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.yanes.model.Sala;
import com.yanes.config.Autor;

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
    private final Firestore firestore;

    public SalaRepository(Firestore firestore) {
        this.firestore = firestore;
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

        DocumentSnapshot documento = colecao.document(Banco.idValido(id)).get().get();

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

    public Sala cadastrar(Sala sala, String beacon)
            throws InterruptedException, ExecutionException {

        DocumentReference documento = colecao.document();

        Map<String, Object> dados = montarDados(sala);

        dados.put("ativo", sala.getAtivo());
        dados.put("criadoEm", sala.getCriadoEm());

        String autor = Autor.atual();
        Banco.transacao(firestore, tx -> {
            verificarCodigo(tx, sala.getCodigo(), documento.getId());
            vincular(tx, documento, sala, beacon, autor);
            tx.create(documento, dados);
            Banco.auditar(firestore, tx, documento, null, dados, "CADASTRO", autor);
            return null;
        });

        sala.setId(documento.getId());

        return sala;
    }

    public Sala atualizar(Sala sala, String beacon)
            throws InterruptedException, ExecutionException {

        DocumentReference documento = colecao.document(Banco.idValido(sala.getId()));
        String autor = Autor.atual();
        return Banco.transacao(firestore, tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Sala");
            verificarCodigo(tx, sala.getCodigo(), documento.getId());
            var campos = montarDados(sala);
            var depois = new HashMap<>(atual.getData());
            depois.putAll(campos);
            vincular(tx, documento, sala, beacon, autor);
            tx.update(documento, campos);
            Banco.auditar(firestore, tx, documento, atual.getData(), depois, "EDICAO", autor);
            Sala resultado = atual.toObject(Sala.class);
            resultado.setId(documento.getId());
            resultado.setCodigo(sala.getCodigo());
            resultado.setNome(sala.getNome());
            resultado.setBloco(sala.getBloco());
            resultado.setAndar(sala.getAndar());
            resultado.setCapacidade(sala.getCapacidade());
            resultado.setDescricao(sala.getDescricao());
            return resultado;
        });
    }

    private void vincular(com.google.cloud.firestore.Transaction tx, DocumentReference salaRef, Sala sala, String beacon, String autor) throws InterruptedException, ExecutionException {
        var blocos = tx.get(firestore.collection("blocos").whereEqualTo("codigo", sala.getBloco())).get();
        if (blocos.isEmpty() || sala.getAndar() == null || !((List<?>) blocos.getDocuments().get(0).get("andares")).contains(sala.getAndar().longValue()))
            throw Banco.invalido("Selecione um bloco e um andar cadastrados.");
        var dispositivos = firestore.collection("dispositivos");
        var atuais = tx.get(dispositivos.whereEqualTo("salaId", salaRef.getId()).whereEqualTo("ativo", true)).get();
        if (beacon == null && !atuais.isEmpty()) return;
        if (beacon == null || !beacon.matches("YANES-[A-Z0-9][A-Z0-9:_-]{0,57}")) throw Banco.invalido("Informe o nome BLE anunciado, por exemplo YANES-0001.");
        var iguais = tx.get(dispositivos.whereEqualTo("identificadorBLE", beacon)).get();
        var ref = iguais.isEmpty() ? dispositivos.document() : iguais.getDocuments().get(0).getReference();
        if (!iguais.isEmpty() && Boolean.TRUE.equals(iguais.getDocuments().get(0).getBoolean("ativo"))) {
            if (salaRef.getId().equals(iguais.getDocuments().get(0).getString("salaId"))) return;
            throw Banco.conflito("Beacon ativo em outra sala.");
        }
        for (var antigo : atuais) {
            tx.update(antigo.getReference(), "ativo", false);
        }
        var dados = iguais.isEmpty() ? new HashMap<String,Object>() : new HashMap<>(iguais.getDocuments().get(0).getData());
        dados.put("identificadorBLE", beacon);
        dados.put("salaId", salaRef.getId());
        dados.put("ativo", true);
        dados.putIfAbsent("modelo", "BLE");
        dados.putIfAbsent("criadoEm", com.google.cloud.Timestamp.now());
        tx.set(ref, dados);
        Banco.auditar(firestore, tx, ref, iguais.isEmpty() ? null : iguais.getDocuments().get(0).getData(), dados, "ASSOCIACAO", autor);
    }

    public Sala alterarStatus(String id, Boolean ativo)
            throws InterruptedException, ExecutionException {

        var documento = colecao.document(Banco.idValido(id));
        String autor = Autor.atual();
        return Banco.transacao(firestore, tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Sala");
            Sala sala = atual.toObject(Sala.class);
            sala.setId(id);
            if (ativo.equals(sala.getAtivo())) {
                return sala;
            }
            if (ativo && tx.get(firestore.collection("dispositivos").whereEqualTo("salaId", id).whereEqualTo("ativo", true)).get().isEmpty()) throw Banco.conflito("Associe um beacon antes de ativar a sala.");
            if (!ativo) {
                AgendaConsultas.bloquearDesativacao(firestore, tx, "salaId", id);
            }
            var depois = new HashMap<>(atual.getData());
            depois.put("ativo", ativo);
            tx.update(documento, "ativo", ativo);
            Banco.auditar(firestore, tx, documento, atual.getData(), depois, ativo ? "ATIVACAO" : "DESATIVACAO", autor);
            sala.setAtivo(ativo);
            return sala;
        });
    }

    private void verificarCodigo(com.google.cloud.firestore.Transaction tx, String codigo, String id)
            throws InterruptedException, ExecutionException {
        var iguais = tx.get(colecao.whereEqualTo("codigo", codigo).limit(2)).get();
        if (iguais.getDocuments().stream().anyMatch(documento -> !documento.getId().equals(id))) {
            throw Banco.conflito("Já existe uma sala com esse código.");
        }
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
