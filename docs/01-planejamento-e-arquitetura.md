# Sala Certa! — Planejamento e arquitetura

Revisão de 17/12/2026. O protótipo passou por testes funcionais e de bancada.

## 1. Problema e objetivo

Em instituições de ensino, mudanças de sala, professor e horário dificultam localizar aulas e consultar a disponibilidade de ambientes. O YANES propõe centralizar a programação acadêmica e identificar salas próximas por Bluetooth Low Energy (BLE), evitando a necessidade de reprogramar cada dispositivo quando a grade muda.

O sistema não detecta presença física de pessoas: a disponibilidade é calculada a partir da programação registrada. O sinal BLE indica proximidade, não comprova que o usuário está dentro da sala.

## 2. Escopo e usuários

| Usuário | Uso previsto |
|---|---|
| Equipe da escola e professores | Usar o mesmo portal para gerenciar cadastros, aulas e contas. |
| Aluno | Consultar a sala e a grade pelo Android, sem login no portal. |

O protótipo usa anúncios BLE para identificar ambientes. Não há controle de presença ou rastreamento individual.

## 3. Arquitetura proposta

```mermaid
flowchart TD
    B[ESP32-C3 / Beacon BLE] -->|Identificador estável| M[Aplicativo Android]
    M -->|HTTP / JSON| A[API REST Spring Boot]
    W[Painel administrativo web] -->|HTTP / JSON| A
    A --> C[Controller]
    C --> S[Service]
    S --> R[Repository]
    S --> D[Mapper / DTO]
    R --> F[(Cloud Firestore)]
```

| Componente | Responsabilidade | Situação |
|---|---|---|
| Firmware ESP32 | Emitir o código do beacon. O portal gera o arquivo .ino para gravação pela Arduino IDE. | Testado em bancada |
| Android | Comparar o RSSI médio e consultar a sala pela API | Implementado |
| Portal web | Manter dados acadêmicos, contas e dispositivos | Implementado |
| API REST | Validar requisições, aplicar regras e consultar Firestore | Implementada para cadastros, agenda, autenticação, permissões e auditoria |
| Firestore | Armazenar documentos e relacionamentos por ID | Criado e povoado com dados de demonstração |

A comunicação do beacon com o celular não exige Wi-Fi no ESP32. O celular necessita de acesso à API para obter informações atualizadas. Alterações acadêmicas ocorrem no banco e não exigem alterar o identificador anunciado.

## 4. Arquitetura interna do backend

| Pacote | Papel |
|---|---|
| config | Configuração do Firebase Admin SDK e disponibilização do Firestore como bean. |
| controller | Rotas HTTP, entrada validada e retorno JSON. |
| service | Regras de negócio e coordenação das operações. |
| repository | Consultas e gravações no Firestore. |
| model | Representação dos documentos em Java. |
| dto | Contratos de entrada e saída, sem expor diretamente o modelo. |
| mapper | Conversão DTO–modelo e modelo–DTO. |
| controller/ErrosApi | Tratamento centralizado de regras de negócio e falhas de persistência. |

Stack: Java (alvo 21, ambiente JDK 22), Spring Boot 3.5.7, Maven, Firebase Admin SDK 9.4.3, NetBeans 22. API local na porta 8081, vinculada a 127.0.0.1 durante o desenvolvimento. Para testes em celular físico, será necessário configurar acesso à rede de forma segura; para produção, HTTPS e autenticação.

## 5. Fluxo principal

1. O ESP32 anuncia o código cadastrado, por exemplo `BF1-SALA-008`.
2. Android detecta o anúncio e identifica a sala candidata.
3. O Android consulta `GET /api/beacons/BF1-SALA-008`. O código deve corresponder ao anúncio da placa e ao cadastro ativo.
4. API procura o dispositivo ativo e a sala associada ativa.
5. A API verifica aulas não canceladas cujo intervalo contém o instante atual (`inicio <= agora < fim`).
6. API busca professor, disciplina e turma por ID e devolve informações consolidadas, ou informa que não há aula programada.
7. O aluno recebe o nome da sala e a situação da aula. A falta de aula na grade é diferente de uma falha de consulta.

## 6. Requisitos essenciais consolidados

Esta é uma síntese do escopo, não uma transcrição integral das listas anteriores de requisitos.

| ID local | Requisito funcional | Estado |
|---|---|---|
| RF-01 | Listar, consultar, cadastrar, editar e ativar/desativar salas | Implementado e fluxo básico testado |
| RF-02 | Cadastrar e vincular dispositivos às salas | Implementado na API |
| RF-03 | Gerenciar professores, cursos, disciplinas, turmas e turnos | Implementado na API |
| RF-04 | Agendar, editar e cancelar aulas | Implementado na API |
| RF-05 | Consultar aula atual e próximas aulas por sala/beacon | Implementado na API |
| RF-06 | Gerenciar usuários e permissões | Implementado com Firebase Authentication e perfis no Firestore |
| RF-07 | Registrar alterações acadêmicas e administrativas | Implementado na API |
| RF-08 | Detectar anúncios BLE no Android | Implementado |
| RF-09 | Disponibilizar portal compartilhado | Implementado |
| RF-10 | Informar alterações acadêmicas ao usuário | Atualizações disponíveis por consulta à API. Notificações na interface seguem pendentes |

Requisitos não funcionais: separar responsabilidades, validar entradas, manter credenciais fora do Git, controlar acesso às rotas administrativas, usar HTTPS em produção, tratar falhas de rede, testar concorrência, padronizar respostas de erro e evitar consultas desnecessárias. Metas quantitativas de desempenho e autonomia ainda devem ser validadas.

## 7. Regras de negócio principais

- Código de sala único, normalizado em maiúsculas. Nome e código obrigatórios; capacidade positiva quando informada.
- Sala nova inicia ativa; edição preserva ID, status e data de criação. Desativação lógica preserva histórico.
- Identificador BLE único e estável. Um beacon pode ficar livre no inventário. Para identificá-lo no aplicativo, vincule-o a uma sala ativa. Cada sala admite um único beacon ativo.
- Aulas exigem início anterior ao fim e bloqueiam horários sobrepostos para a mesma sala, professor ou turma.
- Entidades relacionadas precisam estar ativas. Aulas em andamento ou futuras impedem desativar os vínculos correspondentes até cancelamento ou reagendamento.
- Alterações de administração registram autor, instante, entidade e o estado anterior e posterior.
- A disponibilidade acadêmica não equivale à ocupação física.

A API verifica a unicidade do código de sala e grava a alteração na mesma transação.

## 8. Plano de implementação

| Ordem | Entrega | Critério de conclusão |
|---|---|---|
| 1 | Base, Firestore, módulo Sala e Git | Fluxo básico de GET/POST/PUT/PATCH validado (realizado) |
| 2 | Dispositivo | Associação sala–identificador e consulta simulada (realizado) |
| 3 | Professor, Curso, Disciplina, Turma e Turno | Cadastros e referências validados na API |
| 4 | Aula | Agenda, cancelamento e prevenção de conflitos implementados |
| 5 | Consulta por beacon | Contexto acadêmico disponível na API |
| 6 | Robustez e segurança | Exceções, transações, autenticação, autorização, auditoria e testes implementados |
| 7 | Painel administrativo | Operações integradas à API |
| 8 | Android | Detecção BLE e consulta de informações |
| 9 | Firmware | Anúncios BLE e validação física de alcance/alimentação |
| 10 | Integração final | Testes ponta a ponta e documentação de implantação |

## 9. Estrutura do repositório

- `backend/`: projeto Spring Boot.
- `database/`: dados iniciais e importador Python.
- `docs/`: documentação técnica.
- `frontend/` contém o portal e o modelo `YanesBeacon.ino`. O código Android está em `mobile/`.

A credencial privada permanece fora do Git. Não publicar dados reais de alunos ou professores no repositório público.

## 10. Riscos e limitações

O alcance do sinal BLE e os limiares RSSI ainda precisam de validação com hardware. A API mantém a integridade dos vínculos em transações Firestore. A implantação requer HTTPS e a configuração de acesso descrita no [guia de execução](03-metodos-do-backend.md#11-autenticação-histórico-e-execução).

**Referências internas:** [código do backend](../backend/), [dados iniciais](../database/yanes_banco.json), [modelagem](02-modelagem-do-banco.md), [métodos](03-metodos-do-backend.md).

## 11. Ensaio da Mostra Científica

O [artigo](mostra-2027/Artigo-Sala-Certa.docx) descreve o APK ensaiado com nomes iniciados por `BF`, janelas de dez segundos e pelo menos um minuto entre avisos. O código Android deste clone ainda traz `YANES-0001` como exemplo de teste. Confira a versão instalada antes de comparar resultados.

Para repetir o teste, vincule o identificador a uma sala, baixe o .ino no portal, compile e grave na placa. Verifique o anúncio em um scanner BLE e consulte a rota do passo 3. Confira o aviso no celular com e sem aula cadastrada. Em corredores, compare o aviso com a porta real. O sinal mais forte pode atravessar paredes.

O ensaio por USB confirmou a recepção de seis anúncios da S008. A autonomia da bateria externa e a precisão em salas vizinhas ainda precisam ser medidas.
