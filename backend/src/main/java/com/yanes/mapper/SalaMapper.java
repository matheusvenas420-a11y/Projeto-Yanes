package com.yanes.mapper;

import com.google.cloud.Timestamp;
import com.yanes.dto.SalaRequestDTO;
import com.yanes.dto.SalaResponseDTO;
import com.yanes.model.Sala;

import java.util.Locale;

import org.springframework.stereotype.Component;

@Component
public class SalaMapper {

    public Sala paraEntidade(SalaRequestDTO dto) {

        Sala sala = new Sala();

        atualizarEntidade(dto, sala);

        sala.setAtivo(true);
        sala.setCriadoEm(Timestamp.now());

        return sala;
    }

    public void atualizarEntidade(
            SalaRequestDTO dto, Sala sala) {

        sala.setCodigo(
                dto.getCodigo().trim().toUpperCase(Locale.ROOT)
        );

        sala.setNome(dto.getNome().trim());
        sala.setBloco(dto.getBloco());
        sala.setAndar(dto.getAndar());
        sala.setCapacidade(dto.getCapacidade());
        sala.setDescricao(dto.getDescricao());
    }

    public SalaResponseDTO paraResponse(Sala sala) {

        return new SalaResponseDTO(
                sala.getId(),
                sala.getCodigo(),
                sala.getNome(),
                sala.getBloco(),
                sala.getAndar(),
                sala.getCapacidade(),
                sala.getDescricao(),
                sala.getAtivo(),
                sala.getCriadoEm() != null
                        ? sala.getCriadoEm().toString()
                        : null
        );
    }
}