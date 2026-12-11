# VAIJUNTO3 — Consórcio Distribuído de Caronas

## Apresentação

O VaiJunto é um sistema cliente-servidor distribuído para gerenciamento de caronas compartilhadas. Originalmente desenvolvido como um sistema centralizado, o projeto evoluiu para um consórcio de empresas independentes e, em sua terceira versão, passou a incorporar uma blockchain privada para gerenciamento de identidades, créditos, transações financeiras e registros de corridas.

Cada empresa mantém seu próprio servidor, seus usuários, suas corridas e seus dados locais, permitindo que passageiros realizem reservas envolvendo diferentes empresas de maneira integrada.

O sistema combina comunicação TCP/IP, APIs REST, persistência JSON, contratos inteligentes e mecanismos de transações distribuídas inspirados no protocolo Two-Phase Commit (2PC).

**Repositório original:** https://github.com/San-Tana/VAIJUNTO

---

## Sumário

- [1. Evolução do projeto](#1-evolução-do-projeto)
- [2. Tecnologias utilizadas](#2-tecnologias-utilizadas)
- [3. Arquitetura do sistema](#3-arquitetura-do-sistema)
- [4. Pré-requisitos](#4-pré-requisitos)
- [5. Configuração das variáveis de ambiente](#5-configuração-das-variáveis-de-ambiente)
- [6. Compilação](#6-compilação)
- [7. Inicialização da blockchain](#7-inicialização-da-blockchain)
- [8. Preparação das carteiras](#8-preparação-das-carteiras)
- [9. Implantação dos contratos inteligentes](#9-implantação-dos-contratos-inteligentes)
- [10. Execução dos servidores](#10-execução-dos-servidores)
- [11. Execução dos clientes](#11-execução-dos-clientes)
- [12. Funcionalidades do sistema](#12-funcionalidades-do-sistema)
- [13. Modelo financeiro](#13-modelo-financeiro)
- [14. Consenso e disponibilidade](#14-consenso-e-disponibilidade)
- [15. Identidade e reputação](#15-identidade-e-reputação)
- [16. Consulta de logs](#16-consulta-de-logs)
- [17. Consultas à blockchain](#17-consultas-à-blockchain)
- [18. Auditoria financeira](#18-auditoria-financeira)
- [19. Testes automatizados](#19-testes-automatizados)
- [20. Emulação de falhas](#20-emulação-de-falhas)
- [21. Persistência dos dados](#21-persistência-dos-dados)
- [22. Solução de problemas](#22-solução-de-problemas)
- [23. Estrutura do projeto](#23-estrutura-do-projeto)
- [24. Limitações e validações](#24-limitações-e-validações)

---

## 1. Evolução do projeto

### VAIJUNTO — Sistema centralizado

- Arquitetura cliente-servidor.
- Comunicação por sockets TCP/IP.
- Cadastro e autenticação de usuários.
- Registro de motoristas e veículos.
- Publicação, busca e reserva de caronas.

### VAIJUNTO2 — Consórcio distribuído

- Independência operacional entre empresas.
- Comunicação entre servidores por API REST.
- Identificadores globais de usuários e corridas.
- Busca distribuída de itinerários.
- Reservas diretas e compostas.
- Protocolo de preparação, confirmação e aborto de reservas.
- Persistência local em JSON.
- Execução dos servidores em containers Docker.

### VAIJUNTO3 — Integração blockchain

A terceira versão amplia a arquitetura distribuída com uma camada blockchain responsável por registrar identidades, operações financeiras e eventos relacionados às corridas.

Entre as principais funcionalidades e alterações estão:

- Blockchain privada utilizando Hyperledger Besu.
- Consenso QBFT com três validadores.
- Contratos inteligentes desenvolvidos em Solidity.
- Integração Java com a blockchain utilizando Web3j.
- Gerenciamento de carteiras administrativas, empresariais e individuais.
- Autorização institucional das empresas.
- Sistema de créditos VAIJUNTO.
- Consulta de saldo e aquisição simulada de créditos.
- Comprometimento financeiro durante reservas.
- Cancelamentos com reembolso integral ou parcial.
- Pagamento conjunto dos motoristas de itinerários compostos.
- Registro de participantes na blockchain.
- Início e conclusão de corridas.
- Avaliações, reputação e contestações.
- Registro e consulta de denúncias e ausências alegadas.
- Autenticação por tokens de sessão.
- Reconciliação de operações distribuídas pendentes.
- Persistência compartilhada entre o ambiente local e os containers.
- Associação individual entre empresas e nós blockchain.
- Testes automatizados de integração utilizando Python.
- Migração para Java 25 e Maven.

---

## 2. Tecnologias utilizadas

| Tecnologia | Finalidade |
|---|---|
| Java 25 | Implementação da aplicação |
| Maven | Compilação e gerenciamento de dependências |
| Docker | Isolamento dos servidores |
| Docker Compose | Orquestração da blockchain |
| GNU Make | Automação da execução |
| Hyperledger Besu | Blockchain privada |
| QBFT | Mecanismo de consenso |
| Solidity | Contratos inteligentes |
| Web3j 6.1.0 | Integração Java com a blockchain |
| Gson 2.13.2 | Serialização e persistência JSON |
| TCP/IP | Comunicação cliente-servidor |
| REST/HTTP | Comunicação entre empresas |
| JSON-RPC | Comunicação com os nós blockchain |
| Python 3 | Testes automatizados de integração e infraestrutura |
| JUnit 5 | Infraestrutura de testes Java |

---

## 3. Arquitetura do sistema

O sistema é dividido em três camadas principais:

- **Aplicação cliente:** interface interativa utilizada pelos passageiros e motoristas.
- **Consórcio de empresas:** servidores responsáveis pelo gerenciamento das corridas, usuários e reservas distribuídas.
- **Blockchain:** infraestrutura compartilhada responsável pelos registros de identidade, operações financeiras e eventos.

```mermaid
flowchart TD
    CA[Cliente A] -->|TCP| A[EMP_A]
    CB[Cliente B] -->|TCP| B[EMP_B]
    CC[Cliente C] -->|TCP| C[EMP_C]

    A <-->|REST| B
    B <-->|REST| C
    C <-->|REST| A

    A -->|JSON-RPC| NA
    B -->|JSON-RPC| NB
    C -->|JSON-RPC| NC

    subgraph Blockchain[Blockchain Privada Besu - QBFT]
        NA[Validador A] <--> NB[Validador B]
        NB <--> NC[Validador C]
        NC <--> NA
    end

    A --> DA[EMP_A.json]
    B --> DB[EMP_B.json]
    C --> DC[EMP_C.json]
```

Cada empresa possui um servidor Java independente e utiliza preferencialmente seu respectivo nó Besu.

Os três validadores mantêm cópias do mesmo ledger.

### 3.1. Portas utilizadas

| Empresa | TCP | REST | RPC externo |
|---|---:|---:|---:|
| EMP_A | 5000 | 8081 | 8545 |
| EMP_B | 5001 | 8082 | 8546 |
| EMP_C | 5002 | 8083 | 8547 |

### 3.2. Endereços internos da blockchain

| Empresa | Endpoint interno |
|---|---|
| EMP_A | http://vaijunto-node-a:8545 |
| EMP_B | http://vaijunto-node-b:8545 |
| EMP_C | http://vaijunto-node-c:8545 |

Os containers utilizam a rede Docker compartilhada:

```text
vaijunto-besu
```

### 3.3. Configuração da blockchain

| Propriedade | Valor |
|---|---|
| Plataforma | Hyperledger Besu |
| Tipo de rede | Privada, com conjunto definido de validadores |
| Consenso | QBFT |
| Chain ID | 2026 |
| Validadores | 3 |
| Período nominal dos blocos | 2 segundos |
| Timeout inicial de consenso | 4 segundos |
| Epoch length | 30000 blocos |

A escolha do Hyperledger Besu permite utilizar uma implementação consolidada da Ethereum Virtual Machine, contratos inteligentes, assinaturas digitais, consenso distribuído e interfaces JSON-RPC.

---

## 4. Pré-requisitos

Para executar o projeto, é necessário possuir:

- JDK 25.
- Apache Maven.
- Docker.
- Docker Compose v2.
- GNU Make.
- Python 3.9 ou superior.
- curl.
- Terminal Bash.

Recomenda-se utilizar Linux, WSL ou GitHub Codespaces.

### Verificar as ferramentas instaladas

```bash
java -version
mvn -version
docker --version
docker compose version
make --version
python3 --version
curl --version
```

### Clonar o repositório

```bash
git clone https://github.com/San-Tana/VAIJUNTO3.git
cd VAIJUNTO3
```

Todos os comandos apresentados neste documento devem ser executados na raiz do projeto, salvo indicação contrária.

---

## 5. Configuração das variáveis de ambiente

Antes de executar os servidores ou qualquer ferramenta Java que interaja com as carteiras, é necessário configurar as variáveis de ambiente.

### 5.1. Senhas das carteiras

**IMPORTANTE: as carteiras já registradas e disponibilizadas no ambiente acadêmico utilizam a senha `1234`.**

Para reutilizar essas carteiras, configure:

```bash
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
```

| Variável | Finalidade |
|---|---|
| WALLET_PASSWORD | Senha da carteira administrativa |
| USER_WALLET_PASSWORD | Senha das carteiras individuais |
| COMPANY_WALLET_PASSWORD | Senha das carteiras institucionais |

As carteiras e senhas disponibilizadas destinam-se exclusivamente à demonstração acadêmica. Não devem ser utilizadas para armazenar ativos reais ou em ambientes de produção.

### 5.2. Configurar o endpoint RPC

Para executar ferramentas Java diretamente no terminal:

```bash
export BESU_RPC_URL=http://localhost:8545
```

Também é possível utilizar os outros validadores:

```bash
export BESU_RPC_URL=http://localhost:8546
```

ou:

```bash
export BESU_RPC_URL=http://localhost:8547
```

Os três endpoints consultam a mesma blockchain, desde que os nós estejam sincronizados.

O Makefile configura automaticamente o endpoint interno correspondente a cada servidor Docker.

### 5.3. Configuração completa

Para facilitar a inicialização do ambiente existente:

```bash
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
export BESU_RPC_URL=http://localhost:8545
```

### 5.4. Verificar as variáveis

O comando abaixo verifica as variáveis sem exibir as senhas:

```bash
for var in WALLET_PASSWORD USER_WALLET_PASSWORD COMPANY_WALLET_PASSWORD BESU_RPC_URL; do
    if [ -n "${!var}" ]; then
        echo "$var: CONFIGURADA"
    else
        echo "$var: AUSENTE"
    fi
done
```

**Atenção:** as variáveis exportadas pertencem à sessão atual do terminal. Ao abrir outro terminal ou reiniciar o Codespace, pode ser necessário configurá-las novamente.

Os servidores devem ser criados no mesmo terminal em que as variáveis foram exportadas.

---

## 6. Compilação

### Compilar o código principal

```bash
mvn compile
```

### Compilar os utilitários Java de teste

```bash
mvn test-compile
```

As classes localizadas na pasta `vaijunto/src/Test/` são separadas da compilação principal pelo `pom.xml`.

### Gerar o JAR

```bash
mvn package -DskipTests
```

### Limpar e recompilar

```bash
mvn clean compile
mvn test-compile
```

### Construir a imagem Docker

```bash
make build
```

O Makefile também realiza a construção da imagem ao executar os servidores.

---

## 7. Inicialização da blockchain

A configuração da blockchain está localizada em:

```text
besu/docker-compose.yml
besu/genesis.json
```

### Iniciar os três validadores

```bash
docker compose -f besu/docker-compose.yml up -d
```

### Verificar o estado dos validadores

```bash
docker compose -f besu/docker-compose.yml ps
```

ou:

```bash
docker ps
```

Os seguintes containers devem estar ativos:

```text
vaijunto-node-a
vaijunto-node-b
vaijunto-node-c
```

### Verificar a rede Docker

```bash
docker network inspect vaijunto-besu
```

### Testar a conexão com a blockchain

Após configurar `BESU_RPC_URL`:

```bash
mvn test-compile
make test-blockchain
```

O utilitário consulta informações como:

- Versão do cliente blockchain.
- Chain ID.
- Número do bloco atual.

### Parar a blockchain

```bash
docker compose -f besu/docker-compose.yml stop
```

### Reiniciar a blockchain

```bash
docker compose -f besu/docker-compose.yml up -d
```

Os bancos de dados são armazenados em diretórios persistentes, permitindo retomar a blockchain sem reimplantar os contratos.

---

## 8. Preparação das carteiras

O sistema utiliza três categorias de carteiras:

### Carteira administrativa

Responsável por:

- Implantação dos contratos inteligentes.
- Autorização das empresas.
- Emissão de créditos VAIJUNTO.
- Financiamento das carteiras institucionais.

Localização:

```text
wallets/administrador.json
```

### Carteiras empresariais

Responsáveis pelas operações institucionais das empresas.

Localização:

```text
wallets/empresas/EMP_A.json
wallets/empresas/EMP_B.json
wallets/empresas/EMP_C.json
```

### Carteiras individuais

Criadas automaticamente durante o cadastro dos usuários.

Localização:

```text
wallets/usuarios/
```

### 8.1. Gerar ou recuperar as carteiras

Configure as variáveis de ambiente e execute:

```bash
mvn compile

mvn exec:java \
    -Dexec.mainClass=vaijunto.src.Blockchain.PrepararCarteiras
```

O utilitário:

1. Verifica as variáveis de senha.
2. Cria ou recupera a carteira administrativa.
3. Cria ou recupera as três carteiras empresariais.
4. Prepara o diretório das carteiras individuais.
5. Exibe os endereços públicos das carteiras.

Caso as carteiras já existam, elas são reutilizadas.

**Não é necessário gerar novas carteiras para retomar o ambiente existente.**

### 8.2. Atenção ao Genesis

Em uma rede criada do zero, a carteira administrativa deve corresponder ao endereço financiado na seção `alloc` do arquivo:

```text
besu/genesis.json
```

As chaves dos validadores, o campo `extraData` e os bootnodes também devem ser compatíveis com a configuração da rede.

Não altere o Genesis de uma blockchain que já possui dados.

---

## 9. Implantação dos contratos inteligentes

O sistema utiliza dois contratos principais:

| Contrato | Responsabilidade |
|---|---|
| ContratoVAIJUNTO.sol | Identidades, créditos, corridas, reservas, pagamentos e avaliações |
| RegistroOcorrencias.sol | Denúncias e ausências alegadas |

Os wrappers Java necessários para comunicação com os contratos estão incluídos no projeto.

### IMPORTANTE

Caso esteja reutilizando a blockchain existente, não é necessário reimplantar os contratos.

Os endereços dos contratos implantados são armazenados em:

```text
contracts/ContratoVAIJUNTO.v2.address
contracts/RegistroOcorrencias.address
```

### 9.1. Implantar o contrato principal

Com a blockchain ativa, as carteiras preparadas e as variáveis configuradas:

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.Blockchain.ImplantarContratoVAIJUNTO
```

### 9.2. Implantar o contrato de ocorrências

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.Blockchain.ImplantarRegistroOcorrencias
```

O contrato de ocorrências depende do endereço do contrato principal.

### 9.3. Autorizar e financiar as empresas

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.Blockchain.ConfigurarEmpresas
```

O utilitário:

- Carrega a carteira administrativa.
- Autoriza as três empresas.
- Consulta o saldo nativo de cada empresa.
- Completa o saldo institucional até 10 ETH, quando necessário.

O ETH nativo é utilizado para pagamento de gas e não deve ser confundido com os créditos VAIJUNTO.

### 9.4. Consultar os endereços dos contratos

```bash
cat contracts/ContratoVAIJUNTO.v2.address
cat contracts/RegistroOcorrencias.address
```

Os implantadores verificam se o contrato já existe no endereço registrado.

Caso exista um arquivo de endereço, mas não exista código naquele endereço na blockchain, a implantação é interrompida para evitar inconsistências.

---

## 10. Execução dos servidores

Os servidores são gerenciados pelo Makefile.

### 10.1. Iniciar todas as empresas

Após iniciar a blockchain e configurar as variáveis:

```bash
make run-all
```

### 10.2. Iniciar individualmente

```bash
make run-a
make run-b
make run-c
```

### 10.3. Parar individualmente

```bash
make stop-a
make stop-b
make stop-c
```

### 10.4. Parar todas as empresas

```bash
make stop-all
```

### 10.5. Remover os containers

```bash
make remove-all
```

Também é possível remover individualmente:

```bash
make remove-a
make remove-b
make remove-c
```

A remoção dos containers Java não apaga os diretórios persistentes montados.

### 10.6. Atualizar os servidores após alterações no código

```bash
mvn compile
make remove-all
make run-all
```

Não é necessário reiniciar a blockchain quando apenas o código Java for alterado.

### 10.7. Verificar os containers

```bash
docker ps
```

Com o ambiente completo, devem existir seis containers ativos:

```text
servidor-a
servidor-b
servidor-c
vaijunto-node-a
vaijunto-node-b
vaijunto-node-c
```

### 10.8. Verificar a comunicação REST

```bash
curl http://localhost:8081/api/status
curl http://localhost:8082/api/status
curl http://localhost:8083/api/status
```

Ou consultar todas as empresas:

```bash
for port in 8081 8082 8083; do
    echo "===== REST $port ====="
    curl -sS --max-time 5 http://localhost:$port/api/status
    echo
done
```

---

## 11. Execução dos clientes

A aplicação cliente é executada diretamente pelo Maven.

### Cliente da EMP_A

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.App.Aplicacao \
    -Dexec.args="localhost 5000"
```

### Cliente da EMP_B

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.App.Aplicacao \
    -Dexec.args="localhost 5001"
```

### Cliente da EMP_C

```bash
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.App.Aplicacao \
    -Dexec.args="localhost 5002"
```

Recomenda-se abrir cada cliente em um terminal separado.

## 12. Funcionalidades do sistema

### Passageiros

- Cadastro e autenticação.
- Busca de corridas diretas.
- Busca de itinerários compostos.
- Reserva de corridas.
- Cancelamento de reservas.
- Consulta do histórico.
- Consulta de saldo.
- Aquisição simulada de créditos.
- Avaliação de participantes.
- Consulta de reputação e ocorrências.

### Motoristas

- Cadastro de veículo.
- Publicação de corridas.
- Gerenciamento das corridas publicadas.
- Início de corridas.
- Conclusão de corridas.
- Recebimento de créditos.
- Avaliação de passageiros.
- Registro de ocorrências.

### Identificadores globais

Cada usuário e corrida possui um identificador que inclui sua empresa de origem.

Exemplos:

```text
EMP_A:Gun
EMP_B:Tai
EMP_B:CAR001
EMP_C:CAR002
```

Os identificadores permitem localizar usuários e corridas em empresas diferentes sem ambiguidades.

### Reservas compostas

Uma reserva composta é um itinerário gerado a partir de duas ou mais corridas compatíveis.

Ela não corresponde a uma corrida publicada individualmente por um motorista.

Após cancelar um itinerário composto, deve-se realizar uma nova busca para gerar outra composição, mesmo quando os trechos utilizados forem os mesmos.

Cada nova reserva possui seu próprio identificador financeiro.

---

## 13. Modelo financeiro

O sistema utiliza créditos digitais internos registrados no contrato inteligente.

### 13.1. Tipos de saldo

| Saldo | Descrição |
|---|---|
| Disponível | Créditos que podem ser utilizados em novas reservas |
| Comprometido | Créditos reservados para pagamentos futuros |
| Total | Soma dos saldos disponível e comprometido |

Exemplo:

```text
=== SALDO VAIJUNTO ===
Disponível: 80 créditos
Comprometido: 20 créditos
Total: 100 créditos
======================
```

### 13.2. Emissão de créditos

A emissão é realizada pela carteira administrativa.

A aplicação permite simular a aquisição de créditos pelo menu do cliente.

Não existe integração com instituições financeiras ou pagamentos bancários reais.

### 13.3. Prevenção de gasto duplo

O contrato verifica se o saldo disponível do passageiro é suficiente antes de comprometer os créditos.

As transações são ordenadas pelo ledger e executadas sobre o estado atualizado do contrato.

Caso duas reservas tentem utilizar os mesmos créditos, uma transação posterior poderá ser rejeitada por saldo insuficiente.

O contrato também impede a reutilização de identificadores financeiros de reservas já existentes.

### 13.4. Reserva direta

Exemplo de uma corrida de 20 créditos:

| Operação | Disponível | Comprometido |
|---|---:|---:|
| Saldo inicial | 100 | 0 |
| Reserva | 80 | 20 |
| Cancelamento integral | 100 | 0 |

### 13.5. Reserva composta

Considere um itinerário:

```text
Feira de Santana
       |
       | EMP_B — 20 créditos
       |
    Salvador
       |
       | EMP_C — 30 créditos
       |
    Destino final
```

Valor total: 50 créditos.

A reserva financeira de todos os trechos ocorre em uma única transação blockchain.

A coordenação das vagas entre empresas utiliza um protocolo inspirado em Two-Phase Commit.

```mermaid
flowchart TD
    A[Solicitação de reserva] --> B[PREPARE das etapas]
    B --> C{Todas preparadas?}
    C -->|Não| D[ABORT das etapas preparadas]
    C -->|Sim| E[Comprometimento financeiro]
    E --> F{Transação confirmada?}
    F -->|Rejeitada| D
    F -->|Resultado desconhecido| G[Operação pendente]
    F -->|Sim| H[COMMIT das etapas]
    H --> I[Atualização do histórico]
    I --> J[Reserva confirmada]
```

A atomicidade financeira dentro do contrato inteligente não representa atomicidade absoluta entre a blockchain, os servidores REST e os arquivos JSON.

As reservas compostas possuem estados persistentes para auxiliar a recuperação de operações pendentes.

### 13.6. Pagamento do itinerário

Os créditos permanecem comprometidos até que todos os trechos sejam concluídos.

O pagamento não é liberado individualmente após a conclusão do primeiro trecho.

| Etapa | Disponível | Comprometido | Motorista B | Motorista C |
|---|---:|---:|---:|---:|
| Antes da reserva | 100 | 0 | 0 | 0 |
| Reserva confirmada | 50 | 50 | 0 | 0 |
| Primeiro trecho concluído | 50 | 50 | 0 | 0 |
| Último trecho concluído | 50 | 0 | +20 | +30 |

A conclusão do último trecho libera conjuntamente os pagamentos aos motoristas.

Esse comportamento foi validado manualmente utilizando motoristas de empresas diferentes.

### 13.7. Regras de cancelamento

| Antecedência | Reembolso | Retenção |
|---|---:|---:|
| Mais de 24 horas | 100% | 0% |
| Até 24 horas antes da partida | 80% | 20% |
| Após o horário de partida | Cancelamento financeiro rejeitado | — |

O contrato também impede o cancelamento financeiro quando algum trecho já foi concluído.

O prazo é determinado pela comparação entre o horário registrado da partida e o timestamp do bloco.

Os valores são calculados em unidades inteiras de crédito.

---

## 14. Consenso e disponibilidade

A blockchain utiliza o mecanismo de consenso QBFT.

Os validadores participam de rodadas de consenso para estabelecer a ordem das transações e confirmar novos blocos.

Diferentemente de mecanismos Proof of Work, não existe competição computacional para mineração.

O QBFT oferece finalidade dos blocos confirmados dentro das hipóteses de segurança do protocolo.

### Tolerância a falhas

A tolerância formal a falhas bizantinas é determinada por:

```text
f = floor((N - 1) / 3)
```

Onde:

- N representa o número de validadores.
- f representa a quantidade de falhas bizantinas toleradas.

Com três validadores, não existe garantia formal de tolerância a uma falha bizantina.

A parada simples de um processo é diferente de uma falha bizantina. O comportamento da produção de blocos com um validador indisponível deve ser observado experimentalmente.

### Recuperação de nós

Quando um validador retorna, ele pode recuperar e validar os blocos ausentes por meio da comunicação P2P.

Não é necessário reimplantar os contratos apenas porque um nó foi interrompido.

### Imutabilidade

Os blocos possuem referências criptográficas aos blocos anteriores, além de raízes criptográficas relacionadas às transações, recibos e estado da rede.

Alterações indevidas no histórico invalidam esses compromissos criptográficos e não constituem um histórico legitimamente confirmado pelo consenso.

Os arquivos JSON locais não possuem a mesma garantia de imutabilidade do ledger.

---

## 15. Identidade e reputação

### 15.1. Identidades

Cada usuário possui:

- Identificador local.
- Identificador global.
- Identificador permanente.
- Endereço de carteira blockchain.

As operações blockchain são atribuídas às carteiras responsáveis por suas assinaturas digitais.

O contrato utiliza o endereço do remetente para verificar permissões e propriedade dos créditos.

A aplicação também utiliza tokens de sessão para autenticar as solicitações TCP.

### 15.2. Avaliações

O contrato principal possui mecanismos para:

- Registrar avaliações.
- Consultar avaliações.
- Calcular reputação.
- Impedir avaliações duplicadas.
- Contestar avaliações.
- Analisar contestações por operações administrativas.

### 15.3. Denúncias e ausências

O contrato RegistroOcorrencias permite registrar denúncias e ausências alegadas, vinculando:

- Corrida.
- Autor.
- Usuário relacionado.
- Descrição.
- Horário do registro.

A confirmação da transação blockchain comprova que a ocorrência foi registrada, mas não comprova a veracidade do relato.

As ocorrências não reduzem automaticamente a média das avaliações.

### 15.4. Limitações

As funcionalidades de reputação e ocorrências possuem implementação, mas não foram integralmente validadas na etapa final de testes.

A continuidade da reputação entre empresas depende da preservação da identidade e da carteira do usuário. O fluxo completo de migração entre empresas ainda não foi demonstrado.

As carteiras são custodiadas pelos servidores neste protótipo acadêmico.

---

## 16. Consulta de logs

### 16.1. Logs das empresas

```bash
docker logs servidor-a
docker logs servidor-b
docker logs servidor-c
```

### Consultar as últimas 200 linhas

```bash
docker logs --tail 200 servidor-a
docker logs --tail 200 servidor-b
docker logs --tail 200 servidor-c
```

### Acompanhar os logs em tempo real

```bash
docker logs -f servidor-a
```

Utilize `Ctrl + C` para interromper o acompanhamento sem parar o servidor.

### 16.2. Filtrar mensagens repetitivas

```bash
docker logs --tail 200 servidor-a 2>&1 \
    | grep -viE 'sincroniza|Índice recebido|Rota:'
```

### Consultar os logs das três empresas

```bash
for node in a b c; do
    echo "===== SERVIDOR $node ====="
    docker logs --since 10m servidor-$node 2>&1 \
        | grep -viE 'sincroniza|Índice recebido|Rota:'
done
```

### Consultar erros e exceções

```bash
for node in a b c; do
    echo "===== SERVIDOR $node ====="
    docker logs --since 10m servidor-$node 2>&1 \
        | grep -iE 'erro|falha|exception|revert|pendente|timeout'
done
```

### 16.3. Logs dos validadores

```bash
docker logs --tail 100 vaijunto-node-a
docker logs --tail 100 vaijunto-node-b
docker logs --tail 100 vaijunto-node-c
```

Acompanhamento em tempo real:

```bash
docker logs -f vaijunto-node-a
```

### 16.4. Verificar encerramentos inesperados

```bash
docker ps -a
```

```bash
docker inspect servidor-c \
    --format 'Status={{.State.Status}} OOMKilled={{.State.OOMKilled}} ExitCode={{.State.ExitCode}} RestartCount={{.RestartCount}}'
```

Esse comando permite investigar se um container foi encerrado ou sofreu problemas relacionados à memória.

---

## 17. Consultas à blockchain

As consultas desta seção utilizam diretamente a interface JSON-RPC do Besu.

Não dependem dos servidores Java das empresas nem das senhas das carteiras.

Configure inicialmente:

```bash
export BESU_RPC_URL=http://localhost:8545
```

### 17.1. Consultar a altura da blockchain

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_blockNumber","params":[],"id":1}'
```

Exemplo de resposta:

```json
{
    "jsonrpc": "2.0",
    "id": 1,
    "result": "0x1d92"
}
```

O resultado está em hexadecimal e representa a altura do último bloco.

### Converter a altura para decimal

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_blockNumber","params":[],"id":1}' \
    | python3 -c 'import json,sys; h=int(json.load(sys.stdin)["result"],16); print("Altura:",h,"| Quantidade de blocos:",h+1)'
```

A quantidade total inclui o bloco Genesis, de número zero.

### 17.2. Consultar a altura dos três validadores

```bash
for port in 8545 8546 8547; do
    echo "===== RPC $port ====="
    curl -sS --max-time 5 -X POST http://localhost:$port \
        -H "Content-Type: application/json" \
        -d '{"jsonrpc":"2.0","method":"eth_blockNumber","params":[],"id":1}'
    echo
done
```

Execute novamente após alguns segundos para verificar se novos blocos estão sendo produzidos.

### 17.3. Consultar o tamanho em disco

```bash
du -sh besu/node-a/data
du -sh besu/node-b/data
du -sh besu/node-c/data
```

O tamanho em disco representa o armazenamento utilizado pelos bancos locais, não a quantidade de blocos.

### 17.4. Consultar o último bloco

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_getBlockByNumber","params":["latest",true],"id":1}' \
    | python3 -m json.tool
```

### 17.5. Consultar um bloco específico

Exemplo: bloco 10, representado por `0xa`.

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_getBlockByNumber","params":["0xa",true],"id":1}' \
    | python3 -m json.tool
```

O segundo parâmetro determina o formato das transações:

- `true`: retorna os objetos completos das transações.
- `false`: retorna somente os hashes das transações.

### 17.6. Consultar o bloco Genesis

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_getBlockByNumber","params":["0x0",false],"id":1}' \
    | python3 -m json.tool
```

### 17.7. Comparar o mesmo bloco nos três nós

```bash
for port in 8545 8546 8547; do
    echo "===== RPC $port ====="
    curl -sS -X POST http://localhost:$port \
        -H "Content-Type: application/json" \
        -d '{"jsonrpc":"2.0","method":"eth_getBlockByNumber","params":["0xa",false],"id":1}' \
        | python3 -c 'import json,sys; b=json.load(sys.stdin)["result"]; print("Hash:",b["hash"]); print("Anterior:",b["parentHash"]); print("State root:",b["stateRoot"])'
done
```

O bloco escolhido deve existir nos três validadores.

### 17.8. Consultar uma transação

Substitua `HASH_DA_TRANSACAO` pelo hash desejado.

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_getTransactionByHash","params":["HASH_DA_TRANSACAO"],"id":1}' \
    | python3 -m json.tool
```

### 17.9. Consultar o recibo de uma transação

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_getTransactionReceipt","params":["HASH_DA_TRANSACAO"],"id":1}' \
    | python3 -m json.tool
```

| Resultado | Significado |
|---|---|
| status: 0x1 | Transação executada com sucesso |
| status: 0x0 | Transação revertida |
| result: null | Recibo indisponível ou transação desconhecida |

### 17.10. Consultar o Chain ID

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"eth_chainId","params":[],"id":1}'
```

Resultado esperado:

```text
0x7ea
```

Equivalente a 2026 em decimal.

### 17.11. Consultar a quantidade de peers

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"net_peerCount","params":[],"id":1}'
```

### 17.12. Consultar os validadores QBFT

```bash
curl -sS -X POST "$BESU_RPC_URL" \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","method":"qbft_getValidatorsByBlockNumber","params":["latest"],"id":1}' \
    | python3 -m json.tool
```

### 17.13. Verificar se os contratos existem

```bash
for file in contracts/ContratoVAIJUNTO.v2.address contracts/RegistroOcorrencias.address; do
    addr=$(tr -d '[:space:]' < "$file")

    echo "$file: $addr"

    curl -sS -X POST "$BESU_RPC_URL" \
        -H "Content-Type: application/json" \
        -d "{\"jsonrpc\":\"2.0\",\"method\":\"eth_getCode\",\"params\":[\"$addr\",\"latest\"],\"id\":1}" \
        | python3 -c 'import json,sys; r=json.load(sys.stdin); print("Bytes de codigo:",len(r["result"][2:])//2)'
done
```

Um contrato implantado deve possuir código associado ao seu endereço.

---

## 18. Auditoria financeira

O projeto possui um utilitário Java para consultar diretamente os saldos e registros financeiros do contrato inteligente.

```text
vaijunto/src/Test/VerificarReservaDireta.java
```

Antes de executar, configure as variáveis de ambiente:

```bash
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
export BESU_RPC_URL=http://localhost:8545
```

Compile os utilitários:

```bash
mvn test-compile
```

### 18.1. Consultar o saldo de um usuário

Exemplo utilizando um usuário existente da EMP_A:

```bash
mvn -q exec:java \
    -Dexec.classpathScope=test \
    -Dexec.mainClass=vaijunto.src.Test.VerificarReservaDireta \
    -Dexec.args="EMP_A Gun"
```

### 18.2. Consultar uma reserva direta

```bash
mvn -q exec:java \
    -Dexec.classpathScope=test \
    -Dexec.mainClass=vaijunto.src.Test.VerificarReservaDireta \
    -Dexec.args="EMP_A Gun EMP_B:CAR001"
```

Substitua os identificadores pelos usuários e corridas existentes.

O utilitário consulta informações como:

- Endereço da carteira.
- Saldo disponível.
- Saldo comprometido.
- Saldo total.
- Identificador financeiro da reserva.
- Existência da reserva na blockchain.
- Valor da reserva.
- Carteira do motorista.
- Estado financeiro do trecho.

### Estados financeiros

| Estado | Significado |
|---|---|
| COMPROMETIDO | Créditos reservados |
| PAGO | Créditos transferidos ao motorista |
| REEMBOLSADO | Reserva financeiramente cancelada |

O estado REEMBOLSADO também pode representar um cancelamento com retenção parcial.

O utilitário utiliza o cadastro local para identificar a carteira, mas consulta os valores financeiros diretamente no contrato.

### 18.3. Localizar uma reserva nos arquivos JSON

```bash
grep -n -B 5 -A 20 'UUID_DA_RESERVA' dados/EMP_*.json
```

### 18.4. Consultar as reservas compostas de um passageiro

```bash
python3 - <<'PY'
import json

with open("dados/EMP_A.json") as f:
    dados = json.load(f)

for id, reserva in dados.get("reservasCompostas", {}).items():
    if reserva.get("passageiro") == "EMP_A:Gun":
        print("ID:", id)
        print("Transacao:", reserva.get("transacaoId"))
        print("Estado:", reserva.get("estado"))
        print("----------------------------")
PY
```

Essas consultas permitem comparar os estados operacionais locais com os registros financeiros da blockchain.

---

## 19. Testes automatizados

Os testes automatizados foram desenvolvidos em Python para reproduzir o comportamento de clientes reais.

Eles utilizam o mesmo protocolo TCP da aplicação Java, incluindo cadastro, autenticação, tokens de sessão e operações financeiras.

Não é necessário instalar bibliotecas Python externas.

### Arquivos

```text
vaijunto/src/Test/teste_vaijunto.py
vaijunto/src/Test/teste_infraestrutura.py
```

### IMPORTANTE

Os testes de integração criam usuários, carteiras, corridas e transações reais no ambiente acadêmico.

Esses dados permanecem armazenados após a execução.

Recomenda-se utilizar um ambiente de teste separado caso seja necessário preservar os dados existentes.

### 19.1. Verificar a sintaxe dos scripts

```bash
python3 -m py_compile \
    vaijunto/src/Test/teste_vaijunto.py \
    vaijunto/src/Test/teste_infraestrutura.py
```

### 19.2. Executar todos os testes de integração

Com os seis containers ativos:

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py -v
```

O parâmetro `-u` permite acompanhar as mensagens sem buffering.

### 19.3. Teste de identidade e autenticação

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_identity -v
```

Verifica tentativas de utilização indevida de tokens de sessão.

### 19.4. Teste de gasto duplo

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_double_spend -v
```

Simula duas reservas concorrentes cujo valor total ultrapassa o saldo disponível do passageiro.

### 19.5. Teste de cancelamento tardio

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_late_cancel -v
```

Verifica o reembolso de 80% e a retenção de 20%.

### 19.6. Teste de pagamento composto

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_composite_payment -v
```

Verifica:

- Cadastro dos participantes.
- Publicação dos trechos.
- Busca do itinerário.
- Reserva composta.
- Comprometimento financeiro.
- Início e conclusão das corridas.
- Manutenção dos créditos comprometidos após o primeiro trecho.
- Pagamento conjunto após o último trecho.
- Ausência de pagamento duplicado.

### 19.7. Teste de reputação

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_reputation -v
```

Exercita avaliações, reputação, rejeição de avaliações duplicadas e contestações.

### 19.8. Teste de concordância entre validadores

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py \
    Tests.test_ledger_agreement -v
```

Compara os hashes e as raízes criptográficas de um mesmo bloco nos três validadores.

### 19.9. Testes de infraestrutura

#### Consenso

```bash
python3 -u vaijunto/src/Test/teste_infraestrutura.py consenso
```

#### Falha de uma empresa

```bash
python3 -u vaijunto/src/Test/teste_infraestrutura.py \
    falha-empresa --autorizar-parada
```

#### Falha de um validador

```bash
python3 -u vaijunto/src/Test/teste_infraestrutura.py \
    falha-validador --autorizar-parada
```

#### Auditoria de uma transação

```bash
python3 -u vaijunto/src/Test/teste_infraestrutura.py \
    auditoria --hash HASH_DA_TRANSACAO
```

Os testes de falha interrompem temporariamente containers Docker.

### 19.10. Salvar os resultados dos testes

```bash
python3 -u vaijunto/src/Test/teste_vaijunto.py -v 2>&1 \
    | tee resultado_testes.log
```

### 19.11. Investigar falhas

Caso um teste apresente erro, consulte os logs dos servidores envolvidos:

```bash
for node in a b c; do
    echo "===== SERVIDOR $node ====="
    docker logs --since 10m servidor-$node 2>&1 \
        | grep -viE 'sincroniza|Índice recebido|Rota:'
done
```

Os testes podem levar vários minutos devido às operações blockchain e à comunicação distribuída.

Uma falha pode indicar um problema no sistema, indisponibilidade do ambiente ou incompatibilidade de uma expectativa do teste.

---

## 20. Emulação de falhas

### 20.1. Interromper uma empresa

```bash
docker stop servidor-b
```

A interrupção do servidor Java não interrompe diretamente seu respectivo validador blockchain.

Operações que dependam da empresa indisponível poderão falhar ou permanecer pendentes.

### Restaurar a empresa

```bash
docker start servidor-b
```

### 20.2. Interromper um validador

```bash
docker stop vaijunto-node-b
```

Consulte a altura da blockchain nos validadores restantes para observar o comportamento do consenso.

### Restaurar o validador

```bash
docker start vaijunto-node-b
```

Após a restauração, compare novamente as alturas e os hashes dos blocos.

### 20.3. Verificar sincronização

```bash
for port in 8545 8546 8547; do
    echo "===== RPC $port ====="
    curl -sS --max-time 5 -X POST http://localhost:$port \
        -H "Content-Type: application/json" \
        -d '{"jsonrpc":"2.0","method":"eth_blockNumber","params":[],"id":1}'
    echo
done
```

### 20.4. Adulteração de histórico

A integridade do ledger pode ser investigada comparando:

- Hash do bloco.
- Hash do bloco anterior.
- Raiz das transações.
- Raiz dos recibos.
- Raiz do estado.

A adulteração direta de arquivos RocksDB pode corromper o banco local e impedir a inicialização do nó.

Esse comportamento, isoladamente, não comprova a rejeição de um bloco adulterado pelo consenso.

Experimentos de adulteração devem ser realizados em cópias descartáveis do ambiente, preservando os dados utilizados na demonstração principal.

### 20.5. Execução em computadores distintos

A configuração atual utiliza uma rede Docker bridge local.

Para distribuir as empresas e validadores em computadores diferentes, é necessário configurar:

- Endereços IP acessíveis entre computadores.
- Portas TCP e REST dos servidores.
- Endpoints RPC dos validadores.
- Comunicação P2P entre os nós Besu.
- Bootnodes acessíveis pela rede.
- Mesmo Genesis em todos os validadores.
- Chaves individuais dos validadores.
- Endereços consistentes dos contratos.

O Makefile permite configurar os endpoints blockchain individualmente por meio de:

```text
BESU_RPC_URL_A
BESU_RPC_URL_B
BESU_RPC_URL_C
```

Também é possível ajustar os endereços dos parceiros:

```text
PEERS_A
PEERS_B
PEERS_C
```

A configuração distribuída em computadores físicos distintos deve ser validada de acordo com a infraestrutura de rede disponível.

---

## 21. Persistência dos dados

O projeto utiliza diretórios persistentes compartilhados entre o ambiente local e os containers.

| Diretório | Conteúdo |
|---|---|
| dados/ | Usuários, corridas, vagas e reservas |
| wallets/ | Carteiras criptografadas |
| contracts/ | Contratos e endereços implantados |
| besu/node-a/data/ | Banco e configuração local do Node A |
| besu/node-b/data/ | Banco e configuração local do Node B |
| besu/node-c/data/ | Banco e configuração local do Node C |
| target/ | Arquivos gerados pelo Maven |

### Dados locais das empresas

```text
dados/EMP_A.json
dados/EMP_B.json
dados/EMP_C.json
```

Os dados locais são utilizados para armazenar informações operacionais e estados intermediários das reservas distribuídas.

Os saldos financeiros possuem sua fonte de verdade na blockchain.

### Encerrar o ambiente

```bash
make stop-all
docker compose -f besu/docker-compose.yml stop
```

### Retomar o ambiente

```bash
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
export BESU_RPC_URL=http://localhost:8545

docker compose -f besu/docker-compose.yml up -d

make remove-all
make run-all
```

### Cuidados importantes

- Não apague as carteiras para resolver problemas de autenticação.
- Não reimplante contratos indiscriminadamente.
- Não altere o Genesis de uma blockchain existente.
- Não restaure arquivos internos do RocksDB pelo Git enquanto os validadores estiverem ativos.
- Não edite manualmente saldos financeiros nos arquivos JSON.
- Realize backups consistentes com os processos parados antes de operações destrutivas.

Os caminhos absolutos de carteiras persistidos nos cadastros podem exigir ajustes caso o projeto seja transferido para outro diretório ou computador.

---

## 22. Solução de problemas

### Variável WALLET_PASSWORD não configurada

Configure novamente:

```bash
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
```

Caso os servidores já tenham sido criados sem as variáveis, recrie-os:

```bash
make remove-all
make run-all
```

Reiniciar um container existente não atualiza suas variáveis de ambiente.

### Verificar as variáveis dentro dos containers

```bash
for node in a b c; do
    echo "===== SERVIDOR $node ====="

    docker exec servidor-$node sh -c '
        for var in WALLET_PASSWORD USER_WALLET_PASSWORD COMPANY_WALLET_PASSWORD; do
            if [ -n "$(printenv "$var")" ]; then
                echo "$var: CONFIGURADA"
            else
                echo "$var: AUSENTE"
            fi
        done
    '
done
```

### Variável BESU_RPC_URL não configurada

```bash
export BESU_RPC_URL=http://localhost:8545
```

### Connection refused

Verifique se os containers estão ativos:

```bash
docker ps -a
```

Verifique também a porta utilizada pelo cliente.

### No such container

Caso os servidores ainda não tenham sido criados:

```bash
make run-all
```

### Container com nome já existente

```bash
make remove-all
make run-all
```

### Falha ao salvar os dados

Consulte os logs da empresa responsável:

```bash
docker logs --tail 200 servidor-b
```

Essa mensagem pode representar uma falha de persistência ou uma falha posterior durante o registro blockchain.

Verifique especialmente as variáveis de senha.

### Saldo insuficiente

Consulte o saldo disponível pela aplicação e adicione créditos suficientes antes de realizar uma nova reserva.

O saldo comprometido não pode ser utilizado em outra reserva.

### Transação pendente de confirmação

Consulte:

- Logs dos servidores envolvidos.
- Estado da reserva nos arquivos JSON.
- Recibo da transação blockchain, quando o hash estiver disponível.
- Produção de blocos dos validadores.

Evite repetir imediatamente a reserva, pois a operação anterior pode ter sido executada financeiramente.

### Saldo comprometido após cancelamento

Consulte o identificador financeiro da reserva e seu estado diretamente na blockchain.

O saldo comprometido pode pertencer a outra reserva anterior.

Não emita créditos adicionais apenas para compensar uma inconsistência sem investigar sua origem.

### Classe de teste Java não encontrada

Compile os testes:

```bash
mvn test-compile
```

Execute utilizando:

```bash
-Dexec.classpathScope=test
```

### Avisos SLF4J

Mensagens relacionadas à ausência de um provider SLF4J representam avisos da infraestrutura de logging.

Não indicam, isoladamente, uma falha na blockchain.

### Verificar memória e armazenamento

```bash
free -h
df -h
docker stats --no-stream
```

---

## 23. Estrutura do projeto

```text
VAIJUNTO3/
├── besu/
│   ├── docker-compose.yml
│   ├── genesis.json
│   ├── node-a/
│   ├── node-b/
│   └── node-c/
│
├── contracts/
│   ├── ContratoVAIJUNTO.sol
│   ├── RegistroOcorrencias.sol
│   ├── ContratoVAIJUNTO.v2.address
│   └── RegistroOcorrencias.address
│
├── dados/
│   ├── EMP_A.json
│   ├── EMP_B.json
│   └── EMP_C.json
│
├── wallets/
│   ├── administrador.json
│   ├── empresas/
│   └── usuarios/
│
├── vaijunto/
│   └── src/
│       ├── App/
│       ├── Blockchain/
│       ├── Server/
│       ├── model/
│       └── Test/
│           ├── testeblockchain.java
│           ├── VerificarReservaDireta.java
│           ├── teste_vaijunto.py
│           └── teste_infraestrutura.py
│
├── Dockerfile
├── Makefile
├── pom.xml
└── README.md
```

### Principais classes

| Classe | Responsabilidade |
|---|---|
| Aplicacao.java | Interface interativa do cliente |
| servicosClient.java | Entrada e apresentação de dados |
| Servidor.java | Processamento das solicitações TCP |
| servicosServidor.java | Regras de negócio |
| Consorcio.java | Comunicação e coordenação distribuída |
| PersistenciaJson.java | Persistência local |
| ServicoBlockchain.java | Integração com o contrato principal |
| ServicoRegistroOcorrencias.java | Integração com o contrato de ocorrências |
| PrepararCarteiras.java | Criação e recuperação de carteiras |
| ConfigurarEmpresas.java | Autorização e financiamento institucional |
| GerenciadorCarteiras.java | Gerenciamento das carteiras individuais |
| GerenciadorCarteirasEmpresas.java | Gerenciamento das carteiras empresariais |
| GerenciadorCarteiraAdministrativa.java | Gerenciamento da carteira administrativa |

---

## 24. Limitações e validações

### Funcionalidades validadas manualmente

- Inicialização da blockchain.
- Comunicação entre empresas.
- Cadastro e autenticação.
- Criação e reutilização de carteiras.
- Emissão e consulta de créditos.
- Rejeição de reserva por saldo insuficiente.
- Reserva direta entre empresas.
- Cancelamento e reembolso de reserva direta.
- Nova reserva após cancelamento.
- Reserva composta envolvendo empresas diferentes.
- Comprometimento financeiro dos trechos.
- Cancelamento e reembolso de reserva composta.
- Liberação das vagas após cancelamento.
- Início e conclusão de corridas.
- Pagamento conjunto aos motoristas após a conclusão do último trecho.
- Consulta independente de saldos e reservas financeiras.

### Funcionalidades implementadas com validação pendente ou parcial

- Gasto duplo em solicitações concorrentes.
- Retenção financeira por cancelamento tardio.
- Avaliações e reputação.
- Contestações.
- Denúncias e ausências alegadas.
- Recuperação automática de determinados estados intermediários.
- Falha e recuperação de validadores.
- Auditoria completa do histórico de usuários.
- Migração de identidade entre empresas.
- Demonstração de adulteração do ledger.
- Execução em computadores físicos distintos.

Os testes automatizados foram disponibilizados para auxiliar a avaliação dessas funcionalidades, mas a suíte completa não foi certificada após todas as alterações finais.

---

## Guia rápido de execução

Para reutilizar o ambiente existente:

```bash
# 1. Configurar as variáveis
export WALLET_PASSWORD=1234
export USER_WALLET_PASSWORD=1234
export COMPANY_WALLET_PASSWORD=1234
export BESU_RPC_URL=http://localhost:8545

# 2. Iniciar a blockchain
docker compose -f besu/docker-compose.yml up -d

# 3. Compilar
mvn compile
mvn test-compile

# 4. Preparar ou recuperar as carteiras
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.Blockchain.PrepararCarteiras

# 5. Recriar os servidores
make remove-all
make run-all

# 6. Conferir os containers
docker ps

# 7. Executar o cliente da EMP_A
mvn exec:java \
    -Dexec.mainClass=vaijunto.src.App.Aplicacao \
    -Dexec.args="localhost 5000"
```

Caso os contratos ainda não estejam implantados em uma rede nova, execute os procedimentos da seção 9 antes de iniciar os servidores.

---

## Considerações finais

O VAIJUNTO3 demonstra a integração de um sistema distribuído de caronas com uma blockchain privada, permitindo que empresas independentes compartilhem registros financeiros e executem regras comuns por meio de contratos inteligentes.

A solução combina coordenação distribuída de reservas, autenticação, identidades criptográficas, persistência local, consenso e auditoria financeira.

O projeto possui finalidade acadêmica e foi desenvolvido para demonstrar conceitos de sistemas distribuídos e blockchain, não sendo destinado à utilização comercial ou ao armazenamento de ativos financeiros reais.