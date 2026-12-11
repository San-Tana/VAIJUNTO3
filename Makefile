
IMAGE = vaijunto-server

# Rede compartilhada com os nós Besu
DOCKER_NETWORK = vaijunto-besu

# Mesmo diretório-base utilizado no host
CONTAINER_WORKDIR = $(CURDIR)

# Diretórios persistentes do projeto
DADOS_DIR = $(CURDIR)/dados
WALLETS_DIR = $(CURDIR)/wallets
CONTRACTS_DIR = $(CURDIR)/contracts

# Endereços RPC dos respectivos nós Besu
BESU_RPC_URL_A ?= http://vaijunto-node-a:8545
BESU_RPC_URL_B ?= http://vaijunto-node-b:8545
BESU_RPC_URL_C ?= http://vaijunto-node-c:8545

# Portas TCP
PORT_A = 5000
PORT_B = 5001
PORT_C = 5002

# Portas REST
PORT_REST_A = 8081
PORT_REST_B = 8082
PORT_REST_C = 8083

# Endereços dos servidores parceiros
PEERS_A = http://servidor-b:$(PORT_REST_B),http://servidor-c:$(PORT_REST_C)
PEERS_B = http://servidor-a:$(PORT_REST_A),http://servidor-c:$(PORT_REST_C)
PEERS_C = http://servidor-a:$(PORT_REST_A),http://servidor-b:$(PORT_REST_B)

.PHONY: build verificar-rede preparar-diretorios run-a run-b run-c run-all stop-a stop-b stop-c stop-all remove-a remove-b remove-c remove-all clean test-blockchain

# Verifica se a rede do Besu existe
verificar-rede:
	docker network inspect $(DOCKER_NETWORK) >/dev/null

# Garante a existência dos diretórios persistentes
preparar-diretorios:
	mkdir -p "$(DADOS_DIR)"
	mkdir -p "$(WALLETS_DIR)/usuarios"
	mkdir -p "$(WALLETS_DIR)/empresas"

# Compilação da imagem Docker
build:
	docker build -t $(IMAGE) .

# Inicialização do servidor A
run-a: verificar-rede preparar-diretorios build
	docker run -d --name servidor-a \
	--network $(DOCKER_NETWORK) \
	--workdir "$(CONTAINER_WORKDIR)" \
	-v "$(DADOS_DIR):$(CONTAINER_WORKDIR)/dados" \
	-v "$(WALLETS_DIR):$(CONTAINER_WORKDIR)/wallets" \
	-v "$(CONTRACTS_DIR):$(CONTAINER_WORKDIR)/contracts:ro" \
	-e WALLET_PASSWORD \
	-e USER_WALLET_PASSWORD \
	-e COMPANY_WALLET_PASSWORD \
	-e BESU_RPC_URL="$(BESU_RPC_URL_A)" \
	-p $(PORT_A):$(PORT_A) \
	-p $(PORT_REST_A):$(PORT_REST_A) \
	$(IMAGE) EMP_A $(PORT_A) $(PORT_REST_A) $(PEERS_A)

# Inicialização do servidor B
run-b: verificar-rede preparar-diretorios build
	docker run -d --name servidor-b \
	--network $(DOCKER_NETWORK) \
	--workdir "$(CONTAINER_WORKDIR)" \
	-v "$(DADOS_DIR):$(CONTAINER_WORKDIR)/dados" \
	-v "$(WALLETS_DIR):$(CONTAINER_WORKDIR)/wallets" \
	-v "$(CONTRACTS_DIR):$(CONTAINER_WORKDIR)/contracts:ro" \
	-e WALLET_PASSWORD \
	-e USER_WALLET_PASSWORD \
	-e COMPANY_WALLET_PASSWORD \
	-e BESU_RPC_URL="$(BESU_RPC_URL_B)" \
	-p $(PORT_B):$(PORT_B) \
	-p $(PORT_REST_B):$(PORT_REST_B) \
	$(IMAGE) EMP_B $(PORT_B) $(PORT_REST_B) $(PEERS_B)

# Inicialização do servidor C
run-c: verificar-rede preparar-diretorios build
	docker run -d --name servidor-c \
	--network $(DOCKER_NETWORK) \
	--workdir "$(CONTAINER_WORKDIR)" \
	-v "$(DADOS_DIR):$(CONTAINER_WORKDIR)/dados" \
	-v "$(WALLETS_DIR):$(CONTAINER_WORKDIR)/wallets" \
	-v "$(CONTRACTS_DIR):$(CONTAINER_WORKDIR)/contracts:ro" \
	-e WALLET_PASSWORD \
	-e USER_WALLET_PASSWORD \
	-e COMPANY_WALLET_PASSWORD \
	-e BESU_RPC_URL="$(BESU_RPC_URL_C)" \
	-p $(PORT_C):$(PORT_C) \
	-p $(PORT_REST_C):$(PORT_REST_C) \
	$(IMAGE) EMP_C $(PORT_C) $(PORT_REST_C) $(PEERS_C)

# Inicialização dos três servidores
run-all: run-a run-b run-c

# Parada dos servidores
stop-a:
	docker stop servidor-a

stop-b:
	docker stop servidor-b

stop-c:
	docker stop servidor-c

stop-all:
	-docker stop servidor-a
	-docker stop servidor-b
	-docker stop servidor-c

# Remoção individual dos containers
remove-a:
	docker rm -f servidor-a

remove-b:
	docker rm -f servidor-b

remove-c:
	docker rm -f servidor-c

# Remoção de todos os servidores
remove-all:
	-docker rm -f servidor-a
	-docker rm -f servidor-b
	-docker rm -f servidor-c

# Limpeza dos arquivos de compilação locais
clean:
	rm -rf target

# Teste de conexão com a blockchain
test-blockchain:
	mvn exec:java \
		-Dexec.mainClass=vaijunto.src.Test.testeblockchain \
		-Dexec.classpathScope=test
