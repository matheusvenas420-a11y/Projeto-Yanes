package com.yanes.controller;

import com.yanes.service.AulaService;
import com.yanes.service.AulaService.Agenda;
import com.yanes.service.AulaService.AulaRequest;
import com.yanes.service.SalaService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AulaController {

    private final AulaService aulas;
    private final SalaService salas;

    public AulaController(AulaService aulas, SalaService salas) {
        this.aulas = aulas;
        this.salas = salas;
    }

    @GetMapping("/aulas")
    public List<Map<String, Object>> listar(@RequestParam(required = false) String salaId,
            @RequestParam(required = false) String professorId, @RequestParam(required = false) String turmaId,
            @RequestParam(required = false) String status) throws InterruptedException, ExecutionException {
        return aulas.listar(salaId, professorId, turmaId, status);
    }

    @GetMapping("/aulas/{id}")
    public Map<String, Object> consultar(@PathVariable String id) throws InterruptedException, ExecutionException {
        return aulas.consultar(id);
    }

    @PostMapping("/aulas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> cadastrar(@Valid @RequestBody AulaRequest dto) throws InterruptedException, ExecutionException {
        return aulas.gravar(null, dto);
    }

    @PutMapping("/aulas/{id}")
    public Map<String, Object> editar(@PathVariable String id, @Valid @RequestBody AulaRequest dto)
            throws InterruptedException, ExecutionException {
        return aulas.gravar(id, dto);
    }

    @PatchMapping("/aulas/{id}/cancelamento")
    public Map<String, Object> cancelar(@PathVariable String id, @Valid @RequestBody(required = false) Cancelamento dto)
            throws InterruptedException, ExecutionException {
        return aulas.cancelar(id, dto == null ? null : dto.motivo());
    }

    @GetMapping("/salas/{id}/agenda")
    public Agenda agenda(@PathVariable String id) throws InterruptedException, ExecutionException {
        if (!Boolean.TRUE.equals(salas.buscarPorId(id).ativo())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sala ativa não encontrada.");
        }
        return aulas.agendaDaSala(id);
    }

    public record Cancelamento(@Size(max = 500) String motivo) {
    }
}
