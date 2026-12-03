package com.yanes.repository;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.Transaction;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class Banco {

    private final Firestore firestore;

    public Banco(Firestore firestore) {
        this.firestore = firestore;
    }

    public DocumentReference novo(String colecao) {
        return firestore.collection(colecao).document();
    }

    public DocumentReference documento(String colecao, String id) {
        return firestore.collection(colecao).document(idValido(id));
    }

    public Query consulta(String colecao) {
        return firestore.collection(colecao);
    }

    public <T> T transacao(Transaction.Function<T> operacao) throws InterruptedException, ExecutionException {
        return transacao(firestore, operacao);
    }

    public static <T> T transacao(Firestore firestore, Transaction.Function<T> operacao)
            throws InterruptedException, ExecutionException {
        try {
            return firestore.runTransaction(operacao).get();
        } catch (ExecutionException erro) {
            for (Throwable causa = erro.getCause(); causa != null; causa = causa.getCause()) {
                if (causa instanceof ResponseStatusException regra) {
                    throw regra;
                }
            }
            throw erro;
        }
    }

    public void gravar(Transaction transacao, DocumentReference documento, Map<String, Object> antes,
            Map<String, Object> depois, String acao, String usuario) {
        if (antes == null) {
            transacao.create(documento, depois);
        } else {
            transacao.set(documento, depois);
        }
        auditar(firestore, transacao, documento, antes, depois, acao, usuario);
    }

    public static void auditar(Firestore firestore, Transaction transacao, DocumentReference documento,
            Map<String, Object> antes, Map<String, Object> depois, String acao, String usuario) {
        Map<String, Object> evento = new LinkedHashMap<>();
        evento.put("usuarioId", usuario);
        evento.put("entidade", documento.getParent().getId());
        evento.put("entidadeId", documento.getId());
        evento.put("acao", acao);
        evento.put("dadosAnteriores", antes);
        evento.put("dadosNovos", depois);
        evento.put("dataHora", Timestamp.now());
        transacao.create(firestore.collection("historicoAlteracoes").document(), evento);
    }

    public static DocumentSnapshot existente(DocumentSnapshot documento, String entidade) {
        if (!documento.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, entidade + " não encontrado(a).");
        }
        return documento;
    }

    public static void exigirAtivo(DocumentSnapshot documento, String entidade) {
        existente(documento, entidade);
        if (!Boolean.TRUE.equals(documento.getBoolean("ativo"))) {
            throw conflito(entidade + " está inativo(a).");
        }
    }

    public static ResponseStatusException conflito(String mensagem) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensagem);
    }

    public static ResponseStatusException invalido(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }

    public static String idValido(String id) {
        if (id == null || id.isBlank() || id.contains("/") || id.equals(".") || id.equals("..")
                || id.matches("(?s)__.*__") || id.getBytes(StandardCharsets.UTF_8).length > 1500) {
            throw invalido("ID de documento inválido.");
        }
        return id;
    }

    public static Map<String, Object> resposta(String id, Map<String, Object> dados) {
        Map<String, Object> resposta = new LinkedHashMap<>();
        dados.forEach((campo, valor) -> resposta.put(campo, json(valor)));
        resposta.put("id", id);
        return resposta;
    }

    public static Map<String, Object> resposta(DocumentSnapshot documento) {
        return resposta(documento.getId(), documento.getData());
    }

    private static Object json(Object valor) {
        if (valor instanceof Timestamp data) {
            return data.toString();
        }
        if (valor instanceof Map<?, ?> mapa) {
            Map<String, Object> resultado = new LinkedHashMap<>();
            mapa.forEach((chave, item) -> resultado.put(chave.toString(), json(item)));
            return resultado;
        }
        if (valor instanceof List<?> lista) {
            return lista.stream().map(Banco::json).toList();
        }
        return valor;
    }

    public static Timestamp timestamp(Instant instante) {
        try {
            return Timestamp.ofTimeSecondsAndNanos(instante.getEpochSecond(), instante.getNano() / 1_000 * 1_000);
        } catch (IllegalArgumentException erro) {
            throw invalido("A data está fora do intervalo suportado pelo banco.");
        }
    }
}
