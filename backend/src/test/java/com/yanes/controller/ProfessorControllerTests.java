package com.yanes.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.yanes.repository.ProfessorRepository;
import com.yanes.service.ProfessorService;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
@WebMvcTest(ProfessorController.class)
@Import({ProfessorService.class, ProfessorRepository.class, ProfessorControllerTests.FirestoreTeste.class})
class ProfessorControllerTests {

    private static final String ROTA = "/api/professores";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private Firestore firestore;

    @Test
    void cadastraConsultaEditaEAlteraStatusPreservandoIdEData() throws Exception {
        String matricula = novaMatricula();
        var resposta = mvc.perform(post(ROTA).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(" " + matricula.toLowerCase(Locale.ROOT) + " ", "  Ana Souza  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matricula").value(matricula))
                .andExpect(jsonPath("$.nome").value("Ana Souza"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn().getResponse();
        var professor = json.readTree(resposta.getContentAsString());
        String id = professor.get("id").asText();
        String criadoEm = professor.get("criadoEm").asText();

        mvc.perform(get(ROTA + "/matricula/{matricula}", matricula.toLowerCase(Locale.ROOT)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(patch(ROTA + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ativo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(put(ROTA + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(matricula, "Ana Silva")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm))
                .andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(get(ROTA + "/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana Silva"));
        mvc.perform(get(ROTA)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].ativo".formatted(id)).value(false));
        mvc.perform(patch(ROTA + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ativo\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void reconheceDadosImportadosERejeitaMatriculaDuplicada() throws Exception {
        String matricula = novaMatricula();
        String id = "professor-" + matricula;
        firestore.collection("professores").document(id).create(Map.of(
                "matricula", matricula, "nome", "João", "ativo", false, "criadoEm", Timestamp.now())).get();

        mvc.perform(get(ROTA + "/matricula/{matricula}", matricula))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(post(ROTA).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(matricula.toLowerCase(Locale.ROOT), "Outro Professor")))
                .andExpect(status().isConflict());
        mvc.perform(get(ROTA + "/{id}", "inexistente-" + matricula)).andExpect(status().isNotFound());
        mvc.perform(post(ROTA).contentType(MediaType.APPLICATION_JSON).content(corpo(" ", "Ana")))
                .andExpect(status().isBadRequest());
    }

    private String corpo(String matricula, String nome) throws Exception {
        return json.writeValueAsString(Map.of("matricula", matricula, "nome", nome));
    }

    private String novaMatricula() {
        return "PROF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    @TestConfiguration
    static class FirestoreTeste {

        @Bean(destroyMethod = "close")
        Firestore firestore() {
            return FirestoreOptions.newBuilder()
                    .setProjectId("demo-yanes-test")
                    .setEmulatorHost(System.getenv("FIRESTORE_EMULATOR_HOST"))
                    .build().getService();
        }
    }
}
