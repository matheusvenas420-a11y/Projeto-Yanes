package com.yanes.repository;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.yanes.repository.DispositivoRepository.Cadastro;
import com.yanes.repository.DispositivoRepository.StatusCadastro;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class DispositivoRepositoryTests {

    private Firestore firestore;
    private DispositivoRepository dispositivos;
    private String sufixo;

    @BeforeEach
    void conectar() {
        firestore = FirestoreOptions.newBuilder()
                .setProjectId("demo-yanes-test")
                .setEmulatorHost(System.getenv("FIRESTORE_EMULATOR_HOST"))
                .build().getService();
        dispositivos = new DispositivoRepository(firestore);
        sufixo = UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
    }

    @AfterEach
    void fechar() throws Exception {
        firestore.close();
    }

    @Test
    void reconheceDocumentosImportadosComIdIndependenteDoBeacon() throws Exception {
        String salaId = criarSala("sala001");
        String identificador = "YANES-0001-" + sufixo;
        String legadoId = "dispositivo001-" + sufixo;
        firestore.collection("dispositivos").document(legadoId).create(Map.of(
                "identificadorBLE", identificador, "modelo", "ESP32-C3 Super Mini", "salaId", salaId,
                "ativo", true, "descricao", "Identificador simulado", "criadoEm", Timestamp.now())).get();

        var dispositivo = dispositivos.buscarPorIdentificador(identificador).orElseThrow();
        assertThat(dispositivo.id()).isEqualTo(legadoId);
        assertThat(dispositivo.salaId()).isEqualTo(salaId);
        assertThat(dispositivos.cadastrar(identificador, "ESP32", criarSala("sala002"), null).status())
                .isEqualTo(StatusCadastro.IDENTIFICADOR_DUPLICADO);
        assertThat(dispositivos.cadastrar("OUTRO-" + sufixo, "ESP32", salaId, null).status())
                .isEqualTo(StatusCadastro.SALA_COM_DISPOSITIVO);
    }

    @Test
    void permiteUmCadastroConcorrentePorSala() throws Exception {
        String salaId = criarSala("sala");

        assertThat(cadastrarEmParalelo(
                () -> dispositivos.cadastrar("BEACON-A-" + sufixo, "ESP32", salaId, null),
                () -> dispositivos.cadastrar("BEACON-B-" + sufixo, "ESP32", salaId, null)))
                .containsExactlyInAnyOrder(StatusCadastro.CADASTRADO, StatusCadastro.SALA_COM_DISPOSITIVO);
    }

    @Test
    void permiteUmCadastroConcorrentePorIdentificador() throws Exception {
        String salaA = criarSala("salaA");
        String salaB = criarSala("salaB");
        String identificador = "BEACON-" + sufixo;

        assertThat(cadastrarEmParalelo(
                () -> dispositivos.cadastrar(identificador, "ESP32", salaA, null),
                () -> dispositivos.cadastrar(identificador, "ESP32", salaB, null)))
                .containsExactlyInAnyOrder(StatusCadastro.CADASTRADO, StatusCadastro.IDENTIFICADOR_DUPLICADO);
        assertThat(dispositivos.buscarPorIdentificador(identificador)).isPresent();
    }

    private String criarSala(String prefixo) throws Exception {
        String id = prefixo + "-" + sufixo;
        firestore.collection("salas").document(id).create(Map.of("ativo", true)).get();
        return id;
    }

    private List<StatusCadastro> cadastrarEmParalelo(Callable<Cadastro> primeiro, Callable<Cadastro> segundo)
            throws Exception {
        CountDownLatch inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var um = executor.submit(() -> {
                inicio.await();
                return primeiro.call();
            });
            var dois = executor.submit(() -> {
                inicio.await();
                return segundo.call();
            });
            inicio.countDown();
            return List.of(um.get(40, TimeUnit.SECONDS).status(), dois.get(40, TimeUnit.SECONDS).status());
        }
    }
}
