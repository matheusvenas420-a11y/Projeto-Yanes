\# YANES



Sistema Inteligente de Identificação de Salas.



\## Estrutura do projeto



\- backend: API REST Java com Spring Boot.

\- database: Dados e scripts de importação do Firestore.

\- docs: Documentação do sistema.

\- frontend: Painel administrativo web.

\- mobile: Aplicativo Android.

\- firmware: Programação dos dispositivos ESP32-C3.



\## Tecnologias



\- Java

\- Spring Boot

\- Firebase Firestore

\- Bluetooth Low Energy

\- ESP32-C3



\## Status



Em desenvolvimento.

## Publicação no Railway

Publique o frontend e a API como serviços separados, ambos conectados ao mesmo repositório:

- Frontend: diretório raiz `/frontend`.
- API: diretório raiz `/backend`.
- Ambos usam o `Dockerfile` do respectivo diretório. A porta é obtida da variável `PORT` do Railway.
- Gere um domínio público para cada serviço. O frontend usa a URL pública da API em tempo de execução; a API permite CORS somente para a origem pública do frontend.
- Defina o health check do frontend como `/` e o da API como `/health` nas configurações dos serviços.

Configure as variáveis abaixo nos serviços. Substitua `API` e `Frontend` nos exemplos pelo nome dos serviços no Railway.

**Frontend**

| Variável | Valor |
| --- | --- |
| `API_BASE_URL` | `https://${{API.RAILWAY_PUBLIC_DOMAIN}}` |

**API**

| Variável | Valor |
| --- | --- |
| `YANES_ORIGENS_WEB` | `https://${{Frontend.RAILWAY_PUBLIC_DOMAIN}}` |
| `FIREBASE_CREDENTIALS_JSON` | JSON de credenciais de serviço do Firebase, em uma linha |
| `FIREBASE_WEB_API_KEY` | Chave Web do projeto Firebase usada pelo login do painel |
| `YANES_ADMIN_UID` | UID Firebase da conta administradora inicial |

O Railway fornece `PORT`; o contêiner da API também define `SERVER_ADDRESS=0.0.0.0`. Se `FIREBASE_CREDENTIALS_JSON` não estiver definido, a API mantém o uso local de `FIREBASE_CREDENTIALS_PATH` (`../credencial.json`). Adicione o domínio do frontend à lista de domínios autorizados do Firebase Authentication.

O painel continua usando Firebase com e-mail e senha. O aplicativo Android continua consultando a API pela URL configurada no app; autenticação por telefone/SMS não foi encontrada no código atual.



