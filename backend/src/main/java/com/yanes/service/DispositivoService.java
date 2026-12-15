package com.yanes.service;

import com.yanes.dto.BeaconResponseDTO;
import com.yanes.dto.DispositivoRequestDTO;
import com.yanes.dto.DispositivoResponseDTO;
import com.yanes.mapper.SalaMapper;
import com.yanes.model.Dispositivo;
import com.yanes.model.Sala;
import com.yanes.repository.DispositivoRepository;
import com.yanes.repository.SalaRepository;
import com.yanes.repository.Banco;

import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DispositivoService {

    private final DispositivoRepository dispositivos;
    private final SalaRepository salas;
    private final SalaMapper salaMapper;
    private final AulaService aulas;

    public DispositivoService(DispositivoRepository dispositivos, SalaRepository salas, SalaMapper salaMapper, AulaService aulas) {
        this.dispositivos = dispositivos;
        this.salas = salas;
        this.salaMapper = salaMapper;
        this.aulas = aulas;
    }

    public DispositivoResponseDTO cadastrar(DispositivoRequestDTO dto)
            throws InterruptedException, ExecutionException {

        String identificadorBLE = normalizarIdentificador(dto.identificadorBLE());
        String salaId = Banco.idValido(dto.salaId().strip());

        DispositivoRepository.Cadastro cadastro = dispositivos.cadastrar(
                identificadorBLE, dto.modelo().strip(), salaId, dto.descricao());

        return switch (cadastro.status()) {
            case CADASTRADO -> paraResponse(cadastro.dispositivo());
            case SALA_INEXISTENTE -> throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Sala não encontrada.");
            case SALA_INATIVA -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A sala está inativa.");
            case IDENTIFICADOR_DUPLICADO -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Já existe um dispositivo com esse identificador BLE.");
            case SALA_COM_DISPOSITIVO -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A sala já possui um dispositivo ativo.");
        };
    }

    public BeaconResponseDTO consultarBeacon(String identificadorBLE)
            throws InterruptedException, ExecutionException {

        String identificador = normalizarIdentificador(identificadorBLE);
        Sala sala = localizarSala(identificador);
        var agenda = aulas.agendaDaSala(sala.getId());
        return new BeaconResponseDTO(identificador, salaMapper.paraResponse(sala), agenda.disponivel(), agenda.aulaAtual(), agenda.proximasAulas());
    }

    public Sala localizarSala(String identificadorBLE) throws InterruptedException, ExecutionException {
        String identificador = normalizarIdentificador(identificadorBLE);
        Dispositivo dispositivo = dispositivos.buscarPorIdentificador(identificador)
                .filter(Dispositivo::ativo)
                .filter(encontrado -> encontrado.salaId() != null && !encontrado.salaId().isBlank())
                .orElseThrow(this::beaconIndisponivel);

        return salas.buscarPorId(dispositivo.salaId())
                .filter(encontrada -> Boolean.TRUE.equals(encontrada.getAtivo()))
                .orElseThrow(this::beaconIndisponivel);


    }

    public List<DispositivoResponseDTO> listar() throws InterruptedException, ExecutionException {
        return dispositivos.listar().stream().map(this::paraResponse).toList();
    }

    public DispositivoResponseDTO consultar(String id) throws InterruptedException, ExecutionException {
        return paraResponse(dispositivos.buscarPorId(id));
    }

    public DispositivoResponseDTO editar(String id, String modelo, String salaId, String descricao)
            throws InterruptedException, ExecutionException {
        return paraResponse(dispositivos.editar(id, modelo.strip(), Banco.idValido(salaId.strip()), descricao));
    }

    public DispositivoResponseDTO alterarStatus(String id, boolean ativo) throws InterruptedException, ExecutionException {
        return paraResponse(dispositivos.alterarStatus(id, ativo));
    }

    private String normalizarIdentificador(String identificador) {
        if (identificador == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o identificador BLE.");
        if (identificador.isBlank() || identificador.getBytes(StandardCharsets.UTF_8).length > 26 || identificador.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um identificador BLE com até 26 bytes UTF-8.");
        }
        return identificador;
    }

    private ResponseStatusException beaconIndisponivel() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Beacon ou sala ativa não encontrado.");
    }

    private DispositivoResponseDTO paraResponse(Dispositivo dispositivo) {
        String criadoEm = dispositivo.criadoEm() == null ? null : dispositivo.criadoEm().toString();
        return new DispositivoResponseDTO(dispositivo.id(), dispositivo.identificadorBLE(), dispositivo.modelo(),
                dispositivo.salaId(), dispositivo.ativo(), dispositivo.descricao(), criadoEm);
    }
}
