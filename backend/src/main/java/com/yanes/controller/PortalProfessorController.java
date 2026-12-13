package com.yanes.controller;

import com.yanes.repository.Banco;
import com.yanes.service.AulaService;
import com.yanes.service.AulaService.AulaRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ExecutionException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/portal-professor")
public class PortalProfessorController {
    private final Banco banco;
    private final AulaService aulas;

    public PortalProfessorController(Banco banco, AulaService aulas) {
        this.banco = banco;
        this.aulas = aulas;
    }

    @GetMapping("/catalogos")
    public Map<String, List<Map<String, Object>>> catalogos() throws InterruptedException, ExecutionException {
        aulas.professorDoPortal();
        var dados = new LinkedHashMap<String, List<Map<String, Object>>>();
        for (String tipo : List.of("cursos", "turmas", "turnos", "disciplinas", "blocos", "salas")) {
            dados.put(tipo, banco.consulta(tipo).get().get().getDocuments().stream().map(Banco::resposta).toList());
        }
        return dados;
    }

    @GetMapping("/aulas")
    public List<Map<String, Object>> listar() throws InterruptedException, ExecutionException {
        return aulas.listar(null, aulas.professorDoPortal(), null, null);
    }

    @PostMapping("/aulas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> cadastrar(@Valid @RequestBody Aula dto) throws InterruptedException, ExecutionException {
        return gravar(null, dto);
    }

    @PutMapping("/aulas/{id}")
    public Map<String, Object> editar(@PathVariable String id, @Valid @RequestBody Aula dto)
            throws InterruptedException, ExecutionException {
        return gravar(id, dto);
    }

    private Map<String, Object> gravar(String id, Aula dto) throws InterruptedException, ExecutionException {
        return aulas.gravarProfessor(id, new AulaRequest(dto.salaId(), aulas.professorDoPortal(), dto.disciplinaId(),
                dto.turmaId(), dto.inicio(), dto.fim(), dto.observacao()));
    }

    @PostMapping("/aulas/exclusao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@Valid @RequestBody Exclusao dto) throws InterruptedException, ExecutionException {
        aulas.excluirDoProfessor(dto.ids());
    }

    public record Aula(@NotBlank String salaId, @NotBlank String disciplinaId, @NotBlank String turmaId,
            @NotNull OffsetDateTime inicio, @NotNull OffsetDateTime fim, @Size(max = 500) String observacao) {}
    public record Exclusao(@NotEmpty @Size(max = 50) List<@NotBlank String> ids) {}
}
