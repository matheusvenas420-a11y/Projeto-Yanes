package com.yanes.controller;

import com.google.cloud.firestore.Transaction;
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

    @DeleteMapping("/{tipo:blocos|salas|inventario-beacons|cursos|turmas|turnos|disciplinas|professores|aulas}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable String tipo, @PathVariable String id)
            throws InterruptedException, ExecutionException {
        var ref = banco.documento(tipo.equals("inventario-beacons") ? "dispositivos" : tipo, id);
        String autor = Autor.atual();
        banco.transacao(tx -> {
            var atual = Banco.existente(tx.get(ref).get(), "Cadastro");
            switch (tipo) {
                case "blocos" -> {
                    semVinculo(tx, "salas", "bloco", atual.getString("codigo"));
                    semVinculo(tx, "dispositivos", "bloco", atual.getString("codigo"));
                }
                case "salas" -> {
                    semVinculo(tx, "dispositivos", "salaId", id);
                    semVinculo(tx, "aulas", "salaId", id);
                }
                case "inventario-beacons" -> {
                    if (atual.getString("salaId") != null) throw Banco.conflito("Remova o vínculo com a sala antes de excluir.");
                    semVinculo(tx, "salas", "beaconId", id);
                }
                case "cursos" -> {
                    semVinculo(tx, "turmas", "cursoId", id);
                    semVinculo(tx, "disciplinas", "cursoId", id);
                }
                case "turnos" -> semVinculo(tx, "turmas", "turnoId", id);
                case "turmas" -> semVinculo(tx, "aulas", "turmaId", id);
                case "disciplinas" -> semVinculo(tx, "aulas", "disciplinaId", id);
                case "professores" -> semVinculo(tx, "aulas", "professorId", id);
                default -> { }
            }
            tx.delete(ref);
            Banco.auditar(ref.getFirestore(), tx, ref, atual.getData(), null, "EXCLUSAO", autor);
            return null;
        });
    }

    private void semVinculo(Transaction tx, String colecao, String campo, String valor)
            throws InterruptedException, ExecutionException {
        if (!tx.get(banco.consulta(colecao).whereEqualTo(campo, valor).limit(1)).get().isEmpty()) {
            throw Banco.conflito("Este cadastro está vinculado a " + colecao + ". Remova o vínculo antes de excluir.");
        }
    }
}
