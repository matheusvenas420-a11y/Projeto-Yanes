package com.yanes.controller;

import com.yanes.config.Autor;
import com.yanes.service.UsuarioService;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;
import com.yanes.repository.Banco;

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

    @PostMapping
    public Map<String, Object> criar(@Valid @RequestBody UsuarioRequest dto)
            throws InterruptedException, ExecutionException, FirebaseAuthException {
        if (dto.email() == null || dto.email().isBlank()) throw Banco.invalido("Informe o e-mail da conta.");
        FirebaseAuth auth = FirebaseAuth.getInstance();
        UserRecord conta;
        try {
            conta = auth.getUserByEmail(dto.email());
        } catch (FirebaseAuthException erro) {
            if (erro.getAuthErrorCode() != AuthErrorCode.USER_NOT_FOUND) throw erro;
            conta = auth.createUser(new UserRecord.CreateRequest().setEmail(dto.email()).setDisplayName(dto.nome()));
        }
        return usuarios.criarPerfil(conta.getUid(), dto.nome(), dto.email(), dto.perfil().name(), dto.ativo(), dto.professorId());
    }

    public enum Perfil { ADMIN, CONSULTA, PROFESSOR }

    public record UsuarioRequest(@NotBlank @Size(max = 100) String nome, @Email @Size(max = 254) String email,
            @NotNull Perfil perfil, @NotNull Boolean ativo, @Size(max = 128) String professorId) {
    }
}
