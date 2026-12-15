package com.yanes.service;

import com.google.cloud.Timestamp;
import com.yanes.config.Autor;
import com.yanes.config.VerificadorToken.Identidade;
import com.yanes.repository.Banco;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Service;

@Service
public class UsuarioService {

    private static final String COLECAO = "usuarios";
    private final Banco banco;

    public UsuarioService(Banco banco) {
        this.banco = banco;
    }

    public Optional<String> autorizar(Identidade identidade, String adminInicial)
            throws InterruptedException, ExecutionException {
        var documento = banco.documento(COLECAO, identidade.uid());
        return banco.transacao(tx -> {
            var atual = tx.get(documento).get();
            if (atual.exists() && !Boolean.TRUE.equals(atual.getBoolean("ativo"))) {
                return Optional.empty();
            }

            String papelAtual = atual.exists() ? atual.getString("perfil") : null;
            String papel = "ADMIN".equals(papelAtual) || "CONSULTA".equals(papelAtual) || "PROFESSOR".equals(papelAtual)
                    ? papelAtual
                    : identidade.uid().equals(adminInicial) ? "ADMIN" : "PROFESSOR";
            String professorExistente = atual.exists() ? atual.getString("professorId") : null;
            boolean papelValido = "ADMIN".equals(papelAtual) || "CONSULTA".equals(papelAtual)
                    || "PROFESSOR".equals(papelAtual);
            if (atual.exists() && papelValido && professorExistente != null && !professorExistente.isBlank()) {
                return Optional.of(papel);
            }
            Timestamp criadoEm = atual.exists() && atual.getTimestamp("criadoEm") != null
                    ? atual.getTimestamp("criadoEm") : Timestamp.now();
            String nome = atual.exists() && atual.getString("nome") != null && !atual.getString("nome").isBlank()
                    ? atual.getString("nome") : nomePadrao(identidade);
            String email = atual.exists() && atual.getString("email") != null
                    ? atual.getString("email") : identidade.email();
            Map<String, Object> antes = atual.exists() ? atual.getData() : null;
            Map<String, Object> depois = dados(nome, email, papel, true, criadoEm);

            String professorId = professorExistente;
            if (professorId != null && !professorId.isBlank()) {
                depois.put("professorId", professorId);
            } else {
                professorId = identidade.uid();
                var professorRef = banco.documento("professores", professorId);
                var professorAtual = tx.get(professorRef).get();
                if (!professorAtual.exists()) {
                    Map<String, Object> professor = new LinkedHashMap<>();
                    professor.put("matricula", matriculaAutomatica(identidade.uid()));
                    professor.put("nome", nome);
                    professor.put("ativo", true);
                    professor.put("criadoEm", Timestamp.now());
                    banco.gravar(tx, professorRef, null, professor, "CADASTRO_AUTOMATICO", identidade.uid());
                }
                depois.put("professorId", professorId);
            }

            banco.gravar(tx, documento, antes, depois,
                    antes == null ? "CADASTRO_AUTOMATICO" : "ATUALIZACAO_AUTOMATICA", identidade.uid());
            return Optional.of(papel);
        });
    }

    private static String nomePadrao(Identidade identidade) {
        if (identidade.nome() != null && !identidade.nome().isBlank()) return identidade.nome().strip();
        if (identidade.email() != null && identidade.email().contains("@")) {
            return identidade.email().substring(0, identidade.email().indexOf('@'));
        }
        return "Professor";
    }

    private static String matriculaAutomatica(String uid) {
        String hash = UUID.nameUUIDFromBytes(uid.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .toString().replace("-", "").toUpperCase();
        return "AUTO-" + hash.substring(0, 25);
    }

    public List<Map<String, Object>> listar() throws InterruptedException, ExecutionException {
        return banco.consulta(COLECAO).get().get().getDocuments().stream().map(Banco::resposta).toList();
    }

    public Map<String, Object> consultar(String uid) throws InterruptedException, ExecutionException {
        return Banco.resposta(Banco.existente(banco.documento(COLECAO, uid).get().get(), "Usuário"));
    }

    public Map<String, Object> gravar(String uid, String nome, String email, String perfil, boolean ativo, String professorId)
            throws InterruptedException, ExecutionException {
        return gravar(uid, nome, email, perfil, ativo, professorId, false);
    }

    public Map<String, Object> criarPerfil(String uid, String nome, String email, String perfil, boolean ativo, String professorId)
            throws InterruptedException, ExecutionException {
        return gravar(uid, nome, email, perfil, ativo, professorId, true);
    }

    private Map<String, Object> gravar(String uid, String nome, String email, String perfil, boolean ativo,
            String professorId, boolean somenteCriar) throws InterruptedException, ExecutionException {
        if (uid.length() > 128 || uid.equals("IMPORTACAO_INICIAL") || uid.equals("SISTEMA")) {
            throw Banco.invalido("Informe o UID de uma conta do Firebase Authentication.");
        }
        String autor = Autor.atual();
        if (uid.equals(autor) && (!ativo || !podeAdministrar(perfil))) {
            throw Banco.conflito("Um administrador não pode retirar o próprio acesso administrativo.");
        }
        var documento = banco.documento(COLECAO, uid);
        return banco.transacao(tx -> {
            var atual = tx.get(documento).get();
            if (somenteCriar && atual.exists()) throw Banco.conflito("Esta conta já tem cadastro. Abra-a para editar.");
            Map<String, Object> antes = atual.exists() ? atual.getData() : null;
            Timestamp criadoEm = atual.exists() ? atual.getTimestamp("criadoEm") : Timestamp.now();
            var depois = dados(nome.strip(), email, perfil, ativo, criadoEm);
            if ("PROFESSOR".equals(perfil)) {
                var professor = banco.documento("professores", professorId);
                Banco.exigirAtivo(tx.get(professor).get(), "Professor");
                var contas = tx.get(banco.consulta(COLECAO).whereEqualTo("professorId", professorId)).get();
                if (contas.getDocuments().stream().anyMatch(conta -> !uid.equals(conta.getId()))) {
                    throw Banco.conflito("Este professor já possui uma conta vinculada.");
                }
                depois.put("professorId", professorId);
            }
            if (atual.exists() && Boolean.TRUE.equals(atual.getBoolean("ativo")) && "ADMIN".equals(atual.getString("perfil"))
                    && (!ativo || !perfil.equals("ADMIN"))) {
                var administradores = banco.consulta(COLECAO).whereEqualTo("perfil", "ADMIN");
                boolean outroAdmin = tx.get(administradores).get().getDocuments().stream()
                        .anyMatch(admin -> !admin.getId().equals(uid) && Boolean.TRUE.equals(admin.getBoolean("ativo")));
                if (!outroAdmin) {
                    throw Banco.conflito("Mantenha pelo menos um administrador ativo.");
                }
            }
            banco.gravar(tx, documento, antes, depois, antes == null ? "CADASTRO" : "EDICAO", autor);
            return Banco.resposta(uid, depois);
        });
    }

    public static boolean podeAdministrar(String perfil) {
        return "ADMIN".equals(perfil) || "CONSULTA".equals(perfil) || "PROFESSOR".equals(perfil);
    }

    private Map<String, Object> dados(String nome, String email, String perfil, boolean ativo, Timestamp criadoEm) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("nome", nome);
        dados.put("email", email);
        dados.put("perfil", perfil);
        dados.put("ativo", ativo);
        dados.put("criadoEm", criadoEm);
        dados.put("atualizadoEm", Timestamp.now());
        return dados;
    }
}
