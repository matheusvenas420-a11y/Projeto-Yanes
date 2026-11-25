package com.yanes.controller;

import com.yanes.dto.SalaRequestDTO;
import com.yanes.dto.SalaResponseDTO;
import com.yanes.dto.SalaStatusDTO;
import com.yanes.service.SalaService;

import jakarta.validation.Valid;

import java.util.List;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/salas")
public class SalaController {

    private final SalaService salaService;

    public SalaController(SalaService salaService) {
        this.salaService = salaService;
    }

    @GetMapping
    public List<SalaResponseDTO> listarTodas()
            throws InterruptedException, ExecutionException {

        return salaService.listarTodas();
    }

    @GetMapping("/{id}")
    public SalaResponseDTO buscarPorId(
            @PathVariable("id") String id)
            throws InterruptedException, ExecutionException {

        return salaService.buscarPorId(id);
    }

    @GetMapping("/codigo/{codigo}")
    public SalaResponseDTO buscarPorCodigo(
            @PathVariable("codigo") String codigo)
            throws InterruptedException, ExecutionException {

        return salaService.buscarPorCodigo(codigo);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalaResponseDTO cadastrar(
            @Valid @RequestBody SalaRequestDTO dto)
            throws InterruptedException, ExecutionException {

        return salaService.cadastrar(dto);
    }

    @PutMapping("/{id}")
    public SalaResponseDTO atualizar(
            @PathVariable("id") String id,
            @Valid @RequestBody SalaRequestDTO dto)
            throws InterruptedException, ExecutionException {

        return salaService.atualizar(id, dto);
    }

    @PatchMapping("/{id}/status")
    public SalaResponseDTO alterarStatus(
            @PathVariable("id") String id,
            @Valid @RequestBody SalaStatusDTO dto)
            throws InterruptedException, ExecutionException {

        return salaService.alterarStatus(id, dto);
    }
}