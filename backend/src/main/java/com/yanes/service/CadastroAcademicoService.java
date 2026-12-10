package com.yanes.service;

import com.yanes.config.Autor;
import com.yanes.repository.AgendaConsultas;
import com.yanes.repository.Banco;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Service;

@Service
public class CadastroAcademicoService {

    private final Banco banco;

    public CadastroAcademicoService(Banco banco) {
        this.banco = banco;
    }

    public List<Map<String, Object>> listar(String colecao) throws InterruptedException, ExecutionException {
        return banco.consulta(colecao).get().get().getDocuments().stream().map(Banco::resposta).toList();
    }

    public Map<String, Object> consultar(String colecao, String id) throws InterruptedException, ExecutionException {
        return Banco.resposta(Banco.existente(banco.documento(colecao, id).get().get(), "Cadastro"));
    }

    public Map<String, Object> gravar(String colecao, String id, CadastroRequest dto)
            throws InterruptedException, ExecutionException {
        var campos = campos(colecao, dto);
        var documento = id == null ? banco.novo(colecao) : banco.documento(colecao, id);
        String autor = Autor.atual();
        return banco.transacao(tx -> {
            Map<String, Object> antes = id == null ? null : Banco.existente(tx.get(documento).get(), "Cadastro").getData();
            Map<String, Object> depois = antes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(antes);
            depois.putAll(campos);
            depois.putIfAbsent("ativo", true);
            String chave = colecao.equals("turnos") ? "nome" : "codigo";
            var iguais = banco.consulta(colecao).whereEqualTo(chave, depois.get(chave)).limit(2);
            if (tx.get(iguais).get().getDocuments().stream().anyMatch(item -> !item.getId().equals(documento.getId()))) {
                throw Banco.conflito("Já existe um cadastro com esse " + chave + ".");
            }
            if (colecao.equals("blocos") && antes != null) {
                if (!depois.get("codigo").equals(antes.get("codigo"))) throw Banco.conflito("O código do bloco é permanente.");
                var salas = tx.get(banco.consulta("salas").whereEqualTo("bloco", depois.get("codigo"))).get();
                for (var sala : salas) if (sala.getLong("andar") != null && !dto.andares().contains(sala.getLong("andar").intValue()))
                    throw Banco.conflito("Um andar removido ainda possui salas.");
                var beacons = tx.get(banco.consulta("dispositivos").whereEqualTo("bloco", depois.get("codigo"))).get();
                for (var beacon : beacons) if (beacon.getLong("andar") != null && !dto.andares().contains(beacon.getLong("andar").intValue()))
                    throw Banco.conflito("Um andar removido ainda possui beacons.");
            }
            if (colecao.equals("disciplinas")) Banco.exigirAtivo(tx.get(banco.documento("cursos", dto.cursoId())).get(), "Curso");
            if (colecao.equals("turmas")) {
                validarVinculos(tx, depois);
            }
            banco.gravar(tx, documento, antes, depois, antes == null ? "CADASTRO" : "EDICAO", autor);
            return Banco.resposta(documento.getId(), depois);
        });
    }

    public Map<String, Object> alterarStatus(String colecao, String id, boolean ativo)
            throws InterruptedException, ExecutionException {
        var documento = banco.documento(colecao, id);
        String autor = Autor.atual();
        return banco.transacao(tx -> {
            var atual = Banco.existente(tx.get(documento).get(), "Cadastro");
            if (Boolean.valueOf(ativo).equals(atual.getBoolean("ativo"))) {
                return Banco.resposta(atual);
            }
            if (ativo && colecao.equals("turmas")) {
                validarVinculos(tx, atual.getData());
            }
            if (!ativo) {
                switch (colecao) {
                    case "disciplinas" -> AgendaConsultas.bloquearDesativacao(documento.getFirestore(), tx, "disciplinaId", id);
                    case "turmas" -> AgendaConsultas.bloquearDesativacao(documento.getFirestore(), tx, "turmaId", id);
                    case "cursos", "turnos" -> {
                        String campo = colecao.equals("cursos") ? "cursoId" : "turnoId";
                        var turmas = banco.consulta("turmas").whereEqualTo(campo, id);
                        if (tx.get(turmas).get().getDocuments().stream().anyMatch(t -> Boolean.TRUE.equals(t.getBoolean("ativo")))) {
                            throw Banco.conflito("Desative ou transfira as turmas ativas antes de desativar este cadastro.");
                        }
                    }
                    default -> throw Banco.invalido("Cadastro desconhecido.");
                }
            }
            Map<String, Object> depois = new LinkedHashMap<>(atual.getData());
            depois.put("ativo", ativo);
            banco.gravar(tx, documento, atual.getData(), depois, ativo ? "ATIVACAO" : "DESATIVACAO", autor);
            return Banco.resposta(id, depois);
        });
    }

    private void validarVinculos(com.google.cloud.firestore.Transaction tx, Map<String, Object> dados)
            throws InterruptedException, ExecutionException {
        Banco.exigirAtivo(tx.get(banco.documento("cursos", (String) dados.get("cursoId"))).get(), "Curso");
        Banco.exigirAtivo(tx.get(banco.documento("turnos", (String) dados.get("turnoId"))).get(), "Turno");
    }

    private Map<String, Object> campos(String colecao, CadastroRequest dto) {
        Map<String, Object> campos = new HashMap<>();
        campos.put("nome", obrigatorio(dto.nome(), "nome"));
        if (colecao.equals("turnos")) {
            String inicio = horario(dto.horarioInicio());
            String fim = horario(dto.horarioFim());
            if (inicio.equals(fim)) {
                throw Banco.invalido("Os horários de início e fim do turno devem ser diferentes.");
            }
            campos.put("horarioInicio", inicio);
            campos.put("horarioFim", fim);
        } else {
            String codigo = obrigatorio(dto.codigo(), "codigo").toUpperCase(Locale.ROOT);
            if (codigo.length() > 30) {
                throw Banco.invalido("O código deve ter até 30 caracteres.");
            }
            campos.put("codigo", codigo);
        }
        if (colecao.equals("blocos")) {
            if (dto.andares() == null || dto.andares().isEmpty()) throw Banco.invalido("Informe os andares do bloco.");
            campos.put("andares", new java.util.ArrayList<>(dto.andares()));
        }
        if (colecao.equals("disciplinas")) campos.put("cursoId", Banco.idValido(dto.cursoId()));
        if (colecao.equals("turmas")) {
            campos.put("cursoId", Banco.idValido(dto.cursoId()));
            campos.put("turnoId", Banco.idValido(dto.turnoId()));
            if (dto.semestre() == null) {
                throw Banco.invalido("Informe o semestre da turma.");
            }
            campos.put("semestre", dto.semestre());
        }
        return campos;
    }

    private String obrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw Banco.invalido("Informe o campo " + campo + ".");
        }
        return valor.strip();
    }

    private String horario(String valor) {
        if (valor != null && valor.matches("[0-9]{2}:[0-9]{2}")) {
            try {
                return LocalTime.parse(valor).toString();
            } catch (DateTimeParseException ignorado) {
                // O formato pode estar correto mesmo quando o horário é impossível.
            }
        }
        throw Banco.invalido("Informe um horário válido no formato HH:mm.");
    }

    public record CadastroRequest(@Size(max = 30) String codigo, @Size(max = 100) String nome,
            String horarioInicio, String horarioFim, String cursoId, String turnoId, @Positive Integer semestre, java.util.Set<Integer> andares) {
    }
}
