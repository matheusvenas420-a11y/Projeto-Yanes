package com.yanes.service;

import com.yanes.dto.SalaRequestDTO;
import com.yanes.dto.SalaResponseDTO;
import com.yanes.dto.SalaStatusDTO;
import com.yanes.mapper.SalaMapper;
import com.yanes.model.Sala;
import com.yanes.repository.SalaRepository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SalaService {

    private final SalaRepository salaRepository;
    private final SalaMapper salaMapper;

    public SalaService(
            SalaRepository salaRepository,
            SalaMapper salaMapper) {

        this.salaRepository = salaRepository;
        this.salaMapper = salaMapper;
    }

    public List<SalaResponseDTO> listarTodas()
            throws InterruptedException, ExecutionException {

        return salaRepository.listarTodas()
                .stream()
                .map(salaMapper::paraResponse)
                .toList();
    }

    public SalaResponseDTO buscarPorId(String id)
            throws InterruptedException, ExecutionException {

        Sala sala = buscarSala(id);

        return salaMapper.paraResponse(sala);
    }

    public SalaResponseDTO buscarPorCodigo(String codigo)
            throws InterruptedException, ExecutionException {

        if (codigo == null || codigo.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O código da sala é obrigatório."
            );
        }

        codigo = codigo.trim().toUpperCase(Locale.ROOT);

        Sala sala = salaRepository.buscarPorCodigo(codigo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sala não encontrada."
                ));

        return salaMapper.paraResponse(sala);
    }

    public SalaResponseDTO cadastrar(SalaRequestDTO dto)
            throws InterruptedException, ExecutionException {

        String codigo = dto.getCodigo()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (salaRepository.buscarPorCodigo(codigo).isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Já existe uma sala com esse código."
            );
        }

        Sala sala = salaMapper.paraEntidade(dto);

        return salaMapper.paraResponse(
                salaRepository.cadastrar(sala)
        );
    }

    public SalaResponseDTO atualizar(
            String id, SalaRequestDTO dto)
            throws InterruptedException, ExecutionException {

        Sala sala = buscarSala(id);

        String codigo = dto.getCodigo()
                .trim()
                .toUpperCase(Locale.ROOT);

        Optional<Sala> salaExistente =
                salaRepository.buscarPorCodigo(codigo);

        if (salaExistente.isPresent()
                && !salaExistente.get().getId().equals(id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O código já pertence a outra sala."
            );
        }

        salaMapper.atualizarEntidade(dto, sala);

        return salaMapper.paraResponse(
                salaRepository.atualizar(sala)
        );
    }

    public SalaResponseDTO alterarStatus(
            String id, SalaStatusDTO dto)
            throws InterruptedException, ExecutionException {

        Sala sala = buscarSala(id);

        if (dto.ativo().equals(sala.getAtivo())) {
            return salaMapper.paraResponse(sala);
        }

        salaRepository.alterarStatus(id, dto.ativo());

        sala.setAtivo(dto.ativo());

        return salaMapper.paraResponse(sala);
    }

    private Sala buscarSala(String id)
            throws InterruptedException, ExecutionException {

        return salaRepository.buscarPorId(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sala não encontrada."
                ));
    }
}