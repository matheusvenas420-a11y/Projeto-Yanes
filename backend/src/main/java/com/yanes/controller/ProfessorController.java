package com.yanes.controller;

import com.yanes.dto.ProfessorRequestDTO;
import com.yanes.dto.ProfessorResponseDTO;
import com.yanes.dto.ProfessorStatusDTO;
import com.yanes.service.ProfessorService;

import jakarta.validation.Valid;

import java.util.List;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/professores")
public class ProfessorController {

    private final ProfessorService professores;

    public ProfessorController(ProfessorService professores) {
        this.professores = professores;
    }

    @GetMapping
    public List<ProfessorResponseDTO> listarTodos() throws InterruptedException, ExecutionException {
        return professores.listarTodos();
    }

    @GetMapping("/{id}")
    public ProfessorResponseDTO buscarPorId(@PathVariable("id") String id)
            throws InterruptedException, ExecutionException {
        return professores.buscarPorId(id);
    }

    @GetMapping("/matricula/{matricula}")
    public ProfessorResponseDTO buscarPorMatricula(@PathVariable("matricula") String matricula)
            throws InterruptedException, ExecutionException {
        return professores.buscarPorMatricula(matricula);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfessorResponseDTO cadastrar(@Valid @RequestBody ProfessorRequestDTO dto)
            throws InterruptedException, ExecutionException {
        return professores.cadastrar(dto);
    }

    @PutMapping("/{id}")
    public ProfessorResponseDTO atualizar(@PathVariable("id") String id, @Valid @RequestBody ProfessorRequestDTO dto)
            throws InterruptedException, ExecutionException {
        return professores.atualizar(id, dto);
    }

    @PatchMapping("/{id}/status")
    public ProfessorResponseDTO alterarStatus(@PathVariable("id") String id, @Valid @RequestBody ProfessorStatusDTO dto)
            throws InterruptedException, ExecutionException {
        return professores.alterarStatus(id, dto.ativo());
    }
}
