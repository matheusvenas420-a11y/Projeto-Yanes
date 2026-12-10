package com.yanes.service;

import com.yanes.dto.SalaRequestDTO;
import com.yanes.dto.SalaResponseDTO;
import com.yanes.dto.SalaStatusDTO;
import com.yanes.mapper.SalaMapper;
import com.yanes.model.Sala;
import com.yanes.repository.SalaRepository;

import java.util.List;
import java.util.Locale;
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

        Sala sala = salaMapper.paraEntidade(dto);

        return salaMapper.paraResponse(
                salaRepository.cadastrar(sala, dto.identificadorBLE)
        );
    }

    public SalaResponseDTO atualizar(
            String id, SalaRequestDTO dto)
            throws InterruptedException, ExecutionException {

        Sala sala = new Sala();
        sala.setId(id);
        salaMapper.atualizarEntidade(dto, sala);

        return salaMapper.paraResponse(
                salaRepository.atualizar(sala, dto.identificadorBLE)
        );
    }

    public SalaResponseDTO alterarStatus(
            String id, SalaStatusDTO dto)
            throws InterruptedException, ExecutionException {

        return salaMapper.paraResponse(salaRepository.alterarStatus(id, dto.ativo()));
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
