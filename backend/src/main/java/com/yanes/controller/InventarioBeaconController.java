package com.yanes.controller;

import com.google.cloud.Timestamp;
import com.yanes.config.Autor;
import com.yanes.repository.Banco;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventario-beacons")
public class InventarioBeaconController {
    private final Banco banco;

    public InventarioBeaconController(Banco banco) {
        this.banco = banco;
    }

    @GetMapping
    public List<Map<String, Object>> listar() throws InterruptedException, ExecutionException {
        return banco.consulta("dispositivos").get().get().getDocuments().stream().map(Banco::resposta).toList();
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public Map<String, Object> cadastrar(@RequestBody Cadastro dto) throws InterruptedException, ExecutionException {
        String id = dto.identificadorBLE() == null ? "" : dto.identificadorBLE().strip().toUpperCase(Locale.ROOT);
        if (!id.matches("YANES-[A-Z0-9][A-Z0-9:_-]{0,57}")) throw Banco.invalido("Informe um identificador como YANES-0001.");
        if (dto.bloco() == null || dto.andar() == null) throw Banco.invalido("Selecione bloco e andar.");
        String autor = Autor.atual();
        var ref = banco.novo("dispositivos");
        return banco.transacao(tx -> {
            var blocos = tx.get(banco.consulta("blocos").whereEqualTo("codigo", dto.bloco())).get();
            if (blocos.isEmpty() || !(blocos.getDocuments().get(0).get("andares") instanceof List<?> andares)
                    || !andares.contains(dto.andar().longValue())) {
                throw Banco.invalido("Selecione um bloco e um andar cadastrados.");
            }
            if (!tx.get(banco.consulta("dispositivos").whereEqualTo("identificadorBLE", id)).get().isEmpty()) {
                throw Banco.conflito("Este identificador BLE já está cadastrado.");
            }
            Map<String, Object> dados = new LinkedHashMap<>();
            dados.put("identificadorBLE", id);
            dados.put("bloco", dto.bloco());
            dados.put("andar", dto.andar());
            dados.put("ativo", true);
            dados.put("salaId", null);
            dados.put("modelo", "BLE");
            dados.put("criadoEm", Timestamp.now());
            banco.gravar(tx, ref, null, dados, "CADASTRO", autor);
            return Banco.resposta(ref.getId(), dados);
        });
    }

    public record Cadastro(String identificadorBLE, String bloco, Integer andar) {}
}
