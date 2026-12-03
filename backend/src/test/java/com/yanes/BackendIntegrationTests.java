package com.yanes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.yanes.config.VerificadorToken;
import com.yanes.config.VerificadorToken.Identidade;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
@SpringBootTest(properties = "yanes.admin.uid=admin-backend")
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BackendIntegrationTests {

    private static final String TOKEN_ADMIN = "Bearer token-admin";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @TestBean(methodName = "firestoreEmulador")
    private Firestore firestore;

    @MockitoBean
    private VerificadorToken tokens;

    static Firestore firestoreEmulador() {
        return FirestoreOptions.newBuilder().setProjectId("demo-yanes-test")
                .setEmulatorHost(System.getenv("FIRESTORE_EMULATOR_HOST")).build().getService();
    }

    @AfterAll
    void fecharBanco() throws Exception {
        firestore.close();
    }

    @BeforeEach
    void prepararIdentidades() throws Exception {
        when(tokens.verificar("token-admin")).thenReturn(new Identidade("admin-backend", "Admin", null));
        when(tokens.verificar("token-leitor")).thenReturn(new Identidade("leitor-backend", "Leitor", null));
    }

    @Test
    void autorizaPeloPerfilSemExigirTokenParaConsultaPublica() throws Exception {
        mvc.perform(get("/api/historico")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/aulas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/disciplinas")).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios/me").header("Authorization", TOKEN_ADMIN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.perfil").value("ADMIN"));
        mvc.perform(escrita(put("/api/usuarios/leitor-backend"), Map.of("nome", "Leitor", "perfil", "CONSULTA", "ativo", true)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer token-leitor"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.perfil").value("CONSULTA"));
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer token-leitor")).andExpect(status().isForbidden());
        mvc.perform(post("/api/cursos").header("Authorization", "Bearer token-leitor").contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"BLOQUEADO\",\"nome\":\"Curso\"}")).andExpect(status().isForbidden());
        mvc.perform(escrita(put("/api/usuarios/admin-backend"), Map.of("nome", "Admin", "perfil", "CONSULTA", "ativo", true)))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastraAgendaConsultaBeaconERegistraAuditoria() throws Exception {
        String codigo = UUID.randomUUID().toString().substring(0, 8);
        String curso = cadastrar("cursos", Map.of("nome", "Curso", "codigo", "C-" + codigo));
        String disciplina = cadastrar("disciplinas", Map.of("nome", "Banco de Dados", "codigo", "D-" + codigo));
        String turno = cadastrar("turnos", Map.of("nome", "Noturno " + codigo, "horarioInicio", "18:30", "horarioFim", "22:00"));
        String turma = cadastrar("turmas", Map.of("nome", "Turma 1", "codigo", "T-" + codigo,
                "cursoId", curso, "turnoId", turno, "semestre", 1));
        String sala = cadastrar("salas", Map.of("nome", "Laboratório", "codigo", "S-" + codigo));
        String outraSala = cadastrar("salas", Map.of("nome", "Sala B", "codigo", "B-" + codigo));
        String professor = cadastrar("professores", Map.of("nome", "Professora", "matricula", "P-" + codigo));
        String beacon = "YANES-" + codigo;
        String dispositivo = cadastrar("dispositivos", Map.of("salaId", sala, "modelo", "ESP32", "identificadorBLE", beacon));

        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        String inicio = agora.minus(30, ChronoUnit.MINUTES).toString();
        String fim = agora.plus(30, ChronoUnit.MINUTES).toString();
        Map<String, Object> entrada = Map.of("salaId", sala, "professorId", professor, "disciplinaId", disciplina,
                "turmaId", turma, "inicio", inicio, "fim", fim);
        String aula = cadastrar("aulas", entrada);
        mvc.perform(escrita(post("/api/aulas"), entrada)).andExpect(status().isConflict());
        var conflitoProfessor = new HashMap<>(entrada);
        conflitoProfessor.put("salaId", outraSala);
        mvc.perform(escrita(post("/api/aulas"), conflitoProfessor)).andExpect(status().isConflict());
        var vinculoAusente = new HashMap<>(entrada);
        vinculoAusente.put("disciplinaId", "ausente-" + codigo);
        mvc.perform(escrita(post("/api/aulas"), vinculoAusente)).andExpect(status().isNotFound());

        var adjacente = new HashMap<>(entrada);
        adjacente.put("inicio", fim);
        adjacente.put("fim", agora.plus(60, ChronoUnit.MINUTES).toString());
        String proxima = cadastrar("aulas", adjacente);
        mvc.perform(get("/api/beacons/{id}", beacon)).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(false)).andExpect(jsonPath("$.aulaAtual.id").value(aula))
                .andExpect(jsonPath("$.aulaAtual.disciplina.nome").value("Banco de Dados"))
                .andExpect(jsonPath("$.proximasAulas[0].id").value(proxima));
        mvc.perform(escrita(patch("/api/salas/{id}/status", sala), Map.of("ativo", false))).andExpect(status().isConflict());
        mvc.perform(escrita(patch("/api/professores/{id}/status", professor), Map.of("ativo", false))).andExpect(status().isConflict());
        mvc.perform(escrita(patch("/api/cursos/{id}/status", curso), Map.of("ativo", false))).andExpect(status().isConflict());

        mvc.perform(escrita(patch("/api/aulas/{id}/cancelamento", aula), Map.of("motivo", "Teste")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADA"));
        mvc.perform(get("/api/salas/{id}/agenda", sala)).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(true)).andExpect(jsonPath("$.proximasAulas[0].id").value(proxima));
        mvc.perform(get("/api/historico").header("Authorization", TOKEN_ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.entidadeId == '%s' && @.acao == 'CANCELAMENTO')].usuarioId".formatted(aula))
                        .value("admin-backend"));
        mvc.perform(escrita(put("/api/dispositivos/{id}", dispositivo), Map.of("salaId", outraSala, "modelo", "ESP32")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.salaId").value(outraSala));
        mvc.perform(get("/api/beacons/{id}", beacon)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sala.id").value(outraSala));
    }

    private String cadastrar(String colecao, Map<String, Object> corpo) throws Exception {
        var resposta = mvc.perform(escrita(post("/api/" + colecao), corpo)).andExpect(status().isCreated())
                .andReturn().getResponse();
        return json.readTree(resposta.getContentAsString()).get("id").asText();
    }

    private MockHttpServletRequestBuilder escrita(MockHttpServletRequestBuilder requisicao, Map<String, Object> corpo)
            throws Exception {
        return requisicao.header("Authorization", TOKEN_ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corpo));
    }
}
