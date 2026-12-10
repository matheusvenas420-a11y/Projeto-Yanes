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
            dados.put("beaconId", vincular(tx, documento, sala, beacon, autor));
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
            campos.put("beaconId", vincular(tx, documento, sala, beacon, autor));
            var depois = new HashMap<>(atual.getData());
            depois.putAll(campos);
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

    private String vincular(com.google.cloud.firestore.Transaction tx, DocumentReference salaRef,
            Sala sala, String beacon, String autor) throws InterruptedException, ExecutionException {
        if (sala.getBloco() == null || sala.getAndar() == null) throw Banco.invalido("Selecione bloco e andar.");
        var blocos = tx.get(firestore.collection("blocos").whereEqualTo("codigo", sala.getBloco())).get();
        if (blocos.isEmpty() || !(blocos.getDocuments().get(0).get("andares") instanceof List<?> andares)
                || !andares.contains(sala.getAndar().longValue())) {
            throw Banco.invalido("Selecione um bloco e um andar cadastrados.");
        }
        var dispositivos = firestore.collection("dispositivos");
        var atuais = tx.get(dispositivos.whereEqualTo("salaId", salaRef.getId())).get();
        DocumentSnapshot escolhido = null;
        if (beacon != null && !beacon.isBlank()) {
            var encontrados = tx.get(dispositivos.whereEqualTo("identificadorBLE", beacon)).get();
            if (encontrados.isEmpty()) throw Banco.invalido("Cadastre o beacon antes de associá-lo.");
            if (encontrados.size() != 1) throw Banco.conflito("Há identificadores BLE duplicados.");
            escolhido = encontrados.getDocuments().get(0);
            Banco.exigirAtivo(escolhido, "Beacon");
            String destino = escolhido.getString("salaId");
            if (destino != null && !destino.equals(salaRef.getId())) {
                throw Banco.conflito("Este beacon já está associado a outra sala.");
            }
            String bloco = escolhido.getString("bloco");
            Long andar = escolhido.getLong("andar");
            if (!(bloco == null && salaRef.getId().equals(destino))
                    && (!sala.getBloco().equals(bloco) || !Long.valueOf(sala.getAndar()).equals(andar))) {
                throw Banco.invalido("O beacon deve estar no mesmo bloco e andar da sala.");
            }
        }
        var localAnterior = atuais.isEmpty() ? null : tx.get(salaRef).get();
        for (var antigo : atuais) {
            if (escolhido != null && antigo.getId().equals(escolhido.getId())) continue;
            var dados = new HashMap<>(antigo.getData());
            dados.put("salaId", null);
            dados.putIfAbsent("bloco", localAnterior.getString("bloco"));
            dados.putIfAbsent("andar", localAnterior.getLong("andar"));
            tx.set(antigo.getReference(), dados);
            Banco.auditar(firestore, tx, antigo.getReference(), antigo.getData(), dados, "DESASSOCIACAO", autor);
        }
        if (escolhido == null) return null;
        var dados = new HashMap<>(escolhido.getData());
        dados.put("salaId", salaRef.getId());
        dados.put("bloco", sala.getBloco());
        dados.put("andar", sala.getAndar());
        tx.set(escolhido.getReference(), dados);
        Banco.auditar(firestore, tx, escolhido.getReference(), escolhido.getData(), dados, "ASSOCIACAO", autor);
        return escolhido.getId();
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
