# VAIJUNTO3 — Consórcio Distribuído de Caronas

## Apresentação

O VaiJunto é um sistema cliente-servidor distribuído para gerenciamento de caronas compartilhadas. Originalmente desenvolvido como um sistema centralizado, o projeto evoluiu para um consórcio de empresas independentes e, em sua terceira versão, passou a incorporar uma blockchain privada para gerenciamento de identidades, créditos, transações financeiras e registros de corridas.

Cada empresa mantém seu próprio servidor, seus usuários, suas corridas e seus dados locais, permitindo que passageiros realizem reservas envolvendo diferentes empresas de maneira integrada.

O sistema combina comunicação TCP/IP, APIs REST, persistência JSON, contratos inteligentes e mecanismos de transações distribuídas inspirados no protocolo Two-Phase Commit (2PC).

**Repositório original:** https://github.com/San-Tana/VAIJUNTO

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
- Registro de participantes na blockchain.
- Avaliações, reputação e contestações.
- Registro de ocorrências e ausências alegadas.
- Autenticação por tokens de sessão.
- Reconciliação de operações distribuídas pendentes.
- Persistência compartilhada entre o ambiente local e os containers.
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
| JUnit 5 | Infraestrutura de testes |

---

## 3. Arquitetura do sistema

O sistema é dividido em três camadas principais:

- **Aplicação cliente:** interface interativa utilizada pelos passageiros e motoristas.
- **Consórcio de empresas:** servidores responsáveis pelo gerenciamento das corridas, usuários e reservas distribuídas.
- **Blockchain:** infraestrutura compartilhada responsável pelos registros de identidade, operações financeiras e eventos.

```mermaid
flowchart TD
    Cliente[Aplicação Cliente]

    Cliente -->|TCP| A[EMP_A]
    Cliente -->|TCP| B[EMP_B]
    Cliente -->|TCP| C[EMP_C]

    A <-->|REST| B
    B <-->|REST| C
    C <-->|REST| A

    A --> Blockchain
    B --> Blockchain
    C --> Blockchain

    subgraph Blockchain[Blockchain Privada Besu]
        NA[Validador A]
        NB[Validador B]
        NC[Validador C]

        NA <--> NB
        NB <--> NC
        NC <--> NA

        Contrato[ContratoVAIJUNTO]
        Ocorrencias[RegistroOcorrencias]
    end

    A --> DA
