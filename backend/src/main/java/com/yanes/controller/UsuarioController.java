package com.yanes.controller;

import com.yanes.config.Autor;
import com.yanes.service.UsuarioService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public List<Map<String, Object>> listar() throws InterruptedException, ExecutionException {
        return usuarios.listar();
    }

    @GetMapping("/me")
    public Map<String, Object> perfil() throws InterruptedException, ExecutionException {
        return usuarios.consultar(Autor.atual());
    }

    @GetMapping("/{uid}")
    public Map<String, Object> consultar(@PathVariable String uid) throws InterruptedException, ExecutionException {
        return usuarios.consultar(uid);
    }

    @PutMapping("/{uid}")
    public Map<String, Object> gravar(@PathVariable String uid, @Valid @RequestBody UsuarioRequest dto)
            throws InterruptedException, ExecutionException {
        return usuarios.gravar(uid, dto.nome(), dto.email(), dto.perfil().name(), dto.ativo(), dto.professorId());
    }

    public enum Perfil { ADMIN, CONSULTA, PROFESSOR }

    public record UsuarioRequest(@NotBlank @Size(max = 100) String nome, @Email @Size(max = 254) String email,
            @NotNull Perfil perfil, @NotNull Boolean ativo, @Size(max = 128) String professorId) {
    }
}
