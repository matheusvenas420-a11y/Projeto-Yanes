# YANES — Modelagem do banco de dados

**Versão:** 1.0 | **Data-base:** 25/11/2026

## 1. Tecnologia e organização

Cloud Firestore é um banco NoSQL orientado a documentos. O YANES utiliza dez coleções de primeiro nível; os vínculos são strings contendo IDs de documentos, não chaves estrangeiras SQL nem referências nativas do Firestore. O ID faz parte do caminho do documento e pode ser acrescentado ao objeto Java e ao JSON de resposta sem ser gravado como campo redundante.

Esta documentação descreve o arquivo real `database/yanes_banco.json` e o modelo Sala implementado. Os demais modelos Java ainda serão desenvolvidos. O arquivo JSON é uma carga inicial, não uma exportação do banco atual.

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

Uma sala pode ter vários dispositivos ao longo do histórico, mas no máximo um ativo por vez (regra prevista). O histórico aponta para diferentes coleções por `entidade` e `entidadeId`; não possui vínculo fixo com uma única coleção. O curso se relaciona com a aula por meio da turma; não existe `cursoId` na disciplina no modelo inicial.

## 3. Dicionário de dados

Tipos indicam os valores esperados na carga importada e, para salas, no backend. Campos não presentes na carga não devem ser presumidos obrigatórios. Timestamp representa data/hora do Firestore após importação.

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
| identificadorBLE | String | Identificador anunciado pelo beacon |
| modelo | String | Modelo do equipamento |
| salaId | String | ID em salas |
| ativo | Boolean | Status |
| descricao | String | Informações adicionais |
| criadoEm | Timestamp | Criação |

### professores

| Campo | Tipo | Descrição |
|---|---|---|
| ID do documento | String | Identificador interno |
| matricula | String | Matrícula funcional |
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
| status | String | AGENDADA na carga inicial; outros estados a definir na implementação |
| observacao | String | Observações |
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
| acao | String | CADASTRO na carga inicial |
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

- Firestore não garante unicidade de campos nem integridade dos IDs relacionados; o backend deverá validar referências e usar mecanismos transacionais para conflitos.
- Para detectar sobreposição, a condição é `inicioExistente < fimNovo` e `fimExistente > inicioNovo`, considerando sala, professor ou turma e estados que ocupam agenda. Horários adjacentes são permitidos.
- Consultas por código de sala já utilizam `whereEqualTo` e `limit(1)`. Consultas planejadas incluem identificadorBLE, salaId, professorId, turmaId e intervalos de aula. Índices compostos deverão ser criados conforme consultas efetivamente adotadas.
- Datas de aula são instantes absolutos, com apresentação no fuso local (America/Bahia). Horários de turnos são strings HH:mm, não timestamps.
- Preferir desativação lógica para preservar referências. O bloqueio de desativação em caso de aulas futuras ainda não existe.

## 6. Importação dos dados

O script [importar_yanes.py](../database/importar_yanes.py) lê o JSON adjacente, inicializa o Firebase Admin com credencial externa, pede confirmação do ID do projeto e usa `batch.create` para criar documentos em lote. Converte campos de data conhecidos de ISO 8601 para datetime, inclusive dentro de mapas. Como usa `create`, não é um procedimento de atualização: executar novamente sobre os mesmos IDs provoca conflito e falha do lote.

Exemplo a partir da raiz do repositório, em ambiente com Python e firebase-admin instalados:

```powershell
python database/importar_yanes.py credencial.json
```

Não execute contra um banco de produção sem avaliar os dados existentes. Nunca versionar a credencial.

## 7. Pendências

Modelos Java das demais coleções, validações de referências, transações, estados definitivos das aulas, índices, autenticação/autorização e auditoria automática. O histórico de exemplo não implica que o backend já registre alterações.

**Fonte:** [yanes_banco.json](../database/yanes_banco.json), [importar_yanes.py](../database/importar_yanes.py) e módulo Sala do backend.
