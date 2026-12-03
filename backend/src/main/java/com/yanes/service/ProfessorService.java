package com.yanes.service;

import com.yanes.dto.ProfessorRequestDTO;
import com.yanes.dto.ProfessorResponseDTO;
import com.yanes.model.Professor;
import com.yanes.repository.ProfessorRepository;
import com.yanes.repository.ProfessorRepository.Gravacao;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfessorService {

    private final ProfessorRepository professores;

    public ProfessorService(ProfessorRepository professores) {
        this.professores = professores;
    }

    public List<ProfessorResponseDTO> listarTodos() throws InterruptedException, ExecutionException {
        return professores.listarTodos().stream().map(this::paraResponse).toList();
    }

    public ProfessorResponseDTO buscarPorId(String id) throws InterruptedException, ExecutionException {
        return professores.buscarPorId(id).map(this::paraResponse).orElseThrow(this::professorInexistente);
    }

    public ProfessorResponseDTO buscarPorMatricula(String matricula) throws InterruptedException, ExecutionException {
        return professores.buscarPorMatricula(normalizarMatricula(matricula))
                .map(this::paraResponse).orElseThrow(this::professorInexistente);
    }

    public ProfessorResponseDTO cadastrar(ProfessorRequestDTO dto) throws InterruptedException, ExecutionException {
        return resultado(professores.cadastrar(normalizarMatricula(dto.matricula()), dto.nome().strip()));
    }

    public ProfessorResponseDTO atualizar(String id, ProfessorRequestDTO dto)
            throws InterruptedException, ExecutionException {
        return resultado(professores.atualizar(id, normalizarMatricula(dto.matricula()), dto.nome().strip()));
    }

    public ProfessorResponseDTO alterarStatus(String id, boolean ativo) throws InterruptedException, ExecutionException {
        return professores.alterarStatus(id, ativo).map(this::paraResponse).orElseThrow(this::professorInexistente);
    }

    private String normalizarMatricula(String matricula) {
        String valor = matricula.strip().toUpperCase(Locale.ROOT);
        if (valor.isEmpty() || valor.length() > 30 || valor.contains("/") || valor.contains("\\")
                || valor.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A matrícula deve ter de 1 a 30 caracteres, sem barras.");
        }
        return valor;
    }

    private ProfessorResponseDTO resultado(Gravacao gravacao) {
        return switch (gravacao.status()) {
            case SALVO -> paraResponse(gravacao.professor());
            case INEXISTENTE -> throw professorInexistente();
            case MATRICULA_DUPLICADA -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Já existe um professor com essa matrícula.");
        };
    }

    private ResponseStatusException professorInexistente() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Professor não encontrado.");
    }

    private ProfessorResponseDTO paraResponse(Professor professor) {
        String criadoEm = professor.criadoEm() != null ? professor.criadoEm().toString() : null;
        return new ProfessorResponseDTO(professor.id(), professor.matricula(), professor.nome(), professor.ativo(), criadoEm);
    }
}
