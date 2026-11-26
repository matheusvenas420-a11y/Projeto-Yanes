# YANES — Métodos do backend e API REST

**Versão:** 1.0 | **Data-base:** 25/11/2026 | **Escopo:** módulo Sala e infraestrutura existente

## 1. Como uma requisição funciona

```mermaid
sequenceDiagram
    participant Cliente
    participant Controller
    participant Service
    participant Mapper
    participant Repository
    participant Firestore
    Cliente->>Controller: HTTP + JSON
    Controller->>Service: DTO validado
    Service->>Repository: consulta por código
    Repository->>Firestore: consulta
    Firestore-->>Repository: resultado
    Repository-->>Service: Optional Sala
    Service->>Mapper: paraEntidade(dto)
    Mapper-->>Service: Sala
    Service->>Repository: cadastrar(sala)
    Repository->>Firestore: create
    Firestore-->>Repository: confirmação
    Repository-->>Service: Sala com ID
    Service->>Mapper: paraResponse(sala)
    Mapper-->>Service: DTO de resposta
    Service-->>Controller: DTO de resposta
    Controller-->>Cliente: HTTP 201 + JSON
```

Exemplo acima corresponde ao POST bem-sucedido. Controller recebe requisições; Service aplica regras; Repository acessa Firestore; Mapper converte representações. A injeção por construtor fornece as dependências das classes.

## 2. Métodos HTTP

| Método | Endpoint | Finalidade | Sucesso |
|---|---|---|---|
| GET | `/api/salas` | Listar todas as salas, inclusive inativas | 200 |
| GET | `/api/salas/{id}` | Consultar ID do documento | 200 |
| GET | `/api/salas/codigo/{codigo}` | Consultar código normalizado | 200 |
| POST | `/api/salas` | Cadastrar sala | 201 |
| PUT | `/api/salas/{id}` | Substituir campos editáveis da sala | 200 |
| PATCH | `/api/salas/{id}/status` | Alterar apenas o status | 200 |
| GET | `/api/teste` | Diagnóstico temporário do Firestore | 200 |

DELETE físico não está implementado. GET não modifica dados; POST cria novo recurso; PUT substitui campos editáveis, incluindo opcionais omitidos (null); PATCH realiza alteração parcial. Repetir um PATCH com o mesmo status não exige nova gravação no fluxo atual.

## 3. Classes e métodos Java

### YanesApplication e FirebaseConfig

| Método | Responsabilidade |
|---|---|
| `main(String[] args)` | Ponto de entrada que inicia o Spring Boot. |
| `firestore()` | Lê o caminho configurado da credencial, inicializa FirebaseApp caso ainda não exista e retorna o cliente Firestore como bean. Pode lançar IOException. |

### SalaController

Os métodos abaixo delegam ao Service; entradas POST, PUT e PATCH usam `@Valid @RequestBody`.

| Método | Entrada | Retorno |
|---|---|---|
| `listarTodas()` | Nenhuma | List<SalaResponseDTO> |
| `buscarPorId(id)` | String | SalaResponseDTO |
| `buscarPorCodigo(codigo)` | String | SalaResponseDTO |
| `cadastrar(dto)` | SalaRequestDTO | SalaResponseDTO, HTTP 201 |
| `atualizar(id, dto)` | String e SalaRequestDTO | SalaResponseDTO |
| `alterarStatus(id, dto)` | String e SalaStatusDTO | SalaResponseDTO |

### SalaService

| Método | Funcionamento |
|---|---|
| `listarTodas()` | Consulta o repository e converte cada entidade em DTO usando stream, map e toList. |
| `buscarPorId(id)` | Utiliza buscarSala e converte a entidade em DTO. |
| `buscarPorCodigo(codigo)` | Rejeita código nulo/vazio, aplica trim e maiúsculas; retorna DTO ou 404. |
| `cadastrar(dto)` | Normaliza código, verifica existência, retorna 409 se duplicado; converte, grava e retorna DTO. |
| `atualizar(id, dto)` | Busca sala existente, verifica se novo código pertence a outra sala, aplica mapper e atualiza dados. |
| `alterarStatus(id, dto)` | Busca sala; se status igual, retorna sem escrita; caso contrário atualiza somente ativo e devolve DTO. |
| `buscarSala(id)` (privado) | Centraliza busca por ID e lança ResponseStatusException 404 quando inexistente. |

### SalaRepository

| Método | Funcionamento |
|---|---|
| `SalaRepository(Firestore firestore)` | Obtém referência para a coleção salas. |
| `listarTodas()` | Lê documentos, converte cada um com toObject e acrescenta ID do documento. |
| `buscarPorId(id)` | Consulta documento diretamente; devolve Optional.empty se não existir. |
| `buscarPorCodigo(codigo)` | Consulta whereEqualTo, limit(1), converte primeiro resultado ou devolve Optional.empty. |
| `cadastrar(sala)` | Gera referência com ID automático, monta Map, inclui ativo/criadoEm, usa create e devolve entidade com ID. |
| `atualizar(sala)` | Usa update no documento do ID, alterando somente campos do Map. |
| `alterarStatus(id, ativo)` | Atualiza somente o campo ativo. |
| `montarDados(sala)` (privado) | Monta Map dos campos codigo, nome, bloco, andar, capacidade e descricao. |

Chamadas Firestore retornam futuros; `.get()` aguarda sua conclusão. Isso explica as declarações `InterruptedException` e `ExecutionException` em métodos de persistência e camadas superiores. `Optional` expressa a possibilidade de uma sala não existir. O código atual realiza chamadas bloqueantes.

### SalaMapper

| Método | Funcionamento |
|---|---|
| `paraEntidade(dto)` | Cria Sala, aplica campos editáveis, define ativo=true e criadoEm=Timestamp.now(). |
| `atualizarEntidade(dto, sala)` | Normaliza código, remove espaços externos do nome e atualiza campos editáveis sem modificar ID, ativo ou criadoEm. |
| `paraResponse(sala)` | Constrói SalaResponseDTO, incluindo ID e data convertida para String ou null. |

### Model e DTOs

`Sala` é um POJO com construtor vazio e getters/setters para id, codigo, nome, bloco, andar, capacidade, descricao, ativo e criadoEm. Getters leem valores; setters alteram o objeto em memória (não gravam automaticamente no Firestore).

`SalaRequestDTO`: dados editáveis; `@NotBlank` para código/nome, `@Size` para comprimentos e `@Positive` para capacidade quando informada. Possui getters/setters e construtor vazio. `SalaResponseDTO`: record de saída com os nove atributos, acessores gerados pelo Java, data como String. `SalaStatusDTO`: record com `Boolean ativo`, `@NotNull` e acessor `ativo()`.

### TesteController

`testarFirebase()` consulta diretamente a coleção salas, copia cada documento em Map, acrescenta ID e retorna lista. É uma rota de diagnóstico temporária e deve ser removida ou protegida antes da implantação.

## 4. Anotações e conceitos

| Anotação | Papel |
|---|---|
| @RestController | Retorna dados da API serializados em JSON |
| @RequestMapping | Define prefixo de rotas |
| @GetMapping, @PostMapping, @PutMapping, @PatchMapping | Associam métodos Java aos verbos HTTP |
| @PathVariable | Obtém parâmetro da URL |
| @RequestBody | Desserializa corpo JSON |
| @Valid | Aciona Bean Validation |
| @ResponseStatus | Define status HTTP explícito |
| @Service, @Repository, @Component | Registram componentes gerenciados pelo Spring |
| @Configuration, @Bean, @Value | Configuração, criação de bean e injeção de propriedade |

## 5. Exemplos de teste no PowerShell

Com o backend local em execução:

```powershell
$base = 'http://localhost:8081/api/salas'
Invoke-RestMethod -Uri $base -Method GET
Invoke-RestMethod -Uri "$base/codigo/C303" -Method GET

$dados = @{codigo='TESTE-DOC'; nome='Sala de teste'; bloco='C'; andar=3; capacidade=25; descricao='Teste da API'}
$sala = Invoke-RestMethod -Uri $base -Method POST -ContentType 'application/json' -Body ($dados | ConvertTo-Json)
$id = $sala.id
$dados.capacidade = 35
Invoke-RestMethod -Uri "$base/$id" -Method PUT -ContentType 'application/json' -Body ($dados | ConvertTo-Json)
Invoke-RestMethod -Uri "$base/$id/status" -Method PATCH -ContentType 'application/json' -Body '{"ativo":false}'
Invoke-RestMethod -Uri "$base/$id/status" -Method PATCH -ContentType 'application/json' -Body '{"ativo":true}'
```

O exemplo cria um documento real; use somente ambiente de desenvolvimento e código ainda não cadastrado. O teste demonstrado anteriormente com C305 confirmou cadastro, edição, desativação e reativação, preservando ID e data de criação.

## 6. Erros e validação

| HTTP | Causa prevista |
|---|---|
| 400 | DTO inválido, JSON incorreto ou código em branco quando recebido pelo serviço |
| 404 | Sala inexistente |
| 409 | Código já utilizado por outra sala |
| 500 | Possível falha de persistência ou erro inesperado ainda sem tratamento específico |

Os códigos acima descrevem a implementação esperada; nem todos os cenários negativos foram demonstrados em testes. O formato de erro ainda não foi padronizado com ControllerAdvice. Consultas e gravações separadas permitem condições de corrida; a solução transacional é pendente. O acesso administrativo também ainda não possui autenticação/autorização.

## 7. Próximas rotas (planejadas, não implementadas)

Módulo Dispositivo e consulta `GET /api/beacons/{identificadorBLE}`. Posteriormente, CRUDs acadêmicos, agendamento, auditoria e autenticação. Não utilizar estas rotas como se estivessem disponíveis na versão atual.

**Referências internas:** [Controller](../backend/src/main/java/com/yanes/controller/SalaController.java), [Service](../backend/src/main/java/com/yanes/service/SalaService.java), [Repository](../backend/src/main/java/com/yanes/repository/SalaRepository.java), [Mapper](../backend/src/main/java/com/yanes/mapper/SalaMapper.java), [FirebaseConfig](../backend/src/main/java/com/yanes/config/FirebaseConfig.java).
