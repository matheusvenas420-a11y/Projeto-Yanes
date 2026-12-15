package com.yanes.controller;

import com.yanes.dto.BeaconResponseDTO;
import com.yanes.dto.DispositivoRequestDTO;
import com.yanes.dto.DispositivoResponseDTO;
import com.yanes.dto.SalaStatusDTO;
import com.yanes.service.DispositivoService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DispositivoController {

    private final DispositivoService dispositivoService;

    public DispositivoController(DispositivoService dispositivoService) {
        this.dispositivoService = dispositivoService;
    }

    @GetMapping("/dispositivos")
    public List<DispositivoResponseDTO> listar() throws InterruptedException, ExecutionException {
        return dispositivoService.listar();
    }

    @GetMapping("/dispositivos/{id}")
    public DispositivoResponseDTO consultar(@PathVariable String id) throws InterruptedException, ExecutionException {
        return dispositivoService.consultar(id);
    }

    @PutMapping("/dispositivos/{id}")
    public DispositivoResponseDTO editar(@PathVariable String id, @Valid @RequestBody EdicaoRequest dto)
            throws InterruptedException, ExecutionException {
        return dispositivoService.editar(id, dto.modelo(), dto.salaId(), dto.descricao());
    }

    @PatchMapping("/dispositivos/{id}/status")
    public DispositivoResponseDTO alterarStatus(@PathVariable String id, @Valid @RequestBody SalaStatusDTO dto)
            throws InterruptedException, ExecutionException {
        return dispositivoService.alterarStatus(id, dto.ativo());
    }

    @PostMapping("/dispositivos")
    @ResponseStatus(HttpStatus.CREATED)
    public DispositivoResponseDTO cadastrar(@Valid @RequestBody DispositivoRequestDTO dto)
            throws InterruptedException, ExecutionException {

        return dispositivoService.cadastrar(dto);
    }

    @GetMapping("/beacons/{identificadorBLE}")
    public BeaconResponseDTO consultarBeacon(@PathVariable("identificadorBLE") String identificadorBLE)
            throws InterruptedException, ExecutionException {

        return dispositivoService.consultarBeacon(identificadorBLE);
    }

    @GetMapping("/beacons/consulta")
    public BeaconResponseDTO consultarBeaconLivre(@RequestParam String identificadorBLE)
            throws InterruptedException, ExecutionException {
        return dispositivoService.consultarBeacon(identificadorBLE);
    }

    @GetMapping("/beacons/{identificadorBLE}/sala")
    public SalaProxima identificar(@PathVariable("identificadorBLE") String id) throws InterruptedException, ExecutionException {
        var sala = dispositivoService.localizarSala(id);
        return new SalaProxima(sala.getCodigo(), sala.getNome(), sala.getBloco(), sala.getAndar());
    }

    public record SalaProxima(String codigo, String nome, String bloco, Integer andar) {}

    public record EdicaoRequest(@NotBlank @Size(max = 100) String modelo, @NotBlank String salaId,
            @Size(max = 500) String descricao) {
    }
}
