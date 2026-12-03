package com.yanes.repository;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.Transaction;
import com.yanes.model.Professor;
import com.yanes.config.Autor;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Repository;

@Repository
public class ProfessorRepository {

    public enum StatusGravacao {
        SALVO, INEXISTENTE, MATRICULA_DUPLICADA
    }

    public record Gravacao(StatusGravacao status, Professor professor) {
    }

    private final Firestore firestore;
    private final CollectionReference professores;

    public ProfessorRepository(Firestore firestore) {
        this.firestore = firestore;
        this.professores = firestore.collection("professores");
    }

    public List<Professor> listarTodos() throws InterruptedException, ExecutionException {
        return professores.get().get().getDocuments().stream().map(this::paraProfessor).toList();
    }

    public Optional<Professor> buscarPorId(String id) throws InterruptedException, ExecutionException {
        DocumentSnapshot documento = professores.document(Banco.idValido(id)).get().get();
        return documento.exists() ? Optional.of(paraProfessor(documento)) : Optional.empty();
    }

    public Optional<Professor> buscarPorMatricula(String matricula) throws InterruptedException, ExecutionException {
        return porMatricula(matricula).limit(1).get().get().getDocuments().stream()
                .findFirst().map(this::paraProfessor);
    }

    public Gravacao cadastrar(String matricula, String nome) throws InterruptedException, ExecutionException {
        DocumentReference documento = professores.document();
        Timestamp criadoEm = Timestamp.now();
        String autor = Autor.atual();

        return firestore.runTransaction(transacao -> {
            if (matriculaEmUso(transacao, matricula, documento.getId())) {
                return new Gravacao(StatusGravacao.MATRICULA_DUPLICADA, null);
            }

            var dados = Map.<String, Object>of("matricula", matricula, "nome", nome, "ativo", true, "criadoEm", criadoEm);
            transacao.create(documento, dados);
            Banco.auditar(firestore, transacao, documento, null, dados, "CADASTRO", autor);
            return new Gravacao(StatusGravacao.SALVO,
                    new Professor(documento.getId(), matricula, nome, true, criadoEm));
        }).get();
    }

    public Gravacao atualizar(String id, String matricula, String nome) throws InterruptedException, ExecutionException {
        DocumentReference documento = professores.document(Banco.idValido(id));
        String autor = Autor.atual();

        return firestore.runTransaction(transacao -> {
            DocumentSnapshot atual = transacao.get(documento).get();
            if (!atual.exists()) {
                return new Gravacao(StatusGravacao.INEXISTENTE, null);
            }
            if (matriculaEmUso(transacao, matricula, id)) {
                return new Gravacao(StatusGravacao.MATRICULA_DUPLICADA, null);
            }

            Professor professor = paraProfessor(atual);
            var campos = Map.<String, Object>of("matricula", matricula, "nome", nome);
            var depois = new LinkedHashMap<>(atual.getData());
            depois.putAll(campos);
            transacao.update(documento, campos);
            Banco.auditar(firestore, transacao, documento, atual.getData(), depois, "EDICAO", autor);
            return new Gravacao(StatusGravacao.SALVO,
                    new Professor(id, matricula, nome, professor.ativo(), professor.criadoEm()));
        }).get();
    }

    public Optional<Professor> alterarStatus(String id, boolean ativo) throws InterruptedException, ExecutionException {
        DocumentReference documento = professores.document(Banco.idValido(id));
        String autor = Autor.atual();

        return Banco.transacao(firestore, transacao -> {
            DocumentSnapshot atual = transacao.get(documento).get();
            if (!atual.exists()) {
                return Optional.<Professor>empty();
            }

            Professor professor = paraProfessor(atual);
            if (professor.ativo() == ativo) {
                return Optional.of(professor);
            }

            if (!ativo) {
                AgendaConsultas.bloquearDesativacao(firestore, transacao, "professorId", id);
            }
            var depois = new LinkedHashMap<>(atual.getData());
            depois.put("ativo", ativo);
            transacao.update(documento, "ativo", ativo);
            Banco.auditar(firestore, transacao, documento, atual.getData(), depois, ativo ? "ATIVACAO" : "DESATIVACAO", autor);
            return Optional.of(new Professor(id, professor.matricula(), professor.nome(), ativo, professor.criadoEm()));
        });
    }

    private boolean matriculaEmUso(Transaction transacao, String matricula, String id)
            throws InterruptedException, ExecutionException {
        return transacao.get(porMatricula(matricula).limit(2)).get().getDocuments().stream()
                .anyMatch(documento -> !documento.getId().equals(id));
    }

    private Query porMatricula(String matricula) {
        return professores.whereEqualTo("matricula", matricula);
    }

    private Professor paraProfessor(DocumentSnapshot documento) {
        return new Professor(documento.getId(), documento.getString("matricula"), documento.getString("nome"),
                Boolean.TRUE.equals(documento.getBoolean("ativo")), documento.getTimestamp("criadoEm"));
    }
}
