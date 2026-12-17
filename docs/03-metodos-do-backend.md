# Sala Certa! — Métodos do backend e API REST

**Versão** 1.3 | **Data-base** 26/11/2026 | **Escopo** API do MVP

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
    Service->>Mapper: paraEntidade(dto)
    Mapper-->>Service: Sala
    Service->>Repository: cadastrar(sala)
    Repository->>Firestore: transação com consulta por código, cadastro e auditoria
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
| POST | `/api/dispositivos` | Cadastrar um dispositivo e vinculá-lo a uma sala ativa | 201 |
| GET | `/api/dispositivos` e `/api/dispositivos/{id}` | Listar e consultar dispositivos | 200 |
| PUT | `/api/dispositivos/{id}` | Editar modelo, sala e descrição | 200 |
| PATCH | `/api/dispositivos/{id}/status` | Ativar ou desativar um dispositivo | 200 |
| GET | `/api/beacons/{identificadorBLE}` | Identificar sala ativa, aula atual e próximas aulas | 200 |
| GET | `/api/salas/{id}/agenda` | Consultar a agenda pública da sala | 200 |
| GET | `/api/professores` | Listar professores ativos e inativos | 200 |
| GET | `/api/professores/{id}` | Consultar professor pelo ID do documento | 200 |
| GET | `/api/professores/matricula/{matricula}` | Consultar professor pela matrícula | 200 |
| POST | `/api/professores` | Cadastrar professor ativo | 201 |
| PUT | `/api/professores/{id}` | Editar nome e matrícula | 200 |
| PATCH | `/api/professores/{id}/status` | Ativar ou desativar professor | 200 |
| GET | `/api/{cadastro}` e `/api/{cadastro}/{id}` | Listar ou buscar curso, disciplina, turma ou turno | 200 |
| POST | `/api/{cadastro}` | Criar curso, disciplina, turma ou turno | 201 |
| PUT, PATCH | `/api/{cadastro}/{id}`, `/api/{cadastro}/{id}/status` | Editar ou alterar status do cadastro | 200 |
| GET | `/api/aulas` e `/api/aulas/{id}` | Listar ou consultar aulas com dados administrativos | 200 |
| POST | `/api/aulas` | Agendar uma aula | 201 |
| PUT | `/api/aulas/{id}` | Reagendar ou editar uma aula | 200 |
| PATCH | `/api/aulas/{id}/cancelamento` | Cancelar a aula, com motivo opcional | 200 |
| GET | `/api/usuarios/me` | Consultar o próprio perfil | 200 |
| GET, PUT | `/api/usuarios`, `/api/usuarios/{uid}` | Consultar usuários ou definir perfil e status por UID | 200 |
| GET | `/api/historico` | Ler eventos administrativos em ordem decrescente | 200 |
| GET | `/api/teste` | Diagnóstico temporário do Firestore | 200 |

Substitua `{cadastro}` por `cursos`, `disciplinas`, `turmas` ou `turnos`. As rotas de escrita e os dados administrativos requerem autenticação Firebase e conta ativa. Desativação e cancelamento preservam os documentos e seus vínculos.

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
| `cadastrar(sala)` | Gera um ID, verifica o código único e grava a sala e a auditoria em uma transação. |
| `atualizar(sala)` | Verifica o código e altera os campos editáveis com auditoria na mesma transação. |
| `alterarStatus(id, ativo)` | Atualiza `ativo` e impede a desativação quando há aulas em andamento ou futuras. |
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

`testarFirebase()` consulta a coleção de salas e acrescenta o ID a cada resultado. A rota de diagnóstico exige autenticação.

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

Para iniciar o backend com o Firestore do projeto, use o JSON da conta de serviço. Ao iniciar pela pasta `backend`, o caminho padrão é `../credencial.json`, na raiz do Yanes. Se o arquivo estiver em outro local, defina `FIREBASE_CREDENTIALS_PATH` com o caminho absoluto antes de iniciar a aplicação. Mantenha o arquivo privado.

```powershell
$env:FIREBASE_CREDENTIALS_PATH = 'C:\caminho\para\credencial.json'
.\mvnw.cmd spring-boot:run
```

Com o backend local em execução e `$headers` configurado para as escritas conforme a seção 11, teste as salas pelo PowerShell.

```powershell
$base = 'http://localhost:8081/api/salas'
Invoke-RestMethod -Uri $base -Method GET
Invoke-RestMethod -Uri "$base/codigo/C303" -Method GET

$dados = @{codigo='TESTE-DOC'; nome='Sala de teste'; bloco='C'; andar=3; capacidade=25; descricao='Teste da API'}
$sala = Invoke-RestMethod -Uri $base -Method POST -Headers $headers -ContentType 'application/json' -Body ($dados | ConvertTo-Json)
$id = $sala.id
$dados.capacidade = 35
Invoke-RestMethod -Uri "$base/$id" -Method PUT -Headers $headers -ContentType 'application/json' -Body ($dados | ConvertTo-Json)
Invoke-RestMethod -Uri "$base/$id/status" -Method PATCH -Headers $headers -ContentType 'application/json' -Body '{"ativo":false}'
Invoke-RestMethod -Uri "$base/$id/status" -Method PATCH -Headers $headers -ContentType 'application/json' -Body '{"ativo":true}'
```

O exemplo cria um documento real; use somente ambiente de desenvolvimento e código ainda não cadastrado. O teste demonstrado anteriormente com C305 confirmou cadastro, edição, desativação e reativação, preservando ID e data de criação.

## 6. Erros e validação

| HTTP | Causa prevista |
|---|---|
| 400 | DTO inválido, JSON incorreto ou código em branco quando recebido pelo serviço |
| 401 | Token ausente, inválido, expirado ou revogado |
| 403 | Conta sem acesso à operação |
| 404 | Cadastro inexistente ou beacon indisponível |
| 409 | Identificador duplicado, conflito de agenda ou vínculo que impede a operação |
| 500 | Falha inesperada na persistência |
| 503 | Serviço temporariamente indisponível |

Erros da API usam `application/problem+json`. A operação e o evento de auditoria são gravados na mesma transação.

## 7. Cadastro de dispositivo e consulta por beacon

`DispositivoService.cadastrar` normaliza `identificadorBLE` para maiúsculas e remove espaços nas extremidades do identificador, do modelo e do ID da sala. `DispositivoRepository.cadastrar` verifica se a sala existe, se está ativa, se o identificador já foi cadastrado e se a sala já tem um dispositivo ativo. A verificação e a gravação ocorrem na mesma transação do Firestore. O dispositivo é criado ativo.

Para cadastrar um beacon livre, use o inventário do portal (`/api/inventario-beacons`). Informe bloco e andar. No cadastro da sala, selecione o beacon disponível. Baixe o arquivo `.ino` do registro e grave-o no ESP32. Para o APK da Mostra, escolha um nome iniciado por `BF`.

O corpo de `POST /api/dispositivos` requer `identificadorBLE`, `modelo` e `salaId`. `descricao` é opcional. O identificador admite até 26 bytes em UTF-8. Não pode ficar em branco nem conter caracteres de controle. O cadastro responde `400` para dados inválidos, `404` se a sala não existir e `409` se a sala estiver inativa, se já tiver um dispositivo ativo ou se o identificador já estiver em uso.

Para cadastrar um dispositivo, substitua `<ID_DA_SALA>` pelo ID de uma sala ativa sem dispositivo ativo, obtido em `GET /api/salas`.

```powershell
$base = 'http://127.0.0.1:8081/api'
$corpo = @{
    identificadorBLE = 'YANES-0003'
    modelo = 'ESP32-C3 Super Mini'
    salaId = '<ID_DA_SALA>'
    descricao = 'Identificador simulado'
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/dispositivos" -Headers $headers -ContentType 'application/json' -Body $corpo
Invoke-RestMethod -Method Get -Uri "$base/beacons/YANES-0003"
```

`DispositivoService.consultarBeacon` retorna `identificadorBLE`, `sala`, `disponivel`, `aulaAtual` e `proximasAulas`. Se o dispositivo ou a sala estiver ausente ou inativo, a API retorna `404`. Com a carga inicial, `GET /api/beacons/YANES-0001` retorna a sala C303. Para transferir um dispositivo, envie `modelo`, `salaId` e a `descricao` opcional no `PUT`. O identificador BLE permanece estável.

`DispositivoControllerTests` valida o contrato HTTP. `DispositivoRepositoryTests` valida os documentos importados e a concorrência usando o projeto `demo-yanes-test` no emulador. Para executar ambos, defina `FIRESTORE_EMULATOR_HOST` com o endereço do emulador e rode `mvn -Dtest=DispositivoControllerTests,DispositivoRepositoryTests test` na pasta `backend`.

## 8. Cadastro de professores

O cadastro e a edição exigem `matricula` e `nome`. A API remove espaços nas extremidades e converte a matrícula para maiúsculas. A matrícula é única, inclusive para professores inativos. O repositório verifica a unicidade na mesma transação da gravação. A edição mantém o ID, o status e a data de criação.

O `PATCH` recebe `{"ativo": false}` para desativar ou `{"ativo": true}` para reativar. A API responde `400` para entradas inválidas, `404` para professor inexistente e `409` quando a matrícula pertence a outro professor.

```powershell
$base = 'http://127.0.0.1:8081/api/professores'
Invoke-RestMethod "$base/matricula/PROF-001"
$corpo = @{ matricula = 'PROF-004'; nome = 'Ana Souza' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri $base -Headers $headers -ContentType 'application/json' -Body $corpo
```

## 9. Cursos, disciplinas, turmas e turnos

Cursos e disciplinas recebem `codigo` e `nome`. Turmas também recebem `cursoId`, `turnoId` e `semestre` positivo. O curso e o turno precisam estar ativos ao cadastrar, editar ou reativar a turma. Turnos recebem `nome`, `horarioInicio` e `horarioFim` no formato `HH:mm`. Um fim anterior ao início representa um turno que passa da meia-noite. Os códigos são únicos por coleção, e os nomes de turnos são comparados exatamente após a remoção dos espaços nas extremidades.

Desativar um curso ou turno exige transferir ou desativar suas turmas ativas. Desativar uma sala, professor, disciplina ou turma exige cancelar ou reagendar as aulas em andamento ou futuras.

## 10. Aulas e agenda pública

`POST /api/aulas` e `PUT /api/aulas/{id}` recebem `salaId`, `professorId`, `disciplinaId`, `turmaId`, `inicio`, `fim` e `observacao` opcional. Envie as datas em ISO 8601 com fuso, por exemplo `2026-12-01T18:30:00-03:00`. A API valida os vínculos ativos e impede a sobreposição de horários para sala, professor ou turma. Horários adjacentes são permitidos. `GET /api/aulas` aceita `salaId`, `professorId`, `turmaId` e `status` como filtros opcionais.

`PATCH /api/aulas/{id}/cancelamento` aceita `{"motivo":"Aula transferida"}`. A agenda pública considera aulas `AGENDADA` com `inicio <= agora < fim` para determinar disponibilidade. Ela retorna até dez próximas aulas com os nomes de professor, disciplina e turma. Passe a consultar a agenda novamente para receber alterações e cancelamentos.

## 11. Autenticação, histórico e execução

1. No Firebase Authentication do Yanes, habilite o provedor de login e crie a primeira conta administrativa. Copie o UID dessa conta.
2. Execute o backend com `YANES_ADMIN_UID` definido como esse UID. Ao usar o NetBeans, a variável precisa estar disponível quando a IDE for aberta. Defina `FIREBASE_CREDENTIALS_PATH` se a credencial estiver fora da raiz do projeto.
3. Entre no portal com e-mail e senha. O portal envia o token Firebase como `Authorization: Bearer <token>`. A API bloqueia contas inativas e cria o registro de primeiro acesso. O UID inicial recebe `ADMIN` e as demais contas novas recebem `PROFESSOR`. [Verificação de tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens)

Para testar com login por e-mail e senha no PowerShell, use a chave de API Web do projeto. [Login via API REST do Firebase](https://firebase.google.com/docs/reference/rest/auth#section-sign-in-email-password)

```powershell
$projetoApiKey = '<CHAVE_DE_API_WEB>'
$conta = Get-Credential -Message 'Entre com a conta do Firebase Authentication'
$login = @{
    email = $conta.UserName
    password = $conta.GetNetworkCredential().Password
    returnSecureToken = $true
} | ConvertTo-Json
$sessao = Invoke-RestMethod -Method Post -ContentType 'application/json' -Body $login `
    -Uri "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$projetoApiKey"
$headers = @{ Authorization = "Bearer $($sessao.idToken)" }
Remove-Variable login, sessao, conta
Invoke-RestMethod 'http://127.0.0.1:8081/api/usuarios/me' -Headers $headers
```

As contas ativas usam o mesmo portal. Os valores de perfil antigos permanecem por compatibilidade. A consulta pública de salas e agenda dispensa login. Use `GET /api/historico?limite=50` para consultar o histórico e `apos=<id-do-ultimo-evento>` para avançar.

A API escuta em `127.0.0.1:8081` por padrão. Para o painel web em outra origem, configure `YANES_ORIGENS_WEB` com as origens completas separadas por vírgulas. Em produção, mantenha o acesso ao Firestore pelo backend, restrinja as permissões diretas do cliente e exponha a API por HTTPS.

Execute `mvn verify` para compilar e testar. Com um emulador local em execução, defina `FIRESTORE_EMULATOR_HOST` para incluir os testes de integração com Firestore. Os testes usam o projeto `demo-yanes-test` e simulam a verificação do token.

**Referências internas:** [Controller](../backend/src/main/java/com/yanes/controller/SalaController.java), [Service](../backend/src/main/java/com/yanes/service/SalaService.java), [Repository](../backend/src/main/java/com/yanes/repository/SalaRepository.java), [Mapper](../backend/src/main/java/com/yanes/mapper/SalaMapper.java), [FirebaseConfig](../backend/src/main/java/com/yanes/config/FirebaseConfig.java).
