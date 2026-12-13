package com.yanes.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Transaction;
import com.yanes.config.Autor;
import com.yanes.repository.AgendaConsultas;
import com.yanes.repository.Banco;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Service;

@Service
public class AulaService {

    private static final String AULAS = "aulas";
    private static final Map<String, String> RECURSOS = Map.of(
            "salaId", "sala", "professorId", "professor", "turmaId", "turma");
    private static final Comparator<DocumentSnapshot> POR_INICIO = Comparator
            .comparing((DocumentSnapshot aula) -> aula.getTimestamp("inicio"), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(DocumentSnapshot::getId);

    private final Banco banco;

    public AulaService(Banco banco) {
        this.banco = banco;
    }

    public List<Map<String, Object>> listar(String salaId, String professorId, String turmaId, String status)
            throws InterruptedException, ExecutionException {
        String estado = status == null ? null : status.strip().toUpperCase(Locale.ROOT);
        if (estado != null && !estado.equals("AGENDADA") && !estado.equals("CANCELADA")) {
            throw Banco.invalido("Use o status AGENDADA ou CANCELADA.");
        }
        var consulta = banco.consulta(AULAS);
        if (salaId != null) {
            consulta = consulta.whereEqualTo("salaId", Banco.idValido(salaId));
        } else if (professorId != null) {
            consulta = consulta.whereEqualTo("professorId", Banco.idValido(professorId));
        } else if (turmaId != null) {
            consulta = consulta.whereEqualTo("turmaId", Banco.idValido(turmaId));
        }
        return consulta.get().get().getDocuments().stream()
                .filter(aula -> professorId == null || professorId.equals(aula.getString("professorId")))
                .filter(aula -> turmaId == null || turmaId.equals(aula.getString("turmaId")))
                .filter(aula -> estado == null || estado.equals(aula.getString("status")))
                .sorted(POR_INICIO).map(Banco::resposta).toList();
    }

    public Map<String, Object> consultar(String id) throws InterruptedException, ExecutionException {
        return Banco.resposta(Banco.existente(banco.documento(AULAS, id).get().get(), "Aula"));
    }

    public Map<String, Object> gravar(String id, AulaRequest dto) throws InterruptedException, ExecutionException {
        return gravar(id, dto, null);
    }

    public Map<String, Object> gravarProfessor(String id, AulaRequest dto) throws InterruptedException, ExecutionException {
        return gravar(id, dto, Autor.atual());
    }

    private Map<String, Object> gravar(String id, AulaRequest dto, String uid) throws InterruptedException, ExecutionException {
        Timestamp inicio = Banco.timestamp(dto.inicio().toInstant());
        Timestamp fim = Banco.timestamp(dto.fim().toInstant());
        if (inicio.compareTo(fim) >= 0) {
            throw Banco.invalido("O início da aula deve ser anterior ao fim.");
        }
        var documento = id == null ? banco.novo(AULAS) : banco.documento(AULAS, id);
        var sala = banco.documento("salas", dto.salaId());
        var professor = banco.documento("professores", dto.professorId());
        var disciplina = banco.documento("disciplinas", dto.disciplinaId());
        var turma = banco.documento("turmas", dto.turmaId());
        String autor = Autor.atual();

        return banco.transacao(tx -> {
            if (uid != null && !dto.professorId().equals(professorDoPortal(tx, uid))) throw acessoProfessor();
            Map<String, Object> antes = null;
            if (id != null) {
                var atual = Banco.existente(tx.get(documento).get(), "Aula");
                if (uid != null && !dto.professorId().equals(atual.getString("professorId"))) throw acessoProfessor();
                if (!AgendaConsultas.agendada(atual)) {
                    throw Banco.conflito("A aula está cancelada.");
                }
                antes = atual.getData();
            }
            Banco.exigirAtivo(tx.get(sala).get(), "Sala");
            Banco.exigirAtivo(tx.get(professor).get(), "Professor");
            var materia = tx.get(disciplina).get();
            Banco.exigirAtivo(materia, "Disciplina");
            var dadosTurma = tx.get(turma).get();
            Banco.exigirAtivo(dadosTurma, "Turma");
            if (!dadosTurma.getString("cursoId").equals(materia.getString("cursoId"))) throw Banco.invalido("Associe a matéria ao curso da turma.");
            Banco.exigirAtivo(tx.get(banco.documento("cursos", dadosTurma.getString("cursoId"))).get(), "Curso da turma");
            Banco.exigirAtivo(tx.get(banco.documento("turnos", dadosTurma.getString("turnoId"))).get(), "Turno da turma");

            Map<String, Object> depois = antes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(antes);
            depois.put("salaId", dto.salaId());
            depois.put("professorId", dto.professorId());
            depois.put("disciplinaId", dto.disciplinaId());
            depois.put("turmaId", dto.turmaId());
            depois.put("inicio", inicio);
            depois.put("fim", fim);
            depois.put("observacao", dto.observacao());
            depois.put("status", "AGENDADA");
            Timestamp agora = Timestamp.now();
            if (antes == null) {
                depois.put("criadoPor", autor);
                depois.put("criadoEm", agora);
            }
            depois.put("atualizadoEm", agora);
            verificarConflitos(tx, documento.getId(), depois, inicio, fim);
            banco.gravar(tx, documento, antes, depois, antes == null ? "CADASTRO" : "EDICAO", autor);
            return Banco.resposta(documento.getId(), depois);
        });
    }

    public String professorDoPortal() throws InterruptedException, ExecutionException {
        String uid = Autor.atual();
        return banco.transacao(tx -> professorDoPortal(tx, uid));
    }

    private String professorDoPortal(Transaction tx, String uid) throws InterruptedException, ExecutionException {
        var conta = tx.get(banco.documento("usuarios", uid)).get();
        String professor = conta.getString("professorId");
        if (!Boolean.TRUE.equals(conta.getBoolean("ativo")) || !"PROFESSOR".equals(conta.getString("perfil"))
                || professor == null) throw acessoProfessor();
        Banco.exigirAtivo(tx.get(banco.documento("professores", professor)).get(), "Professor");
        return professor;
    }

    public void excluirDoProfessor(List<String> ids) throws InterruptedException, ExecutionException {
        String uid = Autor.atual();
        banco.transacao(tx -> {
            String professor = professorDoPortal(tx, uid);
            var selecionadas = new java.util.ArrayList<DocumentSnapshot>();
            for (String id : new java.util.LinkedHashSet<>(ids)) {
                var atual = Banco.existente(tx.get(banco.documento(AULAS, id)).get(), "Aula");
                if (!professor.equals(atual.getString("professorId"))) throw acessoProfessor();
                selecionadas.add(atual);
            }
            for (var atual : selecionadas) {
                var ref = atual.getReference();
                tx.delete(ref);
                Banco.auditar(ref.getFirestore(), tx, ref, atual.getData(), null, "EXCLUSAO", uid);
            }
            return null;
        });
    }

    private static org.springframework.web.server.ResponseStatusException acessoProfessor() {
        return new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Esta operação exige o vínculo com o professor da aula.");
    }

    public Map<String, Object> cancelar(String id, String motivo) throws InterruptedException, ExecutionException {
        var documento = banco.documento(AULAS, id);
        String autor = Autor.atual();
        return banco.transacao(tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Aula");
            if ("CANCELADA".equals(atual.getString("status"))) {
                return Banco.resposta(atual);
            }
            Map<String, Object> depois = new LinkedHashMap<>(atual.getData());
            depois.put("status", "CANCELADA");
            depois.put("motivoCancelamento", motivo);
            depois.put("atualizadoEm", Timestamp.now());
            banco.gravar(tx, documento, atual.getData(), depois, "CANCELAMENTO", autor);
            return Banco.resposta(id, depois);
        });
    }

    public Agenda agendaDaSala(String salaId) throws InterruptedException, ExecutionException {
        Timestamp agora = Banco.timestamp(Instant.now());
        var documentos = banco.consulta(AULAS).whereEqualTo("salaId", salaId).get().get().getDocuments().stream()
                .filter(AgendaConsultas::agendada)
                .filter(aula -> aula.getTimestamp("inicio") != null && aula.getTimestamp("fim") != null)
                .filter(aula -> aula.getTimestamp("fim").compareTo(agora) > 0)
                .sorted(POR_INICIO).toList();
        var atual = documentos.stream().filter(aula -> aula.getTimestamp("inicio").compareTo(agora) <= 0)
                .findFirst();
        List<AulaPublica> proximas = new ArrayList<>();
        Map<String, Referencia> nomes = new LinkedHashMap<>();
        for (var documento : documentos.stream().filter(aula -> aula.getTimestamp("inicio").compareTo(agora) > 0).limit(10).toList()) {
            proximas.add(publica(documento, nomes));
        }
        AulaPublica aulaAtual = atual.isPresent() ? publica(atual.get(), nomes) : null;
        return new Agenda(salaId, aulaAtual == null, aulaAtual, proximas);
    }

    private void verificarConflitos(Transaction tx, String id, Map<String, Object> dados, Timestamp inicio, Timestamp fim)
            throws InterruptedException, ExecutionException {
        for (String campo : List.of("salaId", "professorId", "turmaId")) {
            var consulta = banco.consulta(AULAS).whereEqualTo(campo, dados.get(campo));
            boolean conflito = tx.get(consulta).get().getDocuments().stream()
                    .filter(aula -> !id.equals(aula.getId()) && AgendaConsultas.agendada(aula))
                    .anyMatch(aula -> sobrepoe(aula, inicio, fim));
            if (conflito) {
                throw Banco.conflito("Já existe aula nesse horário para " + RECURSOS.get(campo) + ".");
            }
        }
    }

    private boolean sobrepoe(DocumentSnapshot aula, Timestamp inicio, Timestamp fim) {
        Timestamp outroInicio = aula.getTimestamp("inicio");
        Timestamp outroFim = aula.getTimestamp("fim");
        return outroInicio != null && outroFim != null && outroInicio.compareTo(fim) < 0 && outroFim.compareTo(inicio) > 0;
    }

    private AulaPublica publica(DocumentSnapshot aula, Map<String, Referencia> nomes)
            throws InterruptedException, ExecutionException {
        return new AulaPublica(aula.getId(), aula.getTimestamp("inicio").toString(), aula.getTimestamp("fim").toString(),
                aula.getTimestamp("atualizadoEm") == null ? null : aula.getTimestamp("atualizadoEm").toString(),
                referencia("professores", aula.getString("professorId"), nomes),
                referencia("disciplinas", aula.getString("disciplinaId"), nomes),
                referencia("turmas", aula.getString("turmaId"), nomes));
    }

    private Referencia referencia(String colecao, String id, Map<String, Referencia> nomes)
            throws InterruptedException, ExecutionException {
        if (id == null) {
            return null;
        }
        String chave = colecao + "/" + id;
        if (!nomes.containsKey(chave)) {
            var documento = banco.documento(colecao, id).get().get();
            nomes.put(chave, new Referencia(id, documento.getString("nome")));
        }
        return nomes.get(chave);
    }

    public record AulaRequest(@NotBlank String salaId, @NotBlank String professorId, @NotBlank String disciplinaId,
            @NotBlank String turmaId, @NotNull OffsetDateTime inicio, @NotNull OffsetDateTime fim,
            @Size(max = 500) String observacao) {
    }

    public record Referencia(String id, String nome) {
    }

    public record AulaPublica(String id, String inicio, String fim, String atualizadoEm,
            Referencia professor, Referencia disciplina, Referencia turma) {
    }

    public record Agenda(String salaId, boolean disponivel, AulaPublica aulaAtual, List<AulaPublica> proximasAulas) {
    }
}
