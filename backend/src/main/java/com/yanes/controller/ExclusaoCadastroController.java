package com.yanes.controller;

import com.google.cloud.firestore.Transaction;
import com.google.cloud.firestore.DocumentSnapshot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import com.yanes.config.Autor;
import com.yanes.repository.Banco;
import java.util.concurrent.ExecutionException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ExclusaoCadastroController {
    private final Banco banco;

    public ExclusaoCadastroController(Banco banco) {
        this.banco = banco;
    }

    private static final String CADASTRO =
            "/{tipo:blocos|salas|inventario-beacons|cursos|turmas|turnos|disciplinas|professores|aulas}/{id}";

    @GetMapping(CADASTRO + "/impacto-exclusao")
    public Impacto consultar(@PathVariable String tipo, @PathVariable String id)
            throws InterruptedException, ExecutionException {
        var ref = banco.documento(colecao(tipo), id);
        return banco.transacao(tx -> plano(tx, tipo, Banco.existente(tx.get(ref).get(), "Cadastro")).impacto());
    }

    @DeleteMapping(CADASTRO)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable String tipo, @PathVariable String id,
            @RequestParam(defaultValue = "") String efeitosConfirmados)
            throws InterruptedException, ExecutionException {
        var ref = banco.documento(colecao(tipo), id);
        String autor = Autor.atual();
        banco.transacao(tx -> {
            var atual = Banco.existente(tx.get(ref).get(), "Cadastro");
            var plano = plano(tx, tipo, atual);
            if (!plano.impacto().bloqueios().isEmpty()) {
                throw Banco.conflito(String.join(" ", plano.impacto().bloqueios()));
            }
            if (!String.join("\n", plano.impacto().efeitos()).equals(efeitosConfirmados)) {
                throw Banco.conflito("O item ganhou vínculos. Confira o impacto antes de excluir.");
            }
            for (var vinculo : plano.vinculos()) {
                var dados = new LinkedHashMap<>(vinculo.getData());
                dados.put(tipo.equals("salas") ? "salaId" : "beaconId", null);
                banco.gravar(tx, vinculo.getReference(), vinculo.getData(), dados, "DESASSOCIACAO", autor);
            }
            tx.delete(ref);
            Banco.auditar(ref.getFirestore(), tx, ref, atual.getData(), null, "EXCLUSAO", autor);
            return null;
        });
    }

    private Plano plano(Transaction tx, String tipo, DocumentSnapshot atual)
            throws InterruptedException, ExecutionException {
        String id = atual.getId();
        List<String> bloqueios = new ArrayList<>();
        List<String> efeitos = new ArrayList<>();
        List<DocumentSnapshot> vinculos = new ArrayList<>();
        switch (tipo) {
            case "blocos" -> {
                verificar(tx, bloqueios, "salas", "bloco", atual.getString("codigo"));
                verificar(tx, bloqueios, "dispositivos", "bloco", atual.getString("codigo"));
                if (atual.get("andares") instanceof List<?> andares && !andares.isEmpty()) {
                    efeitos.add("Os andares cadastrados neste bloco fazem parte do registro e serão removidos.");
                }
            }
            case "salas" -> {
                verificar(tx, bloqueios, "aulas", "salaId", id);
                vinculos.addAll(tx.get(banco.consulta("dispositivos").whereEqualTo("salaId", id)).get().getDocuments());
                for (var beacon : vinculos) {
                    efeitos.add("O beacon " + beacon.getString("identificadorBLE") + " ficará sem sala.");
                }
            }
            case "inventario-beacons" -> {
                vinculos.addAll(tx.get(banco.consulta("salas").whereEqualTo("beaconId", id)).get().getDocuments());
                String salaId = atual.getString("salaId");
                if (salaId != null && vinculos.stream().noneMatch(sala -> salaId.equals(sala.getId()))) {
                    var sala = tx.get(banco.documento("salas", salaId)).get();
                    if (sala.exists() && sala.getString("beaconId") == null) vinculos.add(sala);
                }
                for (var sala : vinculos) efeitos.add("A sala " + sala.getString("nome") + " perderá o vínculo com o beacon.");
            }
            case "cursos" -> {
                verificar(tx, bloqueios, "turmas", "cursoId", id);
                verificar(tx, bloqueios, "disciplinas", "cursoId", id);
            }
            case "turnos" -> verificar(tx, bloqueios, "turmas", "turnoId", id);
            case "turmas" -> verificar(tx, bloqueios, "aulas", "turmaId", id);
            case "disciplinas" -> verificar(tx, bloqueios, "aulas", "disciplinaId", id);
            case "professores" -> verificar(tx, bloqueios, "aulas", "professorId", id);
            default -> { }
        }
        return new Plano(new Impacto(bloqueios, efeitos), vinculos);
    }

    private void verificar(Transaction tx, List<String> bloqueios, String colecao, String campo, String valor)
            throws InterruptedException, ExecutionException {
        if (!tx.get(banco.consulta(colecao).whereEqualTo(campo, valor).limit(1)).get().isEmpty()) {
            String nome = switch (colecao) {
                case "dispositivos" -> "beacons";
                case "disciplinas" -> "matérias";
                default -> colecao;
            };
            bloqueios.add("Existem vínculos com " + nome + ". Transfira ou remova esses cadastros antes de excluir.");
        }
    }

    private static String colecao(String tipo) {
        return tipo.equals("inventario-beacons") ? "dispositivos" : tipo;
    }

    public record Impacto(List<String> bloqueios, List<String> efeitos) {}
    private record Plano(Impacto impacto, List<DocumentSnapshot> vinculos) {}
}

