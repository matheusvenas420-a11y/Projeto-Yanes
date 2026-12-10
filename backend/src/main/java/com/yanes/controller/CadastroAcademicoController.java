package com.yanes.controller;

import com.yanes.dto.SalaStatusDTO;
import com.yanes.service.CadastroAcademicoService;
import com.yanes.service.CadastroAcademicoService.CadastroRequest;

import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/{colecao:blocos|cursos|disciplinas|turmas|turnos}")
public class CadastroAcademicoController {

    private final CadastroAcademicoService cadastros;

    public CadastroAcademicoController(CadastroAcademicoService cadastros) {
        this.cadastros = cadastros;
    }

    @GetMapping
    public List<Map<String, Object>> listar(@PathVariable String colecao) throws InterruptedException, ExecutionException {
        return cadastros.listar(colecao);
    }

    @GetMapping("/{id}")
    public Map<String, Object> consultar(@PathVariable String colecao, @PathVariable String id)
            throws InterruptedException, ExecutionException {
        return cadastros.consultar(colecao, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> cadastrar(@PathVariable String colecao, @Valid @RequestBody CadastroRequest dto)
            throws InterruptedException, ExecutionException {
        return cadastros.gravar(colecao, null, dto);
    }

    @PutMapping("/{id}")
    public Map<String, Object> editar(@PathVariable String colecao, @PathVariable String id,
            @Valid @RequestBody CadastroRequest dto) throws InterruptedException, ExecutionException {
        return cadastros.gravar(colecao, id, dto);
    }

    @PatchMapping("/{id}/status")
    public Map<String, Object> alterarStatus(@PathVariable String colecao, @PathVariable String id,
            @Valid @RequestBody SalaStatusDTO dto) throws InterruptedException, ExecutionException {
        return cadastros.alterarStatus(colecao, id, dto.ativo());
    }
}
