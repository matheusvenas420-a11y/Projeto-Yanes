package com.yanes.controller;

import com.google.cloud.Timestamp;
import com.yanes.mapper.SalaMapper;
import com.yanes.model.Dispositivo;
import com.yanes.model.Sala;
import com.yanes.repository.DispositivoRepository;
import com.yanes.repository.DispositivoRepository.Cadastro;
import com.yanes.repository.DispositivoRepository.StatusCadastro;
import com.yanes.repository.SalaRepository;
import com.yanes.service.AulaService;
import com.yanes.service.DispositivoService;

import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DispositivoController.class)
@Import({DispositivoService.class, SalaMapper.class})
class DispositivoControllerTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DispositivoRepository dispositivos;

    @MockitoBean
    private SalaRepository salas;

    @MockitoBean
    private AulaService aulas;

    @Test
    void preservaMaiusculasMinusculasEEspacosDoIdentificador() throws Exception {
        Dispositivo dispositivo = new Dispositivo("novo-id", "Bf sala 003", "ESP32-C3 Super Mini",
                "sala003", true, null, Timestamp.now());
        when(dispositivos.cadastrar("Bf sala 003", "ESP32-C3 Super Mini", "sala003", null))
                .thenReturn(new Cadastro(StatusCadastro.CADASTRADO, dispositivo));

        cadastrar("Bf sala 003", "sala003")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("novo-id"))
                .andExpect(jsonPath("$.identificadorBLE").value("Bf sala 003"))
                .andExpect(jsonPath("$.salaId").value("sala003"))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @ParameterizedTest
    @CsvSource({"SALA_INEXISTENTE, 404", "SALA_INATIVA, 409", "IDENTIFICADOR_DUPLICADO, 409",
        "SALA_COM_DISPOSITIVO, 409"})
    void retornaConflitosEReferenciasInvalidas(StatusCadastro resultado, int statusHttp) throws Exception {
        when(dispositivos.cadastrar("YANES-0003", "ESP32-C3 Super Mini", "sala003", null))
                .thenReturn(new Cadastro(resultado, null));

        cadastrar("YANES-0003", "sala003").andExpect(status().is(statusHttp));
    }

    @ParameterizedTest
    @CsvSource({"123456789012345678901234567, sala003", "YANES-0003, salas/subcolecao/sala003", "YANES-0003, ' '"})
    void rejeitaCadastroInvalidoAntesDeConsultarFirestore(String identificador, String salaId) throws Exception {
        cadastrar(identificador, salaId).andExpect(status().isBadRequest());
        verifyNoInteractions(dispositivos, salas);
    }

    @Test
    void encontraSalaPorBeaconDaCargaInicial() throws Exception {
        when(dispositivos.buscarPorIdentificador("YANES-0001")).thenReturn(Optional.of(dispositivo(true)));
        when(salas.buscarPorId("sala001")).thenReturn(Optional.of(sala(true)));
        when(aulas.agendaDaSala("sala001")).thenReturn(new AulaService.Agenda("sala001", true, null, List.of()));

        mvc.perform(get("/api/beacons/YANES-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificadorBLE").value("YANES-0001"))
                .andExpect(jsonPath("$.sala.id").value("sala001"))
                .andExpect(jsonPath("$.sala.codigo").value("C303"))
                .andExpect(jsonPath("$.disponivel").value(true));
    }

    @Test
    void ocultaDispositivoInativo() throws Exception {
        when(dispositivos.buscarPorIdentificador("YANES-0001")).thenReturn(Optional.of(dispositivo(false)));

        mvc.perform(get("/api/beacons/YANES-0001")).andExpect(status().isNotFound());
        verifyNoInteractions(salas);
    }

    @Test
    void ocultaSalaInativa() throws Exception {
        when(dispositivos.buscarPorIdentificador("YANES-0001")).thenReturn(Optional.of(dispositivo(true)));
        when(salas.buscarPorId("sala001")).thenReturn(Optional.of(sala(false)));

        mvc.perform(get("/api/beacons/YANES-0001")).andExpect(status().isNotFound());
    }

    private ResultActions cadastrar(String identificador, String salaId) throws Exception {
        return mvc.perform(post("/api/dispositivos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identificadorBLE":"%s","modelo":"ESP32-C3 Super Mini","salaId":"%s"}
                        """.formatted(identificador, salaId)));
    }

    private Dispositivo dispositivo(boolean ativo) {
        return new Dispositivo("dispositivo001", "YANES-0001", "ESP32-C3 Super Mini",
                "sala001", ativo, "Identificador simulado", Timestamp.now());
    }

    private Sala sala(boolean ativa) {
        Sala sala = new Sala();
        sala.setId("sala001");
        sala.setCodigo("C303");
        sala.setAtivo(ativa);
        return sala;
    }
}
