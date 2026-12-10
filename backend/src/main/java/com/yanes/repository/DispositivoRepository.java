package com.yanes.repository;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.Transaction;
import com.yanes.config.Autor;
import com.yanes.model.Dispositivo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Repository;

@Repository
public class DispositivoRepository {

    public enum StatusCadastro {
        CADASTRADO, SALA_INEXISTENTE, SALA_INATIVA, IDENTIFICADOR_DUPLICADO, SALA_COM_DISPOSITIVO
    }

    public record Cadastro(StatusCadastro status, Dispositivo dispositivo) {
    }

    private final Firestore firestore;
    private final CollectionReference dispositivos;
    private final CollectionReference salas;

    public DispositivoRepository(Firestore firestore) {
        this.firestore = firestore;
        this.dispositivos = firestore.collection("dispositivos");
        this.salas = firestore.collection("salas");
    }

    public Cadastro cadastrar(String identificadorBLE, String modelo, String salaId, String descricao)
            throws InterruptedException, ExecutionException {

        DocumentReference documento = dispositivos.document();
        Timestamp criadoEm = Timestamp.now();
        Query mesmoIdentificador = porIdentificador(identificadorBLE);
        String autor = Autor.atual();

        StatusCadastro status = firestore.runTransaction(transacao -> {
            DocumentSnapshot sala = transacao.get(salas.document(salaId)).get();

            if (!sala.exists()) {
                return StatusCadastro.SALA_INEXISTENTE;
            }
            if (!Boolean.TRUE.equals(sala.getBoolean("ativo"))) {
                return StatusCadastro.SALA_INATIVA;
            }
            if (!transacao.get(mesmoIdentificador).get().isEmpty()) {
                return StatusCadastro.IDENTIFICADOR_DUPLICADO;
            }
            if (salaOcupada(transacao, salaId, documento.getId())) {
                return StatusCadastro.SALA_COM_DISPOSITIVO;
            }

            Map<String, Object> dados = new HashMap<>();
            dados.put("identificadorBLE", identificadorBLE);
            dados.put("modelo", modelo);
            dados.put("salaId", salaId);
            dados.put("ativo", true);
            dados.put("descricao", descricao);
            dados.put("criadoEm", criadoEm);
            dados.put("bloco", sala.getString("bloco"));
            dados.put("andar", sala.getLong("andar"));
            transacao.update(sala.getReference(), "beaconId", documento.getId());
            transacao.create(documento, dados);
            Banco.auditar(firestore, transacao, documento, null, dados, "CADASTRO", autor);
            return StatusCadastro.CADASTRADO;
        }).get();

        Dispositivo dispositivo = status == StatusCadastro.CADASTRADO
                ? new Dispositivo(documento.getId(), identificadorBLE, modelo, salaId, true, descricao, criadoEm)
                : null;
        return new Cadastro(status, dispositivo);
    }

    public Optional<Dispositivo> buscarPorIdentificador(String identificadorBLE)
            throws InterruptedException, ExecutionException {

        QuerySnapshot resultado = porIdentificador(identificadorBLE).get().get();
        return resultado.getDocuments().stream().findFirst().map(this::paraDispositivo);
    }

    public List<Dispositivo> listar() throws InterruptedException, ExecutionException {
        return dispositivos.get().get().getDocuments().stream().map(this::paraDispositivo).toList();
    }

    public Dispositivo buscarPorId(String id) throws InterruptedException, ExecutionException {
        return paraDispositivo(Banco.existente(dispositivos.document(Banco.idValido(id)).get().get(), "Dispositivo"));
    }

    public Dispositivo editar(String id, String modelo, String salaId, String descricao)
            throws InterruptedException, ExecutionException {
        var documento = dispositivos.document(Banco.idValido(id));
        String autor = Autor.atual();
        return Banco.transacao(firestore, tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Dispositivo");
            Dispositivo dispositivo = paraDispositivo(atual);
            var sala = tx.get(salas.document(salaId)).get();
            Banco.existente(sala, "Sala");
            if (!salaId.equals(dispositivo.salaId())) throw Banco.conflito("Gerencie a associação no cadastro da sala.");
            if (dispositivo.ativo()) {
                validarVinculo(tx, sala, id);
            }
            Map<String, Object> depois = new HashMap<>(atual.getData());
            depois.put("modelo", modelo);
            depois.put("salaId", salaId);
            depois.put("descricao", descricao);
            tx.set(documento, depois);
            Banco.auditar(firestore, tx, documento, atual.getData(), depois, "EDICAO", autor);
            return new Dispositivo(id, dispositivo.identificadorBLE(), modelo, salaId, dispositivo.ativo(),
                    descricao, dispositivo.criadoEm());
        });
    }

    public Dispositivo alterarStatus(String id, boolean ativo) throws InterruptedException, ExecutionException {
        var documento = dispositivos.document(Banco.idValido(id));
        String autor = Autor.atual();
        return Banco.transacao(firestore, tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Dispositivo");
            Dispositivo dispositivo = paraDispositivo(atual);
            if (dispositivo.ativo() == ativo) {
                return dispositivo;
            }
            if (!ativo && dispositivo.salaId() != null) throw Banco.conflito("Remova a associação no cadastro da sala.");
            if (ativo && dispositivo.salaId() != null) {
                validarVinculo(tx, tx.get(salas.document(Banco.idValido(dispositivo.salaId()))).get(), id);
            }
            if (ativo && dispositivo.salaId() != null) tx.update(salas.document(dispositivo.salaId()), "beaconId", id);
            Map<String, Object> depois = new HashMap<>(atual.getData());
            depois.put("ativo", ativo);
            tx.update(documento, "ativo", ativo);
            Banco.auditar(firestore, tx, documento, atual.getData(), depois, ativo ? "ATIVACAO" : "DESATIVACAO", autor);
            return new Dispositivo(id, dispositivo.identificadorBLE(), dispositivo.modelo(), dispositivo.salaId(), ativo,
                    dispositivo.descricao(), dispositivo.criadoEm());
        });
    }

    private void validarVinculo(Transaction tx, DocumentSnapshot sala, String id)
            throws InterruptedException, ExecutionException {
        Banco.exigirAtivo(sala, "Sala");
        if (salaOcupada(tx, sala.getId(), id)) {
            throw Banco.conflito("A sala já possui um dispositivo ativo.");
        }
    }

    private boolean salaOcupada(Transaction tx, String salaId, String id)
            throws InterruptedException, ExecutionException {
        Query ativos = dispositivos.whereEqualTo("salaId", salaId).limit(2);
        return tx.get(ativos).get().getDocuments().stream().anyMatch(d -> !id.equals(d.getId()));
    }

    private Dispositivo paraDispositivo(DocumentSnapshot documento) {
        return new Dispositivo(
                documento.getId(),
                documento.getString("identificadorBLE"),
                documento.getString("modelo"),
                documento.getString("salaId"),
                Boolean.TRUE.equals(documento.getBoolean("ativo")),
                documento.getString("descricao"),
                documento.getTimestamp("criadoEm")
        );
    }

    private Query porIdentificador(String identificadorBLE) {
        return dispositivos.whereEqualTo("identificadorBLE", identificadorBLE).limit(1);
    }
}
