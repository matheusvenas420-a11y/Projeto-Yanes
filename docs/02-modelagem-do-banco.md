# Sala Certa! — Modelagem do banco de dados

**Versão:** 1.0 | **Data-base:** 25/11/2026

## 1. Tecnologia e organização

Cloud Firestore é um banco NoSQL orientado a documentos. O YANES utiliza dez coleções de primeiro nível; os vínculos são strings contendo IDs de documentos, não chaves estrangeiras SQL nem referências nativas do Firestore. O ID faz parte do caminho do documento e pode ser acrescentado ao objeto Java e ao JSON de resposta sem ser gravado como campo redundante.

Esta documentação descreve a carga inicial `database/yanes_banco.json` e os campos usados pela API. O banco ativo pode ter dados adicionados depois da importação.

## 2. Modelo conceitual

```mermaid
erDiagram
    SALAS ||--o{ DISPOSITIVOS : vincula
    SALAS ||--o{ AULAS : recebe
    PROFESSORES ||--o{ AULAS : ministra
    DISCIPLINAS ||--o{ AULAS : compoe
    TURMAS ||--o{ AULAS : participa
    CURSOS ||--o{ TURMAS : possui
    TURNOS ||--o{ TURMAS : organiza
    USUARIOS ||--o{ AULAS : cria
    USUARIOS ||--o{ HISTORICO_ALTERACOES : registra
```

Uma sala pode ter vários dispositivos ao longo do histórico. A API permite cadastrar um dispositivo ativo apenas se a sala estiver ativa e livre de outro vínculo ativo. O histórico aponta para diferentes coleções por `entidade` e `entidadeId`; não possui vínculo fixo com uma única coleção. O curso se relaciona com a aula por meio da turma; não existe `cursoId` na disciplina no modelo inicial.

## 3. Dicionário de dados

Os tipos indicam os valores esperados no Firestore. A carga inicial pode omitir campos opcionais da API. Timestamp representa data e hora do Firestore.

### usuarios

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador do usuário |
| nome | String | Nome |
| email | String ou null | E-mail |
| perfil | String | Perfil de acesso |
| ativo | Boolean | Status |
| criadoEm | Timestamp | Criação |
| atualizadoEm | Timestamp | Última atualização |

A carga possui `IMPORTACAO_INICIAL`, perfil `SISTEMA`, inativo e sem e-mail. Não representa uma conta de login utilizável.

O documento usa o UID do Firebase Authentication. O sistema preserva os valores de perfil `ADMIN`, `PROFESSOR` e `CONSULTA` por compatibilidade. O portal é compartilhado. O campo `ativo` controla o acesso da conta.

### salas

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador único |
| codigo | String | Código da sala; obrigatório, máximo 30 caracteres na API |
| nome | String | Nome; obrigatório, máximo 100 caracteres na API |
| bloco | String ou null | Bloco |
| andar | Inteiro ou null | Andar |
| capacidade | Inteiro ou null | Capacidade positiva se informada |
| descricao | String ou null | Descrição; existente no modelo Java, ausente na carga inicial |
| ativo | Boolean | Status, inicialmente true em novos cadastros |
| criadoEm | Timestamp | Data de criação |

### dispositivos

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador interno |
| identificadorBLE | String | Nome anunciado pela placa, único e limitado a 26 bytes em UTF-8 |
| modelo | String | Modelo do equipamento |
| salaId | String | ID em salas |
| ativo | Boolean | Status |
| descricao | String | Informações adicionais |
| criadoEm | Timestamp | Criação |

### professores

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador interno |
| matricula | String | Matrícula funcional única, gravada em maiúsculas pela API |
| nome | String | Nome |
| ativo | Boolean | Status |
| criadoEm | Timestamp | Criação |

### cursos e disciplinas

Cada coleção contém ID do documento (String), `codigo` (String), `nome` (String) e `ativo` (Boolean). A carga inicial não possui vínculo direto curso–disciplina.

### turmas

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador da turma |
| codigo | String | Código da turma |
| nome | String | Nome |
| cursoId | String | ID em cursos |
| turnoId | String | ID em turnos |
| semestre | Inteiro | Semestre |
| ativo | Boolean | Status |

### turnos

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador do turno |
| nome | String | Matutino, Vespertino ou Noturno na carga |
| horarioInicio | String HH:mm | Horário inicial |
| horarioFim | String HH:mm | Horário final |
| ativo | Boolean | Status |

### aulas

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador da aula |
| salaId | String | ID em salas |
| professorId | String | ID em professores |
| disciplinaId | String | ID em disciplinas |
| turmaId | String | ID em turmas |
| inicio | Timestamp | Início da aula |
| fim | Timestamp | Fim da aula |
| status | String | `AGENDADA` ou `CANCELADA` |
| observacao | String | Observações |
| motivoCancelamento | String ou null | Motivo opcional registrado no cancelamento |
| criadoPor | String | ID em usuarios |
| criadoEm | Timestamp | Criação |
| atualizadoEm | Timestamp | Atualização |

### historicoAlteracoes

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador do evento |
| usuarioId | String | ID em usuarios |
| entidade | String | Nome da coleção alterada |
| entidadeId | String | ID do documento alterado |
| acao | String | `CADASTRO`, `EDICAO`, `ATIVACAO`, `DESATIVACAO` ou `CANCELAMENTO` |
| dadosAnteriores | Map ou null | Estado anterior |
| dadosNovos | Map ou null | Estado posterior |
| dataHora | Timestamp | Instante da alteração |

## 4. Carga inicial e relacionamentos de exemplo

| Coleção | Documentos na carga |
|---|---:|
| usuarios | 1 |
| salas | 2 |
| dispositivos | 2 |
| professores | 3 |
| cursos | 1 |
| disciplinas | 3 |
| turmas | 3 |
| turnos | 3 |
| aulas | 3 |
| historicoAlteracoes | 1 |
| Total | 22 |

`YANES-0001` → `dispositivo001` → `sala001` (C303). `YANES-0002` → `dispositivo002` → `sala002` (C304). A aula noturna de demonstração de 25/11/2026, `aula003`, relaciona C303, professor003, disciplina003 e turma003, entre 18:30 e 22:00 (UTC−03:00). A sala C305 foi criada posteriormente pela API, portanto não consta na carga inicial.

## 5. Integridade, consultas e datas

- O cadastro de dispositivos valida a referência à sala e verifica os conflitos de identificador e de vínculo ativo na mesma transação da gravação.
- Para detectar sobreposição, a condição é `inicioExistente < fimNovo` e `fimExistente > inicioNovo`, considerando sala, professor ou turma e estados que ocupam agenda. Horários adjacentes são permitidos.
- As consultas por código de sala e identificador BLE usam `whereEqualTo`. A agenda filtra por sala, professor ou turma e compara horários na API.
- Datas de aula são instantes absolutos, com apresentação no fuso local (America/Bahia). Horários de turnos são strings HH:mm, não timestamps.
- A desativação lógica preserva referências. Aulas em andamento ou futuras bloqueiam a desativação de salas, professores, disciplinas e turmas vinculados.

## 6. Importação dos dados

O script [importar_yanes.py](../database/importar_yanes.py) lê o JSON adjacente, inicializa o Firebase Admin com credencial externa, pede confirmação do ID do projeto e usa `batch.create` para criar documentos em lote. Converte campos de data conhecidos de ISO 8601 para datetime, inclusive dentro de mapas. Como usa `create`, não é um procedimento de atualização: executar novamente sobre os mesmos IDs provoca conflito e falha do lote.

Exemplo a partir da raiz do repositório, em ambiente com Python e firebase-admin instalados:

```powershell
python database/importar_yanes.py credencial.json
```

Não execute contra um banco de produção sem avaliar os dados existentes. Nunca versionar a credencial.

## 7. Acesso direto ao Firestore

O painel e o aplicativo leem e gravam pela API. Publique as [regras do Firestore](../database/firestore.rules) no projeto Yanes para bloquear o acesso direto dos clientes às coleções. O backend utiliza a conta de serviço do Firebase Admin SDK.

**Fontes** — [yanes_banco.json](../database/yanes_banco.json), [importar_yanes.py](../database/importar_yanes.py) e os módulos Sala e Dispositivo do backend.
