package com.yanes.controller;

import com.google.cloud.Timestamp;
import com.yanes.config.Autor;
import com.yanes.repository.Banco;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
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
        String id = dto.identificadorBLE() == null ? "" : dto.identificadorBLE();
        if (id.isBlank() || id.getBytes(StandardCharsets.UTF_8).length > 26 || id.chars().anyMatch(Character::isISOControl)) {
            throw Banco.invalido("Informe um identificador BLE com até 26 bytes UTF-8.");
        }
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

    @PutMapping("/{id}")
    public Map<String, Object> editar(@PathVariable String id, @RequestBody Cadastro dto)
            throws InterruptedException, ExecutionException {
        if (dto.bloco() == null || dto.andar() == null) throw Banco.invalido("Selecione bloco e andar.");
        var ref = banco.documento("dispositivos", id);
        String autor = Autor.atual();
        return banco.transacao(tx -> {
            var atual = Banco.existente(tx.get(ref).get(), "Beacon");
            var blocos = tx.get(banco.consulta("blocos").whereEqualTo("codigo", dto.bloco())).get();
            if (blocos.isEmpty() || !(blocos.getDocuments().get(0).get("andares") instanceof List<?> andares)
                    || !andares.contains(dto.andar().longValue())) throw Banco.invalido("Selecione um bloco e um andar cadastrados.");
            String salaId = atual.getString("salaId");
            if (salaId != null) {
                var sala = tx.get(banco.documento("salas", salaId)).get();
                if (!dto.bloco().equals(sala.getString("bloco")) || !Long.valueOf(dto.andar()).equals(sala.getLong("andar"))) {
                    throw Banco.conflito("Remova o vínculo com a sala antes de mudar o local do beacon.");
                }
            }
            var dados = new LinkedHashMap<>(atual.getData());
            dados.put("bloco", dto.bloco());
            dados.put("andar", dto.andar());
            banco.gravar(tx, ref, atual.getData(), dados, "EDICAO", autor);
            return Banco.resposta(id, dados);
        });
    }

    public record Cadastro(String identificadorBLE, String bloco, Integer andar) {}
}
