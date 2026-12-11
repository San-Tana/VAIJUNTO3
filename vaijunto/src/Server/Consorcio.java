
package vaijunto.src.Server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.google.gson.reflect.TypeToken;

import vaijunto.src.model.*;
import vaijunto.src.Blockchain.*;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDateTime;
import java.math.BigInteger;

import org.web3j.protocol.core.methods.response.TransactionReceipt;

public final class Consorcio {
    private final String empresa;
    private final List<URI> parceiros;

    // Associa o identificador de uma empresa ao seu endereço.
    private final Map<String, URI> enderecos = new ConcurrentHashMap<>();

    private final Map<String, Oferta> indice = new HashMap<>();

    // Protege a substituicao completa do indice.
    private final Object travaIndice = new Object();

    // Um mapa das cidades disponíveis
    private final Map<String, cidade> mapaCidades = new HashMap<>();

    // Itinerários compostos oferecidos e gerenciados por esse Consórcio.
    private final Map<String, corridaComposta> compostas = new ConcurrentHashMap<>();
    
    // Permite recuperar os dados completos de cada etapa a partir do ID da composta.
    private final Map<String, List<TrechoDisponivel>> etapasCompostas = new ConcurrentHashMap<>();

    // Itinerários compostos que já foram efetivamente reservados
    private final Map<String, ReservaComposta> reservasCompostas = new ConcurrentHashMap<>();

    // Envia requisições aos parceiros.
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)) // Limita o tempo de estabelecimento da conexão
            .build();

    // Realiza a sincronização periódica e processa notificações de atualização.
    private final ScheduledExecutorService sincronizador =
            Executors.newSingleThreadScheduledExecutor();

    // Executa consultas aos proprietários das corridas em paralelo.
    private final ExecutorService consultas = Executors.newFixedThreadPool(10);

    // Cria um identificador aleatório para esta execução do servidor.
    private final String instancia = UUID.randomUUID().toString();

    // Contador de alterações no índice local.
    private long revisaoLocal = 0;
    // Guarda uma cópia do último conjunto de ofertas locais para verificar se ele mudou.
    private Map<String, Oferta> ultimoIndiceLocal = Map.of();

    // descreve os dados mínimos necessários para pesquisar uma corrida:
    // - empresa proprietária;
    // - ID local da corrida;
    // - sequência de cidades da rota.
    private record Oferta(String empresa, String id, List<String> cidades) {
        String chave() {
            return empresa + ":" + id;
        }
    }

    // Representa a resposta do endpoint '/api/status.'
    private record Status(String empresa) {}

    // Representa uma fotografia do índice de uma empresa em determinado momento. Contém:
    // - Identidade da empresa
    // - Identificador da instância
    // - Revisão do índice
    // - Lista de ofertas.
    private record Snapshot(
            String empresa,
            String instancia,
            long revisao,
            List<Oferta> ofertas) {}

    // Representa os dados atuais de uma corrida obtidos diretamente no servidor proprietário.
    public record Detalhes(
            String empresa,
            String id,
            boolean disponivel,
            int preco,
            String horario,
            String motorista,
            int vagas) {}
    
    // Representa trechos possiveis para uma corrida
    private record ConsultaTrecho(
            String proprietario,
            String origem,
            String destino) {}

    // Representa uma corrida confirmada para determinado trecho.
    public record TrechoDisponivel(
            Detalhes detalhes,
            String origem,
            String destino) {} 

    private record CaminhoEncontrado(
        List<TrechoDisponivel> trechos,
        List<String> paradas) {}

    // Representa a solicitação de uma reserva de corrida
    private record SolicitacaoReserva(
            String passageiro,
            String idCorrida,
            String origem,
            String destino) {}

    public record ReservaComposta(
        String idComposta,
        String transacaoId,
        String passageiro,
        List<TrechoDisponivel> etapas,
        List<String> etapasConfirmadas,
        List<String> etapasCanceladas,
        String estado,
        String hashTransacaoBlockchain,
        String hashCancelamentoBlockchain
    ) {
    
        // Compatibilidade com o construtor antigo de quatro parâmetros.
        public ReservaComposta(
                String idComposta,
                String transacaoId,
                String passageiro,
                List<TrechoDisponivel> etapas) {
    
            this(
                idComposta,
                transacaoId,
                passageiro,
                etapas,
                new ArrayList<>(),
                new ArrayList<>(),
                "PREPARADA",
                null,
                null
            );
        }
    
        // Compatibilidade com o construtor antigo de sete parâmetros.
        public ReservaComposta(
                String idComposta,
                String transacaoId,
                String passageiro,
                List<TrechoDisponivel> etapas,
                List<String> etapasConfirmadas,
                String estado,
                String hashTransacaoBlockchain) {
    
            this(
                idComposta,
                transacaoId,
                passageiro,
                etapas,
                etapasConfirmadas,
                new ArrayList<>(),
                estado,
                hashTransacaoBlockchain,
                null
            );
        }
    
        // Protege contra campos nulos em snapshots antigos.
        public ReservaComposta {
            if (etapasConfirmadas == null) {
                etapasConfirmadas = new ArrayList<>();
            }
    
            if (etapasCanceladas == null) {
                etapasCanceladas = new ArrayList<>();
            }
        }
    }
    
    

    // Representa a posição de uma corrida dentro de uma reserva financeira.
    public record DadosTrechoReserva(
            String transacaoId,
            String passageiro,
            String idCorrida,
            int indice,
            String estado
    ) {}

    private record RespostaReserva(String resposta) {}

    private enum ResultadoValidacaoFinanceira {
        CONFIRMADA,
        AUSENTE,
        INCONSISTENTE
    }

    private record SolicitacaoTransacao(
        String transacaoId,
        String passageiro,
        String idCorrida,
        String origem,
        String destino) {}

    public record SolicitacaoCancelamento(
        String passageiro,
        String idCorrida) {}

    // Diferente de erros, representa a estrutura JSON da resposta.
    private record Erro(String erro) {}

    // Preserva informações de tipo da lista de objetos Detalhes 
    private static final Type TIPO_DETALHES = new TypeToken<List<Detalhes>>() {}.getType();


    // Construtor recebe a identidade da empresa, a porta REST e a lista de parceiros
    public Consorcio(String empresa, int portaRest, List<URI> parceiros) throws IOException {
        this.empresa = Objects.requireNonNull(empresa); // Impede a inicialização com uma empresa nula.
        this.parceiros = List.copyOf(parceiros); // Cria uma cópia imutável da lista de parceiros.

        // Carrega os arquivos salvos uma segunda vez para recuperar reservasCompostas, 
        // evitando criar uma lista separada só para persistência
        PersistenciaJson.Snapshot snapshot = PersistenciaJson.carregar(empresa);

        if (snapshot != null && snapshot.reservasCompostas != null) {
            reservasCompostas.putAll(snapshot.reservasCompostas);
        }

        servicosServidor.configurarReservasCompostas(reservasCompostas);

        // InetSocketAddress representa a porta em que o servidor vai escutar.
        HttpServer servidor = HttpServer.create(new InetSocketAddress(portaRest), 0); 

        // Identifica a empresa
        servidor.createContext("/api/status", ex -> {
            if (!verificarMetodo(ex, "GET")) return;

            responder(ex, 200, new Status(this.empresa));
        });
        
        // Fornece as ofertas locais
        servidor.createContext("/api/index", this::enviarIndice);

        // Fornece detalhes atuais de várias corridas
        servidor.createContext("/api/corridas", this::enviarCorridas);

        // Recebe uma notificação de que pode haver alterações
        servidor.createContext("/api/atualizar", this::receberAviso);
        
        // Revisa o histórico de corridas de um usuário
        servidor.createContext("/api/historico", this::enviarHistorico);

        servidor.createContext("/api/reservar", this::reservar);

        servidor.createContext("/api/cancelar", this::cancelar);

        servidor.createContext("/api/reserva/preparar", this::prepararReserva);
        servidor.createContext("/api/reserva/confirmar", this::confirmarReserva);
        servidor.createContext("/api/reserva/abortar", this::abortarReserva);
        servidor.createContext("/api/reserva/cancelar", this::cancelarReservaComposta);

        servidor.createContext("/api/reserva/trecho", this::consultarTrechoReserva);

        // Permite que as requisições HTTP sejam tratadas por várias threads 
        servidor.setExecutor(Executors.newFixedThreadPool(10));

        // Inicia efetivamente o servidor.
        servidor.start();

        // Agenda a sincronização para começar imediatamente e repetir a cada cinco segundos após a execução anterior terminar.
        sincronizador.scheduleWithFixedDelay(
                this::sincronizar,
                0, 5, TimeUnit.SECONDS);

        // Reconcilia periodicamente as corridas pendentes na blockchain.
        sincronizador.scheduleWithFixedDelay(
                servicosServidor::reconciliarCorridasBlockchain,
                10, 30, TimeUnit.SECONDS);

        sincronizador.scheduleWithFixedDelay(
            this::reconciliarReservasCompostas,
            15, 30, TimeUnit.SECONDS);

        System.out.println("REST de " + empresa + " na porta " + portaRest);
    }

    // Retorna o identificador da empresa
    public String empresa() {
        return empresa;
    }

    public Map<String, ReservaComposta> obterMapaReservasCompostas() {
        return reservasCompostas;
    }

    // Chamado depois de publicar ou alterar corridas locais. Avisa os parceiros sobre mudanças
    public void publicou() {
        atualizarLocal(); // Atualiza o próprio índice 

        // A notificação é executada em uma tarefa separada, sem obrigar a operação principal do cliente a esperar por todos os parceiros.
        sincronizador.execute(() -> {
            for (URI parceiro : parceiros) {
                try {
                    // 1. Constrói o endereço /api/atualizar do parceiro.
                    // 2. Define um timeout para a requisição.
                    // 3. Cria uma requisição POST sem corpo.
                    // 4. Constrói o objeto HttpRequest. 
                    HttpRequest req = HttpRequest.newBuilder(
                            parceiro.resolve("/api/atualizar"))
                            .timeout(Duration.ofSeconds(2))
                            .POST(HttpRequest.BodyPublishers.noBody())
                            .build();
                    
                    // Envia a requisição e descarta o corpo da resposta.
                    http.send(req, HttpResponse.BodyHandlers.discarding());
                
                    // A interrupção é preservada e encerra o trabalho atual.
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (IOException e) {
                    System.err.println("Aviso nao entregue: " + parceiro);
                }
            }
        });
    }

    // Constrói um snapshot local coerente.
    private void atualizarLocal() {
        // Cria um mapa temporário para construir o novo índice sem alterar o índice compartilhado a cada corrida encontrada.
        Map<String, Oferta> atuais = new HashMap<>();

        // Consulta o serviço responsável pelas corridas locais
        for (corrida c : servicosServidor.listarCorridasLocais()) {
            if (!c.aceitaReservas()) continue; // Corridas finalizadas são ignoradas

            // constrói a rota:
            List<String> rota = new ArrayList<>(c.getParadas());

            // Cria a oferta com uma cópia imutável da rota e armazenamos a oferta no mapa temporário.
            // Usamos 'List.copyOf(rota)' para impedir que uma alteração posterior na lista original modifique silenciosamente os dados da oferta.
            Oferta oferta = new Oferta(empresa, c.getID(), List.copyOf(rota));
            atuais.put(oferta.chave(), oferta);

            System.out.println( "Corrida: " + c.getID() + " | Rota: " + c.getParadas());
        }

        /* Funciona como um cadeado: enquanto uma thread está executando uma seção protegida, 
        outra thread que precise do mesmo cadeado deve esperar. Não bloqueia diretamente os outros servidores da rede. */
        synchronized (travaIndice) {
            if (atuais.equals(ultimoIndiceLocal)) {
                return;
            }

            indice.entrySet().removeIf(e -> e.getValue().empresa().equals(empresa));

            indice.putAll(atuais);

            ultimoIndiceLocal = Map.copyOf(atuais);
            revisaoLocal++;

            reconstruirMapa();
        }

        System.out.println("=== ÍNDICE LOCAL ===");

        synchronized (travaIndice) {
            for (Oferta o : indice.values()) {
                System.out.println(o.chave() + " -> " + o.cidades());
            }
        }
    }

    // Atualiza todos os parceiros em sequencia.
    private void sincronizar() {
        try {
            System.out.println("[" + empresa + "] Executando sincronização...");
            atualizarLocal();

            for (URI parceiro : parceiros)
                atualizarParceiro(parceiro);

        } catch (RuntimeException e) {
            System.err.println("Erro na sincronizacao: " + e.getMessage());
        }
    }

    // Faz a comunicação de leitura com um parceiro.
    private void atualizarParceiro(URI parceiro) {
        try {
            System.out.println("Sincronizando com: " + parceiro);

            // envia uma requisição HTTP GET e devolve a resposta
            HttpResponse<String> statusResp = get(parceiro.resolve("/api/status"));

            // Abandona a tentativa se o parceiro não responder com HTTP 200 (OK)
            if (statusResp.statusCode() != 200) {
                falhaParceiro(parceiro, "Falha ao consultar status");
                return;
            }

            // Converte o corpo JSON em um objeto 'Status'.
            Status status = AdaptadorJson.ler(statusResp.body(), Status.class);

            // Verifica status ausente, sem identidade ou se é o próprio servidor.
            if (status == null || vazio(status.empresa()) || status.empresa().equals(empresa))
                return;

            String proprietario = status.empresa();

            // Busca o snapshot das ofertas do parceiro.
            HttpResponse<String> resp = get(parceiro.resolve("/api/index"));
            if (resp.statusCode() != 200) {
                falhaParceiro(parceiro, "Falha ao consultar índice");
                return;
            }

            // JSON é convertido em um 'Snapshot'.
            Snapshot snapshot = AdaptadorJson.ler(resp.body(), Snapshot.class);

            // Verifica se é um Snapshot válido
            if (!validarSnapshot(snapshot, proprietario)) {
                System.err.println("Indice invalido: " + proprietario);
                return;
            }

            Map<String, Oferta> novas = new HashMap<>();
            
            // Transforma a lista recebida em um mapa
            for (Oferta o : snapshot.ofertas())
                novas.put(o.chave(), o);

            // Remove as ofertas antigas do parceiro e coloca as novas sob a mesma trava
            synchronized (travaIndice) {
                indice.entrySet().removeIf(e -> e.getValue().empresa().equals(proprietario));

                indice.putAll(novas);

                // Guarda o endereço do proprietário
                enderecos.put(proprietario, parceiro);

                reconstruirMapa();
            }

            System.out.println("Índice recebido de: " + parceiro);
        
        // A thread foi interrompida; preservamos esse estado.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

        // Houve falha de comunicação.
        } catch (IOException e) {
            falhaParceiro(parceiro, "Falha de rede");
        
        // Ocorreu um erro inesperado no processamento
        } catch (RuntimeException e) {
            System.err.println("Resposta invalida de " + parceiro + ": " + e.getMessage());
        }
    }

    private void falhaParceiro(URI parceiro, String motivo) {
        removerParceiroIndisponivel(parceiro);
        System.err.println(motivo + ": " + parceiro);
    }

    private void removerParceiroIndisponivel(URI parceiro) {
        synchronized (travaIndice) {
            // Descobre qual empresa estava associada a esse endereço.
            String proprietario = enderecos.entrySet().stream()
                .filter(e -> e.getValue().equals(parceiro))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);

            // Se nunca conseguimos registrar esse parceiro, não há nada a remover.
            if (proprietario == null) {
                return;
            }

            // Remove as ofertas pertencentes ao parceiro.
            indice.entrySet().removeIf(
                e -> e.getValue().empresa().equals(proprietario)
            );

            // Remove o endereço conhecido.
            enderecos.remove(proprietario);

            // Atualiza o mapa de cidades sem as ofertas removidas.
            reconstruirMapa();
        }
    }

    private synchronized boolean persistirEstadoReserva(
            ReservaComposta reserva) {
    
        ReservaComposta anterior =
                reservasCompostas.put(reserva.idComposta(), reserva);
    
        if (servicosServidor.salvarDados()) {
            return true;
        }
    
        // Restaura o estado anterior em memória.
        if (anterior == null) {
            reservasCompostas.remove(reserva.idComposta());
        } else {
            reservasCompostas.put(reserva.idComposta(), anterior);
        }
    
        return false;
    }
    
    // Recebe o snapshot e a identidade que esperamos encontrar nele
    private boolean validarSnapshot(Snapshot s, String proprietario) {
        if (s == null) {
            System.err.println("Snapshot nulo");
            return false;
        }

        if (!proprietario.equals(s.empresa())) {
            System.err.println("Empresa do snapshot divergente: " + s.empresa());
            return false;
        }

        if (vazio(s.instancia())) {
            System.err.println("UUID da instancia vazio: " + s.instancia());
            return false;
        }

        if (s.revisao() < 0) {
            System.err.println("Revisao negativa: " + s.revisao());
            return false;
        }

        if (s.ofertas() == null) {
            System.err.println("Lista de ofertas nula");
            return false;
        }

        Set<String> ids = new HashSet<>();

        for (Oferta o : s.ofertas()) {
            if (o == null) {
                System.err.println("Oferta nula");
                return false;
            }

            if (!proprietario.equals(o.empresa())) {
                System.err.println("Empresa da oferta divergente: " + o.empresa());
                return false;
            }

            if (vazio(o.id())) {
                System.err.println("ID da oferta vazio: " + o.id());
                return false;
            }

            if (o.cidades() == null || o.cidades().size() < 2) {
                System.err.println("Rota invalida para " + o.id() + ": " + o.cidades());
                return false;
            }

            if (!ids.add(o.id())) {
                System.err.println("ID duplicado no snapshot: " + o.id());
                return false;
            }

            for (String cidade : o.cidades()) {
                if (vazio(cidade)) {
                    System.err.println("Cidade vazia na rota de " + o.id() + ": " + o.cidades());
                    return false;
                }
            }
        }

        return true;
    }

    // Executado quando outro servidor solicita /api/index.
    private void enviarIndice(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "GET")) return; // Garante que a requisição seja GET

        // Atualiza as ofertas locais para evitar que um parceiro receba informações desatualizadas.
        atualizarLocal();

        //O stream() percorre as ofertas, e filter() seleciona apenas as pertencentes à empresa atual.
        synchronized (travaIndice) {
            List<Oferta> locais = indice.values().stream()
                    .filter(o -> o.empresa().equals(empresa))
                    .toList();
            
            // Criamos o snapshot e o enviamos com HTTP 200 (OK)
            responder(ex, 200, new Snapshot(empresa, instancia, revisaoLocal, locais));
        }
    }

    private void reconciliarReservasCompostas() {
    
        if (reservasCompostas.isEmpty()) {
            return;
        }
    
        // Evita executar a reconciliação sem uma empresa configurada.
        if (empresa == null) {
            System.err.println(
                    "Não é possível reconciliar reservas: empresa não configurada."
            );
            return;
        }
    
        // Cria uma cópia para evitar problemas caso o mapa seja atualizado
        // durante o processamento.
        List<ReservaComposta> pendentes =
                new ArrayList<>(reservasCompostas.values());
    
        boolean existemPendentes = pendentes.stream().anyMatch(reserva ->
                switch (reserva.estado()) {
                    case "PREPARADA",
                        "FINANCEIRO_DESCONHECIDO",
                        "FINANCEIRO_CONFIRMADO",
                        "COMMIT_PENDENTE",
                        "ABORT_PENDENTE",
                        "HISTORICO_PENDENTE" -> true;
                    default -> false;
                }
        );
    
        if (!existemPendentes) {
            return;
        }
    
        ServicoBlockchain blockchain;
    
        try {
            blockchain = servicosServidor.criarBlockchain();
    
        } catch (Exception e) {
            System.err.println(
                    "Falha ao iniciar blockchain para reconciliar reservas: "
                    + e.getMessage()
            );
            return;
        }
    
        try (blockchain) {
    
            for (ReservaComposta reserva : pendentes) {
    
                try {
    
                    switch (reserva.estado()) {
    
                        case "PREPARADA":
                        case "FINANCEIRO_DESCONHECIDO":
                            reconciliarEstadoFinanceiro(blockchain, reserva);
                            break;
    
                        case "FINANCEIRO_CONFIRMADO":
                        case "COMMIT_PENDENTE":
                            reconciliarCommit(reserva);
                            break;
                        
                        case "ABORT_PENDENTE":
                            reconciliarAbort(reserva);
                            break;
                        
                        case "HISTORICO_PENDENTE":
                            reconciliarHistorico(reserva);
                            break;
    
                        default:
                            System.err.println(
                                    "Estado desconhecido na reserva "
                                    + reserva.transacaoId() + ": "
                                    + reserva.estado()
                            );
                    }
    
                } catch (Exception e) {
    
                    System.err.println(
                            "Falha ao reconciliar reserva "
                            + reserva.transacaoId() + ": "
                            + e.getMessage()
                    );
                }
            }
    
        } catch (Exception e) {
    
            System.err.println(
                    "Falha ao fechar serviço blockchain: "
                    + e.getMessage()
            );
        }
    }


    private ResultadoValidacaoFinanceira validarReservaFinanceira(
            ServicoBlockchain blockchain,
            ReservaComposta reserva
    ) throws Exception {
    
        // 1. Recupera o passageiro local.
        String idLocalPassageiro =
                identificadorGlobal.obterIdLocal(reserva.passageiro());
    
        var passageiroLocal =
                servicosServidor.obterClienteLocal(idLocalPassageiro);
    
        if (passageiroLocal == null) {
            return ResultadoValidacaoFinanceira.INCONSISTENTE;
        }
    
        // 2. Carrega a carteira registrada para esse passageiro.
        var carteiraPassageiro =
                GerenciadorCarteiras.carregar(passageiroLocal);
    
        String enderecoPassageiro =
                carteiraPassageiro.getAddress();
    
        // 3. Consulta a reserva na blockchain.
        var dadosReserva =
                blockchain.consultarReservaFinanceira(reserva.transacaoId());
    
        // A reserva ainda não foi encontrada.
        if (!Boolean.TRUE.equals(dadosReserva.component4())) {
            return ResultadoValidacaoFinanceira.AUSENTE;
        }
    
        // 4. Confere o proprietário da reserva.
        if (!enderecoPassageiro.equalsIgnoreCase(
                dadosReserva.component1())) {
    
            return ResultadoValidacaoFinanceira.INCONSISTENTE;
        }
    
        // 5. Confere a quantidade de trechos.
        if (!dadosReserva.component3().equals(
                java.math.BigInteger.valueOf(reserva.etapas().size()))) {
    
            return ResultadoValidacaoFinanceira.INCONSISTENTE;
        }
    
        java.math.BigInteger valorTotalEsperado =
                java.math.BigInteger.ZERO;
    
        // 6. Confere individualmente cada trecho.
        for (int i = 0; i < reserva.etapas().size(); i++) {
    
            TrechoDisponivel etapa = reserva.etapas().get(i);
    
            String idCorrida = etapa.detalhes().id();
    
            // Identificador da corrida armazenado na blockchain.
            byte[] idCorridaHash =
                    org.web3j.crypto.Hash.sha3(
                            idCorrida.getBytes(
                                    java.nio.charset.StandardCharsets.UTF_8
                            )
                    );
    
            var dadosTrecho =
                    blockchain.consultarTrechoFinanceiro(
                            reserva.transacaoId(),
                            java.math.BigInteger.valueOf(i)
                    );
    
            // 6.1. Confere o identificador da corrida.
            if (!java.util.Arrays.equals(
                    idCorridaHash,
                    dadosTrecho.component1())) {
    
                return ResultadoValidacaoFinanceira.INCONSISTENTE;
            }
    
            // 6.2. Confere a carteira do motorista.
            String carteiraMotorista =
                    blockchain.consultarCarteiraMotoristaDaCorrida(
                            idCorrida
                    );
    
            if (!carteiraMotorista.equalsIgnoreCase(
                    dadosTrecho.component2())) {
    
                return ResultadoValidacaoFinanceira.INCONSISTENTE;
            }
    
            // 6.3. Confere o valor reservado.
            var dadosCorrida =
                    blockchain.consultarCorrida(idCorrida);
    
            java.math.BigInteger valorEsperado =
                    dadosCorrida.getValue7();
    
            if (!valorEsperado.equals(dadosTrecho.component3())) {
                return ResultadoValidacaoFinanceira.INCONSISTENTE;
            }
    
            // 6.4. Confere o estado financeiro do trecho.
            int estadoFinanceiro =
                    dadosTrecho.component4().intValueExact();
    
            if (estadoFinanceiro < 0 || estadoFinanceiro > 2) {
                return ResultadoValidacaoFinanceira.INCONSISTENTE;
            }
    
            valorTotalEsperado =
                    valorTotalEsperado.add(valorEsperado);
        }
    
        // 7. Confere o valor total da reserva.
        if (!valorTotalEsperado.equals(dadosReserva.component2())) {
            return ResultadoValidacaoFinanceira.INCONSISTENTE;
        }
    
        return ResultadoValidacaoFinanceira.CONFIRMADA;
    }

    private void reconciliarEstadoFinanceiro(
            ServicoBlockchain blockchain,
            ReservaComposta reserva
    ) throws Exception {
    
        // 1. Primeiro consultamos o estado diretamente na blockchain.
        ResultadoValidacaoFinanceira resultado =
                validarReservaFinanceira(blockchain, reserva);
    
        switch (resultado) {
    
            case CONFIRMADA:
    
                ReservaComposta confirmada = new ReservaComposta(
                        reserva.idComposta(),
                        reserva.transacaoId(),
                        reserva.passageiro(),
                        reserva.etapas(),
                        new ArrayList<>(reserva.etapasConfirmadas()),
                        "FINANCEIRO_CONFIRMADO",
                        reserva.hashTransacaoBlockchain()
                );
    
                if (!persistirEstadoReserva(confirmada)) {
                    reservasCompostas.put(reserva.idComposta(), reserva);
                    System.err.println(
                            "Falha ao persistir FINANCEIRO_CONFIRMADO: "
                            + reserva.transacaoId()
                    );
                }
    
                return;
    
            case INCONSISTENTE:
    
                ReservaComposta inconsistente = new ReservaComposta(
                        reserva.idComposta(),
                        reserva.transacaoId(),
                        reserva.passageiro(),
                        reserva.etapas(),
                        new ArrayList<>(reserva.etapasConfirmadas()),
                        "FINANCEIRO_INCONSISTENTE",
                        reserva.hashTransacaoBlockchain()
                );
    
                if (!persistirEstadoReserva(inconsistente)) {
                    reservasCompostas.put(reserva.idComposta(), reserva);
                }
    
                System.err.println(
                        "Dados financeiros inconsistentes: "
                        + reserva.transacaoId()
                );
    
                return;
    
            case AUSENTE:
                // Continua a investigação abaixo.
                break;
        }
    
        // 2. Sem hash, não temos como consultar o recibo.
        if (reserva.hashTransacaoBlockchain() == null
                || reserva.hashTransacaoBlockchain().isBlank()) {
    
            System.out.println(
                    "Reserva ainda não encontrada e sem hash disponível: "
                    + reserva.transacaoId()
            );
    
            return;
        }
    
        // 3. Consultamos o recibo quando a reserva não foi encontrada.
        ServicoBlockchain.EstadoConsultaTransacao estado =
                blockchain.consultarEstadoTransacao(
                        reserva.hashTransacaoBlockchain()
                );
    
        switch (estado) {
    
            case PENDENTE:
    
                System.out.println(
                        "Transação ainda pendente: "
                        + reserva.transacaoId()
                );
    
                return;
    
            case REJEITADA:
    
                reconciliarTransacaoRejeitada(reserva);
                return;
    
            case CONFIRMADA:
    
                // O recibo indica sucesso, mas a reserva não foi encontrada.
                // Não podemos executar ABORT automaticamente.
                ReservaComposta inconsistente = new ReservaComposta(
                        reserva.idComposta(),
                        reserva.transacaoId(),
                        reserva.passageiro(),
                        reserva.etapas(),
                        new ArrayList<>(reserva.etapasConfirmadas()),
                        "FINANCEIRO_INCONSISTENTE",
                        reserva.hashTransacaoBlockchain()
                );
    
                if (!persistirEstadoReserva(inconsistente)) {
                    reservasCompostas.put(reserva.idComposta(), reserva);
                }
    
                System.err.println(
                        "Transação executada, mas reserva não encontrada: "
                        + reserva.transacaoId()
                );
    
                return;
        }
    }

    private void reconciliarCommit(ReservaComposta reserva) {
    
        List<String> confirmadas =
                new ArrayList<>(reserva.etapasConfirmadas());
    
        for (TrechoDisponivel etapa : reserva.etapas()) {
    
            String idGlobal = etapa.detalhes().id();
    
            // Não repete o COMMIT de uma etapa já confirmada.
            if (confirmadas.contains(idGlobal)) {
                continue;
            }
    
            boolean sucesso = confirmarEtapaComposta(reserva, etapa);
    
            if (!sucesso) {
    
                ReservaComposta pendente = new ReservaComposta(
                        reserva.idComposta(),
                        reserva.transacaoId(),
                        reserva.passageiro(),
                        reserva.etapas(),
                        new ArrayList<>(confirmadas),
                        "COMMIT_PENDENTE",
                        reserva.hashTransacaoBlockchain()
                );
    
                persistirEstadoReserva(pendente);
    
                System.err.println(
                        "COMMIT pendente na etapa " + idGlobal
                        + " da reserva " + reserva.transacaoId()
                );
    
                return;
            }
    
            // Registra imediatamente cada etapa confirmada.
            confirmadas.add(idGlobal);
    
            ReservaComposta progresso = new ReservaComposta(
                    reserva.idComposta(),
                    reserva.transacaoId(),
                    reserva.passageiro(),
                    reserva.etapas(),
                    new ArrayList<>(confirmadas),
                    "COMMIT_PENDENTE",
                    reserva.hashTransacaoBlockchain()
            );
    
            if (!persistirEstadoReserva(progresso)) {
    
                System.err.println(
                        "Falha ao persistir o progresso do COMMIT da reserva "
                        + reserva.transacaoId()
                );
    
                return;
            }
        }

        ReservaComposta historicoPendente = new ReservaComposta(
                reserva.idComposta(),
                reserva.transacaoId(),
                reserva.passageiro(),
                reserva.etapas(),
                new ArrayList<>(confirmadas),
                "HISTORICO_PENDENTE",
                reserva.hashTransacaoBlockchain()
        );
        
        if (!persistirEstadoReserva(historicoPendente)) {
            System.err.println(
                    "Não foi possível persistir HISTORICO_PENDENTE: "
                    + reserva.transacaoId()
            );
            return;
        }
        
        reconciliarHistorico(historicoPendente);
    }
    
    private void reconciliarAbort(ReservaComposta reserva) {
    
        boolean sucesso = abortarEtapasPreparadas(
                reserva.etapas(),
                reserva.passageiro(),
                reserva.transacaoId()
        );
    
        if (!sucesso) {
    
            System.err.println(
                    "Ainda existem etapas com ABORT pendente na reserva "
                    + reserva.transacaoId()
            );
    
            return;
        }
    
        // Todas as etapas foram abortadas.
        ReservaComposta abortada = new ReservaComposta(
                reserva.idComposta(),
                reserva.transacaoId(),
                reserva.passageiro(),
                reserva.etapas(),
                new ArrayList<>(),
                "ABORTADA",
                reserva.hashTransacaoBlockchain()
        );
    
        if (!persistirEstadoReserva(abortada)) {
    
            System.err.println(
                    "Falha ao persistir o estado ABORTADA da reserva "
                    + reserva.transacaoId()
            );
    
            return;
        }
    
        System.out.println(
                "Reserva composta abortada: " + reserva.transacaoId()
        );
    }

    private void reconciliarTransacaoRejeitada(
            ReservaComposta reserva
    ) {
    
        boolean sucesso = abortarEtapasPreparadas(
                reserva.etapas(),
                reserva.passageiro(),
                reserva.transacaoId()
        );
    
        if (!sucesso) {
            ReservaComposta pendente = new ReservaComposta(
                    reserva.idComposta(),
                    reserva.transacaoId(),
                    reserva.passageiro(),
                    reserva.etapas(),
                    new ArrayList<>(),
                    "ABORT_PENDENTE",
                    reserva.hashTransacaoBlockchain()
            );
    
            persistirEstadoReserva(pendente);
    
            System.err.println(
                    "Transação rejeitada, mas o ABORT continua pendente: "
                    + reserva.transacaoId()
            );
    
            return;
        }
    
        ReservaComposta abortada = new ReservaComposta(
                reserva.idComposta(),
                reserva.transacaoId(),
                reserva.passageiro(),
                reserva.etapas(),
                new ArrayList<>(),
                "ABORTADA",
                reserva.hashTransacaoBlockchain()
        );
    
        if (!persistirEstadoReserva(abortada)) {
            System.err.println(
                    "Não foi possível persistir ABORTADA: "
                    + reserva.transacaoId()
            );
            return;
        }
    
        System.out.println(
                "Reserva abortada após rejeição financeira: "
                + reserva.transacaoId()
        );
    }

    
    private void reconciliarHistorico(ReservaComposta reserva) {
    
        List<String> idsCorridas = reserva.etapas().stream()
                .map(etapa -> etapa.detalhes().id())
                .toList();
    
        boolean sucesso = servicosServidor.registrarHistoricoComposto(
                reserva.passageiro(),
                idsCorridas
        );
    
        if (!sucesso) {
            System.err.println(
                    "Histórico ainda pendente: " + reserva.transacaoId()
            );
            return;
        }
    
        ReservaComposta concluida = new ReservaComposta(
                reserva.idComposta(),
                reserva.transacaoId(),
                reserva.passageiro(),
                reserva.etapas(),
                new ArrayList<>(reserva.etapasConfirmadas()),
                "CONFIRMADA",
                reserva.hashTransacaoBlockchain()
        );
    
        if (!persistirEstadoReserva(concluida)) {
            System.err.println(
                    "Histórico registrado, mas não foi possível persistir CONFIRMADA: "
                    + reserva.transacaoId()
            );
            return;
        }
    
        System.out.println(
                "Reserva composta totalmente confirmada: "
                + reserva.transacaoId()
        );
    }

    private ReservaComposta atualizarEstadoCancelamento(
            ReservaComposta reserva,
            String novoEstado,
            List<String> etapasCanceladas,
            String hashCancelamento) {
    
        return new ReservaComposta(
            reserva.idComposta(),
            reserva.transacaoId(),
            reserva.passageiro(),
            reserva.etapas(),
            reserva.etapasConfirmadas(),
            new ArrayList<>(etapasCanceladas),
            novoEstado,
            reserva.hashTransacaoBlockchain(),
            hashCancelamento
        );
    }
    
    
    
    // Busca uma cidade. Se não existe, cria ela
    private cidade obterCidade(String nome) {
        return mapaCidades.computeIfAbsent(nome, cidade::new);
    }

    public ReservaComposta obterReservaComposta(String idComposta) {
        return reservasCompostas.get(idComposta);
    }

    // Adiciona corridas ao mapa de cidades
    private void atualizarMapa(Oferta oferta) {
        
        List<String> rota = oferta.cidades();

        for (int i = 0; i < rota.size(); i++) {
            cidade atual = obterCidade(rota.get(i));

            // Registra a corrida de forma global e a posição da cidade na rota.
            atual.addCorrida(oferta.chave(), oferta.empresa(), i);

            // Cria conexões bidirecionais entre cidades consecutivas.
            if (i > 0) {
                cidade anterior = obterCidade(rota.get(i - 1));

                atual.addVizinha(anterior);
                anterior.addVizinha(atual);
            }
        }
    }

    // Reconstroí o mapa a partir do índice de ofertas recebido dos servidores.
    private void reconstruirMapa() {
        synchronized (travaIndice) {

            mapaCidades.clear();

            for (Oferta oferta : indice.values()) {
                atualizarMapa(oferta);
            }
        }
    }

    // Consulta a quantidade atual de vagas deve ser consultada no proprietário.
    private void enviarCorridas(HttpExchange ex) throws IOException {
        
        if (!verificarMetodo(ex, "GET")) {
            return;
        }

        String query = ex.getRequestURI().getRawQuery();

        String parametroIds = parametro(query, "ids");
        String origem = parametro(query, "origem");
        String destino = parametro(query, "destino");

        if (vazio(parametroIds) || vazio(origem) || vazio(destino)) {
            responder(ex, 400, new Erro(erros.BUSCA_INVALIDA));
            return;
        }

        String[] ids = parametroIds.split(",");

        if (ids.length > 40) {
            responder(ex, 400, new Erro(erros.LIMITE_DE_IDS));
            return;
        }

        List<Detalhes> detalhes = new ArrayList<>();

        for (String id : new LinkedHashSet<>(Arrays.asList(ids))) {

            if (vazio(id)) {
                continue;
            }

            String proprietario = identificadorGlobal.obterEmpresa(id);

            if (!empresa.equals(proprietario)) {
                continue;
            }

            String idLocal = identificadorGlobal.obterIdLocal(id);

            corrida c = servicosServidor.obterCorridaLocal(idLocal);

            if (c == null || !c.aceitaReservas()) {
                continue;
            }

            boolean disponivel =  servicosServidor.corridaDisponivel(idLocal, origem, destino);

            detalhes.add(new Detalhes(
                    empresa,
                    id,
                    disponivel,
                    c.getPreco(),
                    c.getHorario().toString(),
                    identificadorGlobal.gerar(empresa, c.getmotorista()),
                    vagasDisponiveis(c, origem, destino)));
        }

        responder(ex, 200, detalhes);
    }

    // Agenda uma sincronização ao receber POST /api/atualizar
    private void receberAviso(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        // Responde com status 202, indicando que a solicitação foi aceita.
        responder(ex, 202, Map.of("recebido", true));

        // O executor serializa este trabalho com o polling.
        sincronizador.execute(this::sincronizar);
    }

    // Responde a requisição de histórico de um cliente de outro servidor
    private void enviarHistorico(HttpExchange ex) throws IOException {

        if (!verificarMetodo(ex, "GET")) {
            return;
        }

        // Recebe o identificador global do passageiro.
        String passageiro = parametro(ex.getRequestURI().getRawQuery(), "passageiro");

        if (vazio(passageiro) || !passageiro.matches("[^:]+:[^:]+")) {
            responder(ex, 400, new Erro("PASSAGEIRO_INVALIDO"));
            return;
        }

        // Consulta somente as corridas hospedadas neste servidor.
        List<String> resultado = servicosServidor.historicoLocal(passageiro);

        // Mesmo que não existam reservas, retorna uma lista vazia.
        responder(ex, 200, resultado);
    }

    // Consulta o histórico de um usuário, procurando corridas locais e pedindo corridas de outros servidores
    public String historico(String passageiro) {
        if (vazio(passageiro) || !passageiro.matches("[^:]+:[^:]+")) {
            return "ERRO|" + erros.PASSAGEIRO_INVALIDO;
        }

        // Começa consultando as corridas hospedadas localmente.
        List<String> resultados = servicosServidor.historicoLocal(passageiro);

        // Cada parceiro será consultado uma única vez.
        List<CompletableFuture<List<String>>> futuros = new ArrayList<>();

        for (URI parceiro : parceiros) {
            futuros.add(
                CompletableFuture.supplyAsync(() -> {

                    try {
                        String parametro = URLEncoder.encode(
                            passageiro,
                            StandardCharsets.UTF_8);

                        URI uri = parceiro.resolve("/api/historico?passageiro=" + parametro);

                        HttpResponse<String> resposta = get(uri);

                        if (resposta.statusCode() != 200) {
                            return null;
                        }

                        return AdaptadorJson.ler(
                            resposta.body(),
                            new TypeToken<List<String>>() {}.getType());

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return null;

                    } catch (IOException | RuntimeException e) {
                        System.err.println("Falha consultando histórico em " + parceiro);
                        return null;
                    }

                }, consultas)
            );
        }

        // Reúne as respostas dos parceiros.
        boolean parcial = false;

        for (CompletableFuture<List<String>> futuro : futuros) {

            try {
                List<String> recebidos = futuro.get(5, TimeUnit.SECONDS);

                if (recebidos == null) {
                    parcial = true;
                } else {
                    resultados.addAll(recebidos);
                }

            } catch (TimeoutException e) {
                futuro.cancel(true);
                parcial = true;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERRO|" + erros.BUSCA_INTERROMPIDA;

            } catch (ExecutionException e) {
                parcial = true;
            }
        }

        // Identifica as etapas pertencentes às reservas compostas
        // e prepara os registros para exibição.
        Set<String> etapasCompostas = new HashSet<>();
        List<String> registrosCompostos = new ArrayList<>();

        for (ReservaComposta reserva : reservasCompostas.values()) {

            if (!passageiro.equals(reserva.passageiro())) {
                continue;
            }

            List<TrechoDisponivel> etapas = reserva.etapas();

            if (etapas == null || etapas.isEmpty()) {
                continue;
            }

            int precoTotal = 0;
            List<String> dadosEtapas = new ArrayList<>();
            
            boolean etapasValidas = etapas.stream().allMatch(e ->
                e != null
                && e.detalhes() != null
                && !vazio(e.detalhes().id())
                && !vazio(e.origem())
                && !vazio(e.destino()));

            if (!etapasValidas) {
                continue;
            }

            for (TrechoDisponivel etapa : etapas) {

                Detalhes detalhes = etapa.detalhes();

                // O ID já é global: não gerar outro prefixo.
                String idGlobal = detalhes.id();

                etapasCompostas.add(idGlobal);
                precoTotal += detalhes.preco();
                
                String motoristaGlobal = detalhes.motorista();

                if (!motoristaGlobal.contains(":")) {
                    motoristaGlobal = identificadorGlobal.gerar(
                        detalhes.empresa(),
                        motoristaGlobal
                    );
                }


                String dados = idGlobal + ";"
                    + etapa.origem() + ";"
                    + etapa.destino() + ";"
                    + detalhes.preco() + ";"
                    + detalhes.horario() + ";"
                    + motoristaGlobal + ";"
                    + detalhes.vagas();

                dadosEtapas.add(dados);
            }

            // Não apresenta uma reserva incompleta.
            if (dadosEtapas.size() != etapas.size()) {
                continue;
            }

            String registro = "COMPOSTA;"
                + reserva.idComposta() + ";"
                + etapas.get(0).origem() + ";"
                + etapas.get(etapas.size() - 1).destino() + ";"
                + precoTotal + ";"
                + String.join("#", dadosEtapas);

            registrosCompostos.add(registro);
        }

        // Retira as etapas compostas dos registros de corridas diretas.
        resultados.removeIf(registro -> {
            String[] campos = registro.split(";", -1);

            return campos.length > 1
                && campos[0].equals("DIRETA")
                && etapasCompostas.contains(campos[1]);
        });

        // Adiciona as reservas compostas.
        resultados.addAll(registrosCompostos);

        // Ordena os resultados para facilitar a visualização.
        Collections.sort(resultados);

        if (resultados.isEmpty() && !parcial) {
            return "ERRO|" + erros.HISTORICO_VAZIO;
        }

        String status = parcial ? "PARCIAL" : "COMPLETO";

        return "OK|HISTORICO_" + status + "|" +
            String.join("~", resultados);
    }

    private boolean confirmarEtapaComposta(
            ReservaComposta reserva,
            TrechoDisponivel etapa
    ) {
    
        String idGlobal = etapa.detalhes().id();
        String proprietario = identificadorGlobal.obterEmpresa(idGlobal);
        String idLocal = identificadorGlobal.obterIdLocal(idGlobal);
    
        SolicitacaoTransacao solicitacao = new SolicitacaoTransacao(
                reserva.transacaoId(),
                reserva.passageiro(),
                idGlobal,
                etapa.origem(),
                etapa.destino()
        );
    
        try {
            String resultado;
    
            if (empresa.equals(proprietario)) {
    
                resultado = servicosServidor.confirmarReservaGlobal(
                        reserva.transacaoId(),
                        idLocal
                );
    
            } else {
    
                URI base = enderecos.get(proprietario);
    
                if (base == null) {
                    return false;
                }
    
                resultado = enviarCommit(base, solicitacao);
            }
    
            return resultado != null && resultado.startsWith("OK|");
    
        } catch (IOException | InterruptedException | RuntimeException e) {
    
            System.err.println(
                    "Falha ao confirmar etapa " + idGlobal
                    + " da reserva " + reserva.transacaoId()
                    + ": " + e.getMessage()
            );
    
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
    
            return false;
        }
    }

    // Envia uma solicitação de reserva ou cancelamento a um parceiro.
    private String enviarSolicitacao(
            URI base,
            String endpoint,
            Object solicitacao)
            throws IOException, InterruptedException {

        String json = AdaptadorJson.gerar(solicitacao);

        HttpRequest requisicao = HttpRequest.newBuilder(
                base.resolve(endpoint))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(
                json, StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> resposta = http.send(
            requisicao,
            HttpResponse.BodyHandlers.ofString()
        );

        if (resposta.statusCode() != 200) {
            System.out.println("Erro HTTP: " + resposta.statusCode());
            System.out.println("Corpo recebido: " + resposta.body());

            return "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
        }

        RespostaReserva resultado = AdaptadorJson.ler(
            resposta.body(), RespostaReserva.class
        );

        if (resultado == null || vazio(resultado.resposta())) {
            return "ERRO|" + erros.RESPOSTA_INVALIDA;
        }

        return resultado.resposta();
    }

    private String enviarSolicitacaoTransacao(URI base, String endpoint, SolicitacaoTransacao solicitacao)
        throws IOException, InterruptedException {

        String json = AdaptadorJson.gerar(solicitacao);

        HttpRequest requisicao = HttpRequest.newBuilder(
                base.resolve(endpoint))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(
                json, StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> resposta = http.send(
            requisicao,
            HttpResponse.BodyHandlers.ofString()
        );

        if (resposta.statusCode() != 200) {
            System.out.println("Erro HTTP: " + resposta.statusCode());
            System.out.println("Corpo recebido: " + resposta.body());

            return "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
        }

        RespostaReserva resultado = AdaptadorJson.ler(
            resposta.body(), RespostaReserva.class
        );

        if (resultado == null || vazio(resultado.resposta())) {
            return "ERRO|" + erros.RESPOSTA_INVALIDA;
        }

        return resultado.resposta();
    }

    // Recebe uma solicitação de reserva de outro servidor.
    private void reservar(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoReserva solicitacao;

        try {
            String corpo = new String(
                ex.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
            );

            solicitacao = AdaptadorJson.ler(
                corpo, SolicitacaoReserva.class
            );
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (solicitacao == null
                || vazio(solicitacao.passageiro())
                || vazio(solicitacao.idCorrida())
                || vazio(solicitacao.origem())
                || vazio(solicitacao.destino())
                || !solicitacao.passageiro().matches("[^:]+:[^:]+")
                || !solicitacao.idCorrida().matches("[^:]+:[^:]+")) {

            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        // Confirma que a corrida pertence a este servidor.
        String proprietario =
            identificadorGlobal.obterEmpresa(solicitacao.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal = identificadorGlobal.obterIdLocal(solicitacao.idCorrida());

        // O passageiro pertence a outro servidor, portanto não procuramos
        // seu cadastro nos registros locais.
        String resultado = servicosServidor.reservarCorridaGlobal(
            solicitacao.passageiro(),
            null,
            idLocal, solicitacao.idCorrida(),
            solicitacao.origem(),
            solicitacao.destino()
        );

        responder(ex, 200, new RespostaReserva(resultado));
    }

    public String reservarDireta(
            String usuario,
            String idGlobal,
            String origem,
            String destino
    ) {
    
        if (vazio(usuario) || vazio(idGlobal)
                || vazio(origem) || vazio(destino)) {
    
            return "ERRO|" + erros.BUSCA_INVALIDA;
        }
    
        String passageiro =
                identificadorGlobal.gerar(empresa, usuario);
    
        // Recupera o cadastro local do passageiro.
        cliente clientePassageiro =
                servicosServidor.obterClienteLocal(usuario);
    
        if (clientePassageiro == null
                || clientePassageiro.getEnderecoCarteira() == null
                || clientePassageiro.getEnderecoCarteira().isBlank()) {
    
            return "ERRO|PASSAGEIRO_SEM_CARTEIRA";
        }
    
        String proprietario;
        String idLocal;
    
        try {
            proprietario =
                    identificadorGlobal.obterEmpresa(idGlobal);
    
            idLocal =
                    identificadorGlobal.obterIdLocal(idGlobal);
    
        } catch (RuntimeException e) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }
    
        URI base = null;
    
        if (!empresa.equals(proprietario)) {
    
            base = enderecos.get(proprietario);
    
            if (base == null) {
                return "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
            }
        }
    
        String transacaoId = UUID.randomUUID().toString();
    
        SolicitacaoTransacao solicitacao =
                new SolicitacaoTransacao(
                        transacaoId,
                        passageiro,
                        idGlobal,
                        origem,
                        destino
                );
    
        BigInteger valor;
        String carteiraMotorista;
    
        // =================================================
        // ETAPA 1: CONSULTAR DADOS DA CORRIDA NA BLOCKCHAIN
        // =================================================
    
        try (ServicoBlockchain blockchain =
                new ServicoBlockchain()) {
    
            var dadosCorrida =
                    blockchain.consultarCorrida(idGlobal);
    
            // O preço é o sétimo campo da consulta.
            valor = dadosCorrida.getValue7();
    
            if (valor == null || valor.signum() <= 0) {
                return "ERRO|PRECO_INVALIDO";
            }
    
            // Consulta o endereço real do motorista.
            carteiraMotorista =
                    blockchain.consultarCarteiraMotoristaDaCorrida(
                            idGlobal
                    );
    
            if (carteiraMotorista == null
                    || carteiraMotorista.isBlank()) {
    
                return "ERRO|CARTEIRA_MOTORISTA_INVALIDA";
            }
    
        } catch (Exception e) {
    
            System.err.println(
                    "Falha ao consultar dados da corrida na blockchain: "
                    + e.getMessage()
            );
    
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }
    
        // =================================================
        // ETAPA 2: PREPARE
        // =================================================
    
        String resultadoPrepare;
    
        try {
    
            if (empresa.equals(proprietario)) {
    
                resultadoPrepare =
                        servicosServidor.prepararReservaGlobal(
                                transacaoId,
                                passageiro,
                                idLocal,
                                origem,
                                destino
                        );
    
            } else {
    
                resultadoPrepare =
                        enviarPrepare(base, solicitacao);
            }
    
        } catch (InterruptedException e) {
    
            Thread.interrupted();
    
            boolean abortou =
                    abortarReservaDireta(
                            proprietario,
                            idLocal,
                            base,
                            solicitacao
                    );
    
            Thread.currentThread().interrupt();
    
            if (!abortou) {
                return "ERRO|" + erros.TRANSACAO_PENDENTE
                        + "|" + transacaoId;
            }
    
            return "ERRO|" + erros.BUSCA_INTERROMPIDA;
    
        } catch (IOException | RuntimeException e) {
    
            // A comunicação pode ter falhado depois que
            // o servidor proprietário preparou a reserva.
            boolean abortou =
                    abortarReservaDireta(
                            proprietario,
                            idLocal,
                            base,
                            solicitacao
                    );
    
            if (!abortou) {
                return "ERRO|" + erros.TRANSACAO_PENDENTE
                        + "|" + transacaoId;
            }
    
            return "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
        }
    
        if (resultadoPrepare == null
                || !resultadoPrepare.startsWith("OK|")) {
    
            // Uma resposta de indisponibilidade pode indicar
            // que o servidor processou a preparação, mas a
            // resposta não chegou corretamente.
            if (resultadoPrepare != null
                    && resultadoPrepare.equals(
                            "ERRO|" + erros.SERVIDOR_INDISPONIVEL)) {
    
                boolean abortou =
                        abortarReservaDireta(
                                proprietario,
                                idLocal,
                                base,
                                solicitacao
                        );
    
                if (!abortou) {
                    return "ERRO|" + erros.TRANSACAO_PENDENTE
                            + "|" + transacaoId;
                }
            }
    
            return resultadoPrepare == null
                    ? "ERRO|" + erros.FALHA_NA_RESERVA
                    : resultadoPrepare;
        }
    
        // =================================================
        // ETAPA 3: COMPROMETER OS CRÉDITOS NA BLOCKCHAIN
        // =================================================
    
        boolean reservaFinanceiraConfirmada = false;
    
        try (ServicoBlockchain blockchain =
                new ServicoBlockchain()) {
    
            try {
    
                blockchain.reservarItinerario(
                        clientePassageiro,
                        transacaoId,
                        List.of(idGlobal),
                        List.of(carteiraMotorista),
                        List.of(valor)
                );
    
                reservaFinanceiraConfirmada = true;
    
            } catch (
                    ServicoBlockchain.ResultadoTransacaoDesconhecidoException e
            ) {
    
                System.err.println(
                        "Resultado financeiro desconhecido. Hash: "
                        + e.getHashTransacao()
                );
    
                // Não abortamos ainda.
                // Consultamos se a reserva já foi registrada.
                try {
    
                    var reserva =
                            blockchain.consultarReservaFinanceira(
                                    transacaoId
                            );
    
                    boolean existe =
                            Boolean.TRUE.equals(reserva.getValue4());
    
                    boolean mesmoPassageiro =
                            reserva.getValue1() != null
                            && reserva.getValue1().equalsIgnoreCase(
                                    clientePassageiro.getEnderecoCarteira()
                            );
    
                    boolean mesmoValor =
                            valor.equals(reserva.getValue2());
    
                    boolean umTrecho =
                            BigInteger.ONE.equals(reserva.getValue3());
    
                    reservaFinanceiraConfirmada =
                            existe
                            && mesmoPassageiro
                            && mesmoValor
                            && umTrecho;
    
                } catch (Exception erroConsulta) {
    
                    System.err.println(
                            "Nao foi possivel reconciliar a reserva financeira: "
                            + erroConsulta.getMessage()
                    );
                }
    
                if (!reservaFinanceiraConfirmada) {
    
                    // A transação pode ainda estar sendo processada.
                    // Não liberamos a vaga.
                    return "ERRO|" + erros.TRANSACAO_PENDENTE
                            + "|" + transacaoId;
                }
            }
    
        } catch (Exception e) {
    
            System.err.println(
                    "Falha confirmada na reserva financeira: "
                    + e.getMessage()
            );
    
            // A operação financeira não foi confirmada.
            // Tentamos liberar a vaga preparada.
            boolean abortou =
                    abortarReservaDireta(
                            proprietario,
                            idLocal,
                            base,
                            solicitacao
                    );
    
            if (!abortou) {
                return "ERRO|" + erros.TRANSACAO_PENDENTE
                        + "|" + transacaoId;
            }
    
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        // Guarda a associação após a confirmação financeira,
        // antes de confirmar a vaga no servidor proprietário.
        clientePassageiro.registrarReservaFinanceiraDireta(
                idGlobal,
                transacaoId
        );

        if (!servicosServidor.salvarDados()) {
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
    
        // =================================================
        // ETAPA 4: COMMIT DA VAGA
        // =================================================
    
        String resultadoCommit;
    
        try {
    
            if (empresa.equals(proprietario)) {
    
                resultadoCommit =
                        servicosServidor.confirmarReservaGlobal(
                                transacaoId,
                                idLocal
                        );
    
            } else {
    
                resultadoCommit =
                        enviarCommit(base, solicitacao);
            }
    
        } catch (InterruptedException e) {
    
            Thread.currentThread().interrupt();
    
            return "ERRO|" + erros.TRANSACAO_PENDENTE
                    + "|" + transacaoId;
    
        } catch (IOException | RuntimeException e) {
    
            return "ERRO|" + erros.TRANSACAO_PENDENTE
                    + "|" + transacaoId;
        }
    
        if (resultadoCommit == null
                || !resultadoCommit.startsWith("OK|")) {
    
            // Os créditos já podem estar comprometidos.
            // Nunca executar ABORT depois deste ponto.
            return "ERRO|" + erros.TRANSACAO_PENDENTE
                    + "|" + transacaoId;
        }
    
        // =================================================
        // ETAPA 5: ATUALIZAR HISTÓRICO DO PASSAGEIRO
        // =================================================
    
        boolean salvouHistorico =
                servicosServidor.atualizarHistoricoLocal(
                        usuario,
                        idGlobal,
                        cliente.StatusHistorico.RESERVADA
                );
    
        if (!salvouHistorico) {
    
            System.err.println(
                    "Reserva confirmada, mas o historico do passageiro "
                    + "nao foi atualizado: " + transacaoId
            );
    
            return "ERRO|" + erros.HISTORICO_NAO_SALVO;
        }
    
        return "OK|" + okays.CORRIDA_RESERVADA;
    }

    private boolean reservaFinanceiraCorresponde(
            ServicoBlockchain blockchain,
            cliente passageiro,
            String idReserva,
            List<String> idsCorridas,
            List<String> enderecosMotoristas,
            List<BigInteger> valores
    ) throws Exception {
    
        var reserva =
                blockchain.consultarReservaFinanceira(idReserva);
    
        if (!Boolean.TRUE.equals(reserva.getValue4())) {
            return false;
        }
    
        if (!passageiro.getEnderecoCarteira().equalsIgnoreCase(
                reserva.getValue1())) {
            return false;
        }
    
        BigInteger totalEsperado = valores.stream()
                .reduce(BigInteger.ZERO, BigInteger::add);
    
        if (!totalEsperado.equals(reserva.getValue2())) {
            return false;
        }
    
        if (!BigInteger.valueOf(idsCorridas.size())
                .equals(reserva.getValue3())) {
            return false;
        }
    
        for (int i = 0; i < idsCorridas.size(); i++) {
    
            var trecho = blockchain.consultarTrechoFinanceiro(
                    idReserva,
                    BigInteger.valueOf(i)
            );
    
            byte[] hashEsperado =
                    org.web3j.crypto.Hash.sha3(
                            idsCorridas.get(i).getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );
    
            if (!Arrays.equals(hashEsperado, trecho.getValue1())) {
                return false;
            }
    
            if (!enderecosMotoristas.get(i).equalsIgnoreCase(
                    trecho.getValue2())) {
                return false;
            }
    
            if (!valores.get(i).equals(trecho.getValue3())) {
                return false;
            }
    
            // Estado 0 = COMPROMETIDO.
            if (!BigInteger.ZERO.equals(trecho.getValue4())) {
                return false;
            }
        }
    
        return true;
    }

    // Reserva todas as etapas de um itinerário composto.
    public synchronized String reservarComposta(
            String usuario,
            String idComposta
    ) {
    
        if (vazio(usuario) || vazio(idComposta)) {
            return "ERRO|" + erros.BUSCA_INVALIDA;
        }

        ReservaComposta reservaExistente =
                reservasCompostas.get(idComposta);
        
        if (reservaExistente != null) {
        
            String estado = reservaExistente.estado();
        
            if ("CONFIRMADA".equals(estado)) {
                return "ERRO|CORRIDA_JA_RESERVADA";
            }
        
            if ("PREPARADA".equals(estado)
                || "FINANCEIRO_DESCONHECIDO".equals(estado)
                || "FINANCEIRO_CONFIRMADO".equals(estado)
                || "COMMIT_PENDENTE".equals(estado)
                || "ABORT_PENDENTE".equals(estado)
                || "HISTORICO_PENDENTE".equals(estado)
                || "CANCELAMENTO_PENDENTE".equals(estado)
                || "CANCELAMENTO_FINANCEIRO_CONFIRMADO".equals(estado)) {
        
                return "ERRO|" + erros.TRANSACAO_PENDENTE
                        + "|" + reservaExistente.transacaoId();
            }
        }
    
        List<TrechoDisponivel> etapas = etapasCompostas.get(idComposta);
    
        if (etapas == null || etapas.isEmpty()
                || !compostas.containsKey(idComposta)) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }
    
        String passageiro = identificadorGlobal.gerar(empresa, usuario);
    
        cliente clientePassageiro =
                servicosServidor.obterClienteLocal(usuario);
    
        if (clientePassageiro == null) {
            return "ERRO|PASSAGEIRO_NAO_ENCONTRADO";
        }
    
        String transacaoId = UUID.randomUUID().toString();
    
        List<TrechoDisponivel> preparadas = new ArrayList<>();
        Set<String> idsProcessados = new HashSet<>();
    
        boolean interrupcaoPendente = false;
    
        // =====================================================
        // FASE 1: PREPARE
        // =====================================================
    
        for (TrechoDisponivel etapa : etapas) {
    
            Detalhes detalhes = etapa.detalhes();
    
            if (detalhes == null || vazio(detalhes.id())
                    || vazio(etapa.origem()) || vazio(etapa.destino())) {
    
                boolean abortou = abortarEtapasPreparadas(
                        preparadas, passageiro, transacaoId
                );
    
                if (!abortou) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                return "ERRO|" + erros.ETAPA_INVALIDA;
            }
    
            String idGlobal = detalhes.id();
    
            if (!idsProcessados.add(idGlobal)) {
    
                boolean abortou = abortarEtapasPreparadas(
                        preparadas, passageiro, transacaoId
                );
    
                if (!abortou) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                return "ERRO|" + erros.ETAPA_DUPLICADA;
            }
    
            String proprietario;
            String idLocal;
    
            try {
                proprietario = identificadorGlobal.obterEmpresa(idGlobal);
                idLocal = identificadorGlobal.obterIdLocal(idGlobal);
    
            } catch (RuntimeException e) {
    
                boolean abortou = abortarEtapasPreparadas(
                        preparadas, passageiro, transacaoId
                );
    
                if (!abortou) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
            }
    
            SolicitacaoTransacao solicitacao = new SolicitacaoTransacao(
                    transacaoId,
                    passageiro,
                    idGlobal,
                    etapa.origem(),
                    etapa.destino()
            );
    
            String resultado;
            boolean preparacaoAmbigua = false;
    
            try {
    
                if (empresa.equals(proprietario)) {
    
                    resultado = servicosServidor.prepararReservaGlobal(
                            transacaoId,
                            passageiro,
                            idLocal,
                            etapa.origem(),
                            etapa.destino()
                    );
    
                } else {
    
                    URI base = enderecos.get(proprietario);
    
                    if (base == null) {
                        resultado = "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
                    } else {
                        resultado = enviarPrepare(base, solicitacao);
                    }
                }
    
            } catch (InterruptedException e) {
    
                // A solicitação pode ter chegado ao servidor remoto.
                // Portanto, tratamos o resultado como ambíguo.
                interrupcaoPendente = true;
                preparacaoAmbigua = true;
    
                resultado = "ERRO|" + erros.BUSCA_INTERROMPIDA;
    
            } catch (IOException e) {
    
                // O servidor pode ter preparado a reserva,
                // mas a resposta pode ter sido perdida.
                preparacaoAmbigua = true;
                resultado = "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
    
            } catch (RuntimeException e) {
    
                resultado = "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
            }
    
            if (resultado == null || !resultado.startsWith("OK|")) {
    
                List<TrechoDisponivel> paraAbortar =
                        new ArrayList<>(preparadas);
    
                if (preparacaoAmbigua) {
                    paraAbortar.add(etapa);
                }
    
                boolean abortou = abortarEtapasPreparadas(
                        paraAbortar, passageiro, transacaoId
                );
    
                if (interrupcaoPendente) {
                    Thread.currentThread().interrupt();
                }
    
                if (!abortou) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                return resultado == null
                        ? "ERRO|" + erros.FALHA_NA_RESERVA
                        : resultado;
            }
    
            preparadas.add(etapa);
        }
    
        // =====================================================
        // REGISTRO PERSISTENTE DA OPERAÇÃO
        // =====================================================
    
        List<String> idsCorridas = new ArrayList<>();
    
        for (TrechoDisponivel etapa : preparadas) {
            idsCorridas.add(etapa.detalhes().id());
        }
    
        ReservaComposta reserva = new ReservaComposta(
                idComposta,
                transacaoId,
                passageiro,
                new ArrayList<>(preparadas),
                new ArrayList<>(),
                "PREPARADA",
                null
        );
    
        // Registramos a intenção antes da operação financeira.
        if (!persistirEstadoReserva(reserva)) {
    
            boolean abortou = abortarEtapasPreparadas(
                    preparadas, passageiro, transacaoId
            );
    
            if (abortou) {
                reservasCompostas.remove(idComposta);
                servicosServidor.salvarDados();
            } else {
                reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(),
                        "ABORT_PENDENTE",
                        null
                );
    
                persistirEstadoReserva(reserva);
            }
    
            return "ERRO|" + erros.RESERVA_PARCIAL;
        }
    
        // =====================================================
        // FASE 2: RESERVA FINANCEIRA NA BLOCKCHAIN
        // =====================================================
    
        if (clientePassageiro.getEnderecoCarteira() == null
                || clientePassageiro.getEnderecoCarteira().isBlank()) {
    
            boolean abortou = abortarEtapasPreparadas(
                    preparadas, passageiro, transacaoId
            );
    
            if (abortou) {
                reservasCompostas.remove(idComposta);
                servicosServidor.salvarDados();
            } else {
                reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(),
                        "ABORT_PENDENTE",
                        null
                );
    
                persistirEstadoReserva(reserva);
            }
    
            return abortou
                    ? "ERRO|PASSAGEIRO_SEM_CARTEIRA"
                    : "ERRO|" + erros.RESERVA_PARCIAL;
        }
    
        List<String> idsFinanceiros = new ArrayList<>();
        List<String> carteirasMotoristas = new ArrayList<>();
        List<BigInteger> valoresFinanceiros = new ArrayList<>();
        
        String hashTransacao = null;
        
        boolean envioIniciado = false;
        boolean financeiroConfirmado = false;
        
        try (ServicoBlockchain blockchain =
                servicosServidor.criarBlockchain()) {
        
            // =====================================================
            // 1. CONSULTA DOS DADOS FINANCEIROS
            // =====================================================
        
            for (TrechoDisponivel etapa : preparadas) {
        
                String idGlobal = etapa.detalhes().id();
        
                var dadosCorrida =
                        blockchain.consultarCorrida(idGlobal);
        
                if (dadosCorrida == null) {
                    throw new IllegalStateException(
                            "Corrida não encontrada na blockchain: " + idGlobal
                    );
                }
        
                BigInteger valor = dadosCorrida.getValue7();
        
                if (valor == null || valor.signum() <= 0) {
                    throw new IllegalStateException(
                            "Preço inválido para a corrida: " + idGlobal
                    );
                }
        
                String carteiraMotorista =
                        blockchain.consultarCarteiraMotoristaDaCorrida(idGlobal);
        
                if (carteiraMotorista == null
                        || carteiraMotorista.isBlank()) {
                    throw new IllegalStateException(
                            "Carteira do motorista não encontrada: " + idGlobal
                    );
                }
        
                idsFinanceiros.add(idGlobal);
                carteirasMotoristas.add(carteiraMotorista);
                valoresFinanceiros.add(valor);
            }
        
            // =====================================================
            // 2. ENVIO DA TRANSAÇÃO FINANCEIRA
            // =====================================================
        
            envioIniciado = true;
        
            var reciboFinanceiro = blockchain.reservarItinerario(
                    clientePassageiro,
                    transacaoId,
                    idsFinanceiros,
                    carteirasMotoristas,
                    valoresFinanceiros
            );
        
            hashTransacao = reciboFinanceiro.getTransactionHash();
        
            financeiroConfirmado = true;
        
        } catch (ServicoBlockchain.ResultadoTransacaoDesconhecidoException e) {
        
            // A transação pode ter sido executada.
            // Não podemos liberar as corridas neste momento.
        
            reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(),
                        "FINANCEIRO_DESCONHECIDO",
                        e.getHashTransacao()
                );
            
                if (!persistirEstadoReserva(reserva)) {
                    System.err.println(
                            "Não foi possível persistir o estado "
                            + "FINANCEIRO_DESCONHECIDO: " + transacaoId
                    );
                }
            
                return "ERRO|" + erros.TRANSACAO_PENDENTE + "|" + transacaoId;
        
        } catch (Exception e) {
        
            if (financeiroConfirmado) {
        
                // A transação foi confirmada, mas houve outro erro
                // posteriormente, por exemplo, ao fechar a conexão.
                System.err.println(
                        "Transação confirmada, mas ocorreu um erro posterior: "
                        + e.getMessage()
                );
        
            } else if (envioIniciado
                    && !(e instanceof IllegalStateException)) {
        
                // O envio começou, mas não temos confirmação segura
                // de sucesso ou fracasso.
        
                reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(),
                        "FINANCEIRO_DESCONHECIDO",
                        hashTransacao
                );
        
                if (!persistirEstadoReserva(reserva)) {
                    System.err.println(
                            "Não foi possível persistir o estado "
                            + "FINANCEIRO_DESCONHECIDO: " + transacaoId
                    );
                }
        
                return "ERRO|" + erros.TRANSACAO_PENDENTE
                        + "|" + transacaoId;
        
            } else {
        
                // A falha aconteceu antes do envio ou foi uma rejeição
                // conhecida da transação.
        
                System.err.println(
                        "Falha na preparação financeira: " + e.getMessage()
                );
        
                boolean abortou = abortarEtapasPreparadas(
                        preparadas, passageiro, transacaoId
                );
        
                if (abortou) {
                    reservasCompostas.remove(idComposta);
                    servicosServidor.salvarDados();
        
                    return "ERRO|" + erros.FALHA_NA_RESERVA;
                }
        
                reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(),
                        "ABORT_PENDENTE",
                        null
                );
        
                persistirEstadoReserva(reserva);
        
                return "ERRO|" + erros.RESERVA_PARCIAL;
            }
        }
    
        // A blockchain confirmou o comprometimento dos créditos.
        // A partir daqui, não podemos mais executar ABORT.
    
        reserva = new ReservaComposta(
                idComposta,
                transacaoId,
                passageiro,
                new ArrayList<>(preparadas),
                new ArrayList<>(),
                "FINANCEIRO_CONFIRMADO",
                hashTransacao
        );
    
        if (!persistirEstadoReserva(reserva)) {
    
            System.err.println(
                    "Créditos comprometidos, mas não foi possível "
                    + "persistir o estado financeiro."
            );
    
            return "ERRO|" + erros.TRANSACAO_PENDENTE + "|" + transacaoId;
        }
    
        // =====================================================
        // FASE 3: COMMIT NOS SERVIDORES
        // =====================================================
    
        List<String> etapasConfirmadas = new ArrayList<>();
    
        for (TrechoDisponivel etapa : preparadas) {
    
            String idGlobal = etapa.detalhes().id();
    
            SolicitacaoTransacao solicitacao = new SolicitacaoTransacao(
                    transacaoId,
                    passageiro,
                    idGlobal,
                    etapa.origem(),
                    etapa.destino()
            );
    
            String resultado;
    
            try {
                String proprietario = identificadorGlobal.obterEmpresa(idGlobal);
                String idLocal = identificadorGlobal.obterIdLocal(idGlobal);
    
                if (empresa.equals(proprietario)) {
    
                    resultado = servicosServidor.confirmarReservaGlobal(
                            transacaoId,
                            idLocal
                    );
    
                } else {
    
                    URI base = enderecos.get(proprietario);
    
                    if (base == null) {
                        resultado = "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
                    } else {
                        resultado = enviarCommit(base, solicitacao);
                    }
                }
    
            } catch (InterruptedException e) {
    
                Thread.currentThread().interrupt();
                resultado = "ERRO|" + erros.BUSCA_INTERROMPIDA;
    
            } catch (IOException | RuntimeException e) {
    
                resultado = "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
            }
    
            if (resultado == null || !resultado.startsWith("OK|")) {
    
                // Não executar ABORT: os créditos já foram comprometidos.
                // Guardamos o progresso para permitir a recuperação.
                reserva = new ReservaComposta(
                        idComposta,
                        transacaoId,
                        passageiro,
                        new ArrayList<>(preparadas),
                        new ArrayList<>(etapasConfirmadas),
                        "COMMIT_PENDENTE",
                        hashTransacao
                );
    
                persistirEstadoReserva(reserva);
    
                return "ERRO|" + erros.TRANSACAO_PENDENTE + "|" + transacaoId;
            }
    
            etapasConfirmadas.add(idGlobal);
    
            // Salva o progresso de cada COMMIT.
            reserva = new ReservaComposta(
                    idComposta,
                    transacaoId,
                    passageiro,
                    new ArrayList<>(preparadas),
                    new ArrayList<>(etapasConfirmadas),
                    "COMMIT_PENDENTE",
                    hashTransacao
            );
    
            if (!persistirEstadoReserva(reserva)) {
    
                System.err.println(
                        "Falha ao persistir o progresso do COMMIT: " + idGlobal
                );
    
                return "ERRO|" + erros.TRANSACAO_PENDENTE + "|" + transacaoId;
            }
        }
    
        // =====================================================
        // FINALIZAÇÃO
        // =====================================================

        // Persiste a confirmação das etapas antes de atualizar o histórico.
        reserva = new ReservaComposta(
                idComposta,
                transacaoId,
                passageiro,
                new ArrayList<>(preparadas),
                new ArrayList<>(etapasConfirmadas),
                "HISTORICO_PENDENTE",
                hashTransacao
        );

        if (!persistirEstadoReserva(reserva)) {

            System.err.println(
                    "Não foi possível persistir o estado do histórico: "
                    + transacaoId
            );

            return "ERRO|" + erros.TRANSACAO_PENDENTE
                    + "|" + transacaoId;
        }

        // Reaproveita o mecanismo existente de atualização do histórico.
        reconciliarHistorico(reserva);

        ReservaComposta resultadoFinal =
                reservasCompostas.get(idComposta);

        if (resultadoFinal == null
                || !"CONFIRMADA".equals(resultadoFinal.estado())) {

            return "ERRO|" + erros.HISTORICO_NAO_SALVO;
        }

        return "OK|" + okays.CORRIDA_RESERVADA + "|" + idComposta;
    }

    public String cancelarDireta(String usuario, String idGlobal) {

        if (vazio(usuario) || vazio(idGlobal)) {
            return "ERRO|" + erros.MENSAGEM_INVALIDA;
        }

        try {

            String proprietario =
                    identificadorGlobal.obterEmpresa(idGlobal);

            String idLocal =
                    identificadorGlobal.obterIdLocal(idGlobal);

            String passageiro =
                    identificadorGlobal.gerar(empresa, usuario);

            // Recupera o cadastro local do passageiro.
            cliente passageiroLocal =
                    servicosServidor.obterClienteLocal(usuario);

            if (passageiroLocal == null) {
                return "ERRO|" + erros.FALHA_NA_RESERVA;
            }

            // Recupera o identificador da reserva financeira.
            String transacaoId =
                    passageiroLocal.obterReservaFinanceiraDireta(idGlobal);

            if (vazio(transacaoId)) {
                return "ERRO|" + erros.FALHA_NA_RESERVA;
            }

            // Verifica se o servidor responsável pela corrida está disponível
            // antes de executar o cancelamento financeiro.
            URI base = null;

            if (!empresa.equals(proprietario)) {

                base = enderecos.get(proprietario);

                if (base == null) {
                    return "ERRO|" + erros.SERVIDOR_INDISPONIVEL;
                }
            }

            // =================================================
            // ETAPA 1: CANCELAMENTO FINANCEIRO
            // =================================================
            
            try (ServicoBlockchain blockchain =
                    new ServicoBlockchain()) {
            
                var trecho = blockchain.consultarTrechoFinanceiro(
                        transacaoId,
                        BigInteger.ZERO
                );
            
                BigInteger estadoFinanceiro = trecho.getValue4();
            
                // Estado 0: COMPROMETIDO.
                if (BigInteger.ZERO.equals(estadoFinanceiro)) {
            
                    blockchain.cancelarReserva(
                            passageiroLocal,
                            transacaoId
                    );
            
                    // Confirma o resultado diretamente no contrato.
                    trecho = blockchain.consultarTrechoFinanceiro(
                            transacaoId,
                            BigInteger.ZERO
                    );
            
                    estadoFinanceiro = trecho.getValue4();
                }
            
                // Somente continua se estiver REEMBOLSADO.
                if (!BigInteger.valueOf(2).equals(estadoFinanceiro)) {
                    return "ERRO|" + erros.FALHA_NA_RESERVA;
                }
            }
            
            // Atualiza o controle financeiro local.
            passageiroLocal.marcarCancelamentoFinanceiroDireto(
                    idGlobal
            );
            
            if (!servicosServidor.salvarDados()) {
                return "ERRO|" + erros.FALHA_AO_SALVAR;
            }

            // =================================================
            // ETAPA 2: LIBERAR A VAGA
            // =================================================

            String resultado;

            if (empresa.equals(proprietario)) {

                // A corrida pertence a este servidor.
                resultado = servicosServidor.cancelarCorridaLocal(
                        usuario,
                        idLocal,
                        idGlobal
                );

            } else {

                // A corrida pertence a outro servidor.
                SolicitacaoCancelamento solicitacao =
                        new SolicitacaoCancelamento(
                                passageiro,
                                idGlobal
                        );

                resultado = enviarSolicitacao(
                        base,
                        "/api/cancelar",
                        solicitacao
                );

                // Atualiza o histórico no servidor do passageiro.
                if (resultado != null && resultado.startsWith("OK|")) {

                    boolean salvouHistorico =
                            servicosServidor.atualizarHistoricoLocal(
                                    usuario,
                                    idGlobal,
                                    cliente.StatusHistorico.CANCELADA_POR_PASSAGEIRO
                            );

                    if (!salvouHistorico) {
                        return "ERRO|" + erros.HISTORICO_NAO_SALVO;
                    }
                }
            }

            return resultado;

        } catch (
                ServicoBlockchain.ResultadoTransacaoDesconhecidoException e
        ) {

            System.err.println(
                    "Resultado desconhecido no cancelamento financeiro: "
                    + e.getHashTransacao()
            );

            return "ERRO|" + erros.TRANSACAO_PENDENTE;

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
            return "ERRO|" + erros.BUSCA_INTERROMPIDA;

        } catch (IOException | RuntimeException e) {

            System.err.println(
                    "Erro no cancelamento direto: " + e.getMessage()
            );

            System.err.println("ID recebido: " + idGlobal);

            e.printStackTrace();

            return "ERRO|" + erros.FALHA_NA_RESERVA;

        } catch (Exception e) {

            System.err.println(
                    "Falha no cancelamento financeiro: " + e.getMessage()
            );

            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }
    }

    private boolean abortarReservaDireta(
            String proprietario,
            String idLocal,
            URI base,
            SolicitacaoTransacao solicitacao
    ) {
    
        try {
    
            String resultado;
    
            if (empresa.equals(proprietario)) {
    
                resultado =
                        servicosServidor.abortarReservaGlobal(
                                solicitacao.transacaoId(),
                                idLocal
                        );
    
            } else {
    
                if (base == null) {
                    return false;
                }
    
                resultado = enviarAbort(base, solicitacao);
            }
    
            return resultado != null
                    && resultado.startsWith("OK|");
    
        } catch (InterruptedException e) {
    
            Thread.currentThread().interrupt();
            return false;
    
        } catch (IOException | RuntimeException e) {
    
            System.err.println(
                    "Falha ao abortar reserva: " + e.getMessage()
            );
    
            return false;
        }
    }

    public synchronized String cancelarComposta(
            String usuario, String idComposta) {
    
        if (vazio(usuario) || vazio(idComposta)) {
            return "ERRO|" + erros.BUSCA_INVALIDA;
        }
    
        ReservaComposta reserva = reservasCompostas.get(idComposta);
    
        if (reserva == null) {
            return "ERRO|" + erros.CORRIDA_NAO_RESERVADA;
        }
    
        String passageiro = identificadorGlobal.gerar(empresa, usuario);
    
        if (!reserva.passageiro().equals(passageiro)) {
            return "ERRO|" + erros.CORRIDA_NAO_RESERVADA;
        }
    
        // Se já foi cancelada, não executa novamente.
        if ("CANCELADA".equals(reserva.estado())) {
            return "OK|" + okays.CORRIDA_CANCELADA;
        }
    
        cliente passageiroLocal =
                servicosServidor.obterClienteLocal(usuario);
    
        if (passageiroLocal == null) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }
    
        /*
         * FASE 1: CANCELAMENTO FINANCEIRO
         */
    
        if ("CONFIRMADA".equals(reserva.estado())) {
    
            // Persiste a intenção antes de enviar a transação.
            ReservaComposta pendente = atualizarEstadoCancelamento(
                reserva,
                "CANCELAMENTO_PENDENTE",
                reserva.etapasCanceladas(),
                null
            );
    
            if (!persistirEstadoReserva(pendente)) {
                return "ERRO|" + erros.FALHA_AO_SALVAR;
            }
    
            reserva = pendente;
    
            try (ServicoBlockchain blockchain =
                    servicosServidor.criarBlockchain()) {
    
                TransactionReceipt recibo =
                        blockchain.cancelarReserva(
                            passageiroLocal,
                            reserva.transacaoId()
                        );
    
                String hash = recibo.getTransactionHash();
    
                ReservaComposta financeiroConfirmado =
                        atualizarEstadoCancelamento(
                            reserva,
                            "CANCELAMENTO_FINANCEIRO_CONFIRMADO",
                            reserva.etapasCanceladas(),
                            hash
                        );
    
                if (!persistirEstadoReserva(financeiroConfirmado)) {
                    return "ERRO|" + erros.FALHA_AO_SALVAR;
                }
    
                reserva = financeiroConfirmado;
    
            } catch (
                ServicoBlockchain.ResultadoTransacaoDesconhecidoException e
            ) {
    
                String hash = e.getHashTransacao();
    
                ReservaComposta atualizada =
                        atualizarEstadoCancelamento(
                            reserva,
                            "CANCELAMENTO_PENDENTE",
                            reserva.etapasCanceladas(),
                            hash
                        );
    
                if (!persistirEstadoReserva(atualizada)) {
                    return "ERRO|" + erros.FALHA_AO_SALVAR;
                }
    
                reserva = atualizada;
    
                // Sem hash, não temos como consultar nem reenviar com segurança.
                if (hash == null || hash.isBlank()) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                // Tenta descobrir o resultado da transação.
                try (ServicoBlockchain blockchain =
                        servicosServidor.criarBlockchain()) {
    
                    ServicoBlockchain.EstadoConsultaTransacao estado =
                            blockchain.consultarEstadoTransacao(hash);
    
                    if (estado ==
                            ServicoBlockchain.EstadoConsultaTransacao.PENDENTE) {
                        return "ERRO|" + erros.RESERVA_PARCIAL;
                    }
    
                    if (estado ==
                            ServicoBlockchain.EstadoConsultaTransacao.REJEITADA) {

                            // A rejeição foi confirmada pela blockchain.
                            // Permite uma nova tentativa de cancelamento.
                            ReservaComposta restaurada =
                                    atualizarEstadoCancelamento(
                                            reserva,
                                            "CONFIRMADA",
                                            reserva.etapasCanceladas(),
                                            null
                                    );
                        
                            if (!persistirEstadoReserva(restaurada)) {
                                return "ERRO|" + erros.FALHA_AO_SALVAR;
                            }
                                
                        return "ERRO|" + erros.FALHA_NA_RESERVA;
                    }
    
                    ReservaComposta financeiroConfirmado =
                            atualizarEstadoCancelamento(
                                reserva,
                                "CANCELAMENTO_FINANCEIRO_CONFIRMADO",
                                reserva.etapasCanceladas(),
                                hash
                            );
    
                    if (!persistirEstadoReserva(financeiroConfirmado)) {
                        return "ERRO|" + erros.FALHA_AO_SALVAR;
                    }
    
                    reserva = financeiroConfirmado;
    
                } catch (Exception erro) {
    
                    System.err.println(
                        "Não foi possível consultar o cancelamento financeiro: "
                        + hash
                    );
    
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
            } catch (Exception e) {
    
                // Falha conhecida: não houve confirmação financeira.
                System.err.println(
                    "Falha no cancelamento financeiro da reserva "
                    + idComposta + ": " + e.getMessage()
                );
    
                ReservaComposta restaurada =
                        atualizarEstadoCancelamento(
                            reserva,
                            "CONFIRMADA",
                            reserva.etapasCanceladas(),
                            null
                        );
    
                persistirEstadoReserva(restaurada);
    
                return "ERRO|" + erros.FALHA_NA_RESERVA;
            }
    
        } else if ("CANCELAMENTO_PENDENTE".equals(reserva.estado())) {
    
            String hash = reserva.hashCancelamentoBlockchain();
    
            // Não reenviar uma transação cujo resultado é desconhecido.
            if (hash == null || hash.isBlank()) {
                return "ERRO|" + erros.RESERVA_PARCIAL;
            }
    
            try (ServicoBlockchain blockchain =
                    servicosServidor.criarBlockchain()) {
    
                ServicoBlockchain.EstadoConsultaTransacao estado =
                        blockchain.consultarEstadoTransacao(hash);
    
                if (estado ==
                        ServicoBlockchain.EstadoConsultaTransacao.PENDENTE) {
                    return "ERRO|" + erros.RESERVA_PARCIAL;
                }
    
                if (estado ==
                        ServicoBlockchain.EstadoConsultaTransacao.REJEITADA) {
                    
                    // A rejeição foi confirmada pela blockchain.
                    // Permite uma nova tentativa de cancelamento.
                    ReservaComposta restaurada =
                            atualizarEstadoCancelamento(
                                    reserva,
                                    "CONFIRMADA",
                                    reserva.etapasCanceladas(),
                                    null
                            );
                
                    if (!persistirEstadoReserva(restaurada)) {
                        return "ERRO|" + erros.FALHA_AO_SALVAR;
                    }

                    return "ERRO|" + erros.FALHA_NA_RESERVA;
                }
    
                ReservaComposta financeiroConfirmado =
                        atualizarEstadoCancelamento(
                            reserva,
                            "CANCELAMENTO_FINANCEIRO_CONFIRMADO",
                            reserva.etapasCanceladas(),
                            hash
                        );
    
                if (!persistirEstadoReserva(financeiroConfirmado)) {
                    return "ERRO|" + erros.FALHA_AO_SALVAR;
                }
    
                reserva = financeiroConfirmado;
    
            } catch (Exception e) {
    
                System.err.println(
                    "Falha ao consultar transação de cancelamento: " + hash
                );
    
                return "ERRO|" + erros.RESERVA_PARCIAL;
            }
        }
    
        // Não permite propagar o cancelamento sem confirmação financeira.
        if (!"CANCELAMENTO_FINANCEIRO_CONFIRMADO".equals(reserva.estado())) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }
    
        /*
         * FASE 2: CANCELAMENTO DAS ETAPAS
         */
    
        List<TrechoDisponivel> etapas = reserva.etapas();
    
        List<String> etapasCanceladas =
                new ArrayList<>(reserva.etapasCanceladas());
    
        for (int i = etapas.size() - 1; i >= 0; i--) {
    
            TrechoDisponivel etapa = etapas.get(i);
    
            if (etapa == null
                    || etapa.detalhes() == null
                    || vazio(etapa.detalhes().id())) {
                return "ERRO|" + erros.ETAPA_INVALIDA;
            }
    
            String idGlobal = etapa.detalhes().id();
    
            // Não repete etapas já processadas.
            if (etapasCanceladas.contains(idGlobal)) {
                continue;
            }
    
            String proprietario;
            String idLocal;
    
            try {
                proprietario =
                        identificadorGlobal.obterEmpresa(idGlobal);
    
                idLocal =
                        identificadorGlobal.obterIdLocal(idGlobal);
    
            } catch (RuntimeException e) {
                return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
            }
    
            SolicitacaoTransacao solicitacao =
                    new SolicitacaoTransacao(
                        reserva.transacaoId(),
                        reserva.passageiro(),
                        idGlobal,
                        etapa.origem(),
                        etapa.destino()
                    );
    
            String resultado;
    
            try {
    
                if (empresa.equals(proprietario)) {
    
                    resultado =
                            servicosServidor.cancelarReservaCompostaGlobal(
                                reserva.transacaoId(),
                                reserva.passageiro(),
                                idLocal,
                                idGlobal,
                                etapa.origem(),
                                etapa.destino()
                            );
    
                } else {
    
                    URI base = enderecos.get(proprietario);
    
                    if (base == null) {
                        resultado = null;
                    } else {
                        resultado = enviarCancelamento(base, solicitacao);
                    }
                }
    
            } catch (InterruptedException e) {
    
                Thread.currentThread().interrupt();
                resultado = null;
    
            } catch (IOException | RuntimeException e) {
    
                resultado = null;
            }
    
            if (resultado == null || !resultado.startsWith("OK|")) {
    
                System.err.println(
                    "Falha ao cancelar etapa " + idGlobal
                    + " da reserva " + idComposta
                );
    
                return "ERRO|" + erros.RESERVA_PARCIAL;
            }
    
            // Registra imediatamente o sucesso desta etapa.
            etapasCanceladas.add(idGlobal);
    
            ReservaComposta atualizada =
                    atualizarEstadoCancelamento(
                        reserva,
                        "CANCELAMENTO_FINANCEIRO_CONFIRMADO",
                        etapasCanceladas,
                        reserva.hashCancelamentoBlockchain()
                    );
    
            if (!persistirEstadoReserva(atualizada)) {
                return "ERRO|" + erros.FALHA_AO_SALVAR;
            }
    
            reserva = atualizada;
        }
    
        /*
         * FASE 3: HISTÓRICO E FINALIZAÇÃO
         */
    
        List<String> idsCorridas = etapas.stream()
                .map(e -> e.detalhes().id())
                .toList();
    
        if (!servicosServidor.removerHistoricoComposto(
                reserva.passageiro(),
                idsCorridas,
                cliente.StatusHistorico.CANCELADA_POR_PASSAGEIRO)) {
    
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
    
        ReservaComposta finalizada =
                atualizarEstadoCancelamento(
                    reserva,
                    "CANCELADA",
                    etapasCanceladas,
                    reserva.hashCancelamentoBlockchain()
                );
    
        if (!persistirEstadoReserva(finalizada)) {
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
    
        // Mantemos o registro CANCELADA no mapa para permitir
        // que uma repetição da solicitação seja respondida com sucesso.
    
        return "OK|" + okays.CORRIDA_CANCELADA;
    }



    private String enviarPrepare(URI base, SolicitacaoTransacao s) throws IOException, InterruptedException {
        return enviarSolicitacaoTransacao(
            base, "/api/reserva/preparar", s);
    }


    private String enviarCommit(URI base, SolicitacaoTransacao s) throws IOException, InterruptedException {
        return enviarSolicitacaoTransacao(
            base, "/api/reserva/confirmar", s);
    }


    private String enviarAbort(URI base, SolicitacaoTransacao s) throws IOException, InterruptedException {
        return enviarSolicitacaoTransacao(
            base, "/api/reserva/abortar", s);
    }

    private String enviarCancelamento(URI base, SolicitacaoTransacao s) throws IOException, InterruptedException {
        return enviarSolicitacaoTransacao(
            base, "/api/reserva/cancelar", s);
    }

    private SolicitacaoTransacao lerSolicitacaoTransacao(HttpExchange ex) throws IOException {
        String corpo = new String(
            ex.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8);

        return AdaptadorJson.ler(corpo, SolicitacaoTransacao.class);
    }

    private boolean validarSolicitacaoTransacao(SolicitacaoTransacao s) {
        return s != null && !vazio(s.transacaoId()) && !vazio(s.passageiro()) && !vazio(s.idCorrida())
            && !vazio(s.origem()) && !vazio(s.destino())
            && s.passageiro().matches("[^:]+:[^:]+") && s.idCorrida().matches("[^:]+:[^:]+");
    }

    private void prepararReserva(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoTransacao s;

        try {
            s = lerSolicitacaoTransacao(ex);
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (!validarSolicitacaoTransacao(s)) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        String proprietario =
            identificadorGlobal.obterEmpresa(s.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal =
            identificadorGlobal.obterIdLocal(s.idCorrida());

        String resultado = servicosServidor.prepararReservaGlobal(
            s.transacaoId(),
            s.passageiro(),
            idLocal,
            s.origem(),
            s.destino()
        );

        responder(ex, 200, new RespostaReserva(resultado));
    }

    private void confirmarReserva(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoTransacao s;

        try {
            s = lerSolicitacaoTransacao(ex);
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (!validarSolicitacaoTransacao(s)) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        String proprietario =
            identificadorGlobal.obterEmpresa(s.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal =
            identificadorGlobal.obterIdLocal(s.idCorrida());

        String resultado = servicosServidor.confirmarReservaGlobal(
            s.transacaoId(),
            idLocal
        );

        responder(ex, 200, new RespostaReserva(resultado));
    }

    private void abortarReserva(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoTransacao s;

        try {
            s = lerSolicitacaoTransacao(ex);
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (!validarSolicitacaoTransacao(s)) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        String proprietario =
            identificadorGlobal.obterEmpresa(s.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal =
            identificadorGlobal.obterIdLocal(s.idCorrida());

        String resultado = servicosServidor.abortarReservaGlobal(
            s.transacaoId(),
            idLocal
        );

        responder(ex, 200, new RespostaReserva(resultado));
    }

    private void cancelarReservaComposta(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoTransacao s;

        try {
            s = lerSolicitacaoTransacao(ex);
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (!validarSolicitacaoTransacao(s)) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        String proprietario =
            identificadorGlobal.obterEmpresa(s.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal =
            identificadorGlobal.obterIdLocal(s.idCorrida());

        String resultado =
            servicosServidor.cancelarReservaCompostaGlobal(
                s.transacaoId(),
                s.passageiro(),
                idLocal,
                s.idCorrida(),
                s.origem(),
                s.destino()
            );

        responder(ex, 200, new RespostaReserva(resultado));
    }

    private void consultarTrechoReserva(HttpExchange ex)
            throws IOException {
    
        if (!verificarMetodo(ex, "GET")) {
            return;
        }
    
        String query = ex.getRequestURI().getRawQuery();
    
        String transacaoId = parametro(query, "transacaoId");
        String idCorrida = parametro(query, "idCorrida");
    
        if (vazio(transacaoId) || vazio(idCorrida)) {
            responder(ex, 400, new Erro("PARAMETROS_INVALIDOS"));
            return;
        }
    
        // Procura a reserva pelo identificador da transação.
        ReservaComposta encontrada = null;
    
        for (ReservaComposta reserva : reservasCompostas.values()) {
    
            if (transacaoId.equals(reserva.transacaoId())) {
                encontrada = reserva;
                break;
            }
        }
    
        if (encontrada == null) {
            responder(ex, 404, new Erro("RESERVA_NAO_ENCONTRADA"));
            return;
        }
    
        // Só consultamos reservas efetivamente confirmadas.
        if (!"CONFIRMADA".equals(encontrada.estado())) {
            responder(ex, 409, new Erro("RESERVA_NAO_CONFIRMADA"));
            return;
        }
    
        // Procura a corrida na lista ordenada de etapas.
        List<TrechoDisponivel> etapas = encontrada.etapas();
    
        if (etapas == null || etapas.isEmpty()) {
            responder(ex, 409, new Erro("ETAPAS_INVALIDAS"));
            return;
        }
    
        int indiceEncontrado = -1;
    
        for (int i = 0; i < etapas.size(); i++) {
    
            TrechoDisponivel etapa = etapas.get(i);
    
            if (etapa != null
                    && etapa.detalhes() != null
                    && idCorrida.equals(etapa.detalhes().id())) {
    
                indiceEncontrado = i;
                break;
            }
        }
    
        if (indiceEncontrado == -1) {
            responder(ex, 404, new Erro("CORRIDA_NAO_PERTENCE_A_RESERVA"));
            return;
        }
    
        DadosTrechoReserva dados =
                consultarTrechoLocal(transacaoId, idCorrida);
        
        if (dados == null) {
            responder(ex, 404, new Erro("TRECHO_NAO_ENCONTRADO"));
            return;
        }
    
        responder(ex, 200, dados);
    }

    private DadosTrechoReserva consultarTrechoLocal(
            String transacaoId,
            String idCorrida
    ) {
    
        for (ReservaComposta reserva : reservasCompostas.values()) {
    
            if (!transacaoId.equals(reserva.transacaoId())) {
                continue;
            }
    
            if (!"CONFIRMADA".equals(reserva.estado())) {
                return null;
            }
    
            List<TrechoDisponivel> etapas = reserva.etapas();
    
            if (etapas == null) {
                return null;
            }
    
            for (int i = 0; i < etapas.size(); i++) {
    
                TrechoDisponivel etapa = etapas.get(i);
    
                if (etapa != null
                        && etapa.detalhes() != null
                        && idCorrida.equals(etapa.detalhes().id())) {
    
                    return new DadosTrechoReserva(
                            reserva.transacaoId(),
                            reserva.passageiro(),
                            idCorrida,
                            i,
                            reserva.estado()
                    );
                }
            }
    
            return null;
        }
    
        return null;
    }

    public DadosTrechoReserva consultarTrechoRemoto(
            String passageiro,
            String transacaoId,
            String idCorrida
    ) throws IOException, InterruptedException {
    
        if (vazio(passageiro)
                || vazio(transacaoId)
                || vazio(idCorrida)) {
    
            throw new IllegalArgumentException(
                    "Dados da consulta inválidos."
            );
        }
    
        // Identifica a empresa responsável pela reserva.
        String proprietario =
                identificadorGlobal.obterEmpresa(passageiro);
    
        URI base = enderecos.get(proprietario);
    
        // Se a reserva pertence a este servidor,
        // não precisamos fazer uma requisição HTTP.
        if (empresa.equals(proprietario)) {
            return consultarTrechoLocal(transacaoId, idCorrida);
        }
    
        if (base == null) {
            throw new IOException(
                    "Servidor responsável pela reserva indisponível."
            );
        }
    
        String parametros =
                "transacaoId=" + URLEncoder.encode(
                        transacaoId, StandardCharsets.UTF_8)
                + "&idCorrida=" + URLEncoder.encode(
                        idCorrida, StandardCharsets.UTF_8);
    
        URI uri = base.resolve("/api/reserva/trecho?" + parametros);
    
        HttpResponse<String> resposta = get(uri);
    
        if (resposta.statusCode() == 404) {
            return null;
        }
    
        if (resposta.statusCode() != 200) {
            throw new IOException(
                    "Falha na consulta da reserva. HTTP "
                    + resposta.statusCode()
                    + ": " + resposta.body()
            );
        }
    
        return AdaptadorJson.ler(
                resposta.body(),
                DadosTrechoReserva.class
        );
    }

    private boolean abortarEtapasPreparadas(List<TrechoDisponivel> preparadas, String passageiro, String transacaoId) {

        boolean sucesso = true;

        for (TrechoDisponivel etapa : preparadas) {

            String idGlobal = etapa.detalhes().id();
            String proprietario = identificadorGlobal.obterEmpresa(idGlobal);
            String idLocal = identificadorGlobal.obterIdLocal(idGlobal);

            SolicitacaoTransacao solicitacao = new SolicitacaoTransacao(
                transacaoId,
                passageiro,
                idGlobal,
                etapa.origem(),
                etapa.destino()
            );

            try {
                String resultado;

                if (empresa.equals(proprietario)) {

                    resultado = servicosServidor.abortarReservaGlobal(
                        transacaoId, idLocal
                    );

                } else {

                    URI base = enderecos.get(proprietario);

                    if (base == null) {
                        sucesso = false;
                        continue;
                    }

                    resultado = enviarAbort(base, solicitacao);
                }

                if (resultado == null || !resultado.startsWith("OK|")) {
                    sucesso = false;
                }

            } catch (IOException | InterruptedException | RuntimeException e) {

                sucesso = false;

                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        return sucesso;
    }

    // Recebe uma solicitação para desfazer uma reserva.
    private void cancelar(HttpExchange ex) throws IOException {
        if (!verificarMetodo(ex, "POST")) return;

        SolicitacaoReserva solicitacao;

        try {
            String corpo = new String(
                ex.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
            );

            solicitacao = AdaptadorJson.ler(
                corpo, SolicitacaoReserva.class
            );
        } catch (RuntimeException e) {
            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        if (solicitacao == null
                || vazio(solicitacao.passageiro())
                || vazio(solicitacao.idCorrida())
                || !solicitacao.passageiro().matches("[^:]+:[^:]+")
                || !solicitacao.idCorrida().matches("[^:]+:[^:]+")) {

            responder(ex, 400, new Erro("SOLICITACAO_INVALIDA"));
            return;
        }

        String proprietario =
            identificadorGlobal.obterEmpresa(solicitacao.idCorrida());

        if (!empresa.equals(proprietario)) {
            responder(ex, 403, new Erro("PROPRIETARIO_INCORRETO"));
            return;
        }

        String idLocal =
            identificadorGlobal.obterIdLocal(solicitacao.idCorrida());

        String resultado = servicosServidor.cancelarCorridaGlobal(
            solicitacao.passageiro(),
            null,
            idLocal,
            solicitacao.idCorrida()
        );

        if (resultado.startsWith("OK")) {
            publicou();
        }

        responder(ex, 200, new RespostaReserva(resultado));
    }

    private int vagasDisponiveis(corrida c, String origem, String destino) {
        int[] reserva;

        try {
            reserva = c.vetorReserva(origem, destino);
        } catch (IllegalArgumentException e) {
            return 0;
        }

        List<Integer> vagas = c.getTrechos();
        int minimo = Integer.MAX_VALUE;

        for (int i = 0; i < reserva.length; i++) {
            if (reserva[i] == 1) {
                minimo = Math.min(minimo, vagas.get(i));
            }
        }

        return minimo == Integer.MAX_VALUE ? 0 : minimo;
    }

    private LocalDateTime converterHorario(String horario) {
        if (horario == null || horario.isBlank()) {
            throw new IllegalArgumentException("Horario vazio");
        }

        String[] partes = horario.split("&", -1);

        if (partes.length != 4) {
            throw new IllegalArgumentException("Formato de horario invalido");
        }

        int dia = Integer.parseInt(partes[0]);
        int mes = Integer.parseInt(partes[1]);
        int ano = Integer.parseInt(partes[2]);

        String[] horaMinuto = partes[3].split(":", -1);

        if (horaMinuto.length != 2) {
            throw new IllegalArgumentException("Horario invalido");
        }

        int hora = Integer.parseInt(horaMinuto[0]);
        int minuto = Integer.parseInt(horaMinuto[1]);

        return LocalDateTime.of(ano, mes, dia, hora, minuto);
    }

    // Recebe a consulta do cliente e combina o índice local com as consultas aos proprietários.
    public String buscar(String dados) {
        System.out.println("=== INICIANDO BUSCA ===");
        
        String[] partes = dados.split(";", -1);

        if (partes.length < 2 || vazio(partes[0]) || vazio(partes[1])) {
            return "ERRO|" + erros.BUSCA_INVALIDA;
        }

        String origem = partes[0].trim();
        String destino = partes[1].trim();

        if (origem.equals(destino)) {
            return "ERRO|" + erros.BUSCA_INVALIDA;
        }

        // 1. Gera os trechos possíveis usando o índice replicado.
        Map<ConsultaTrecho, List<String>> candidatos =
                gerarTrechosCandidatos();

        // 2. Consulta os proprietários e confirma a disponibilidade.
        List<TrechoDisponivel> trechosDisponiveis =
                consultarTodosTrechos(candidatos);

        // 3. Separa as corridas diretas.
        List<TrechoDisponivel> diretas = new ArrayList<>();

        for (TrechoDisponivel trecho : trechosDisponiveis) {

            if (trecho.origem().equals(origem)
                    && trecho.destino().equals(destino)) {

                diretas.add(trecho);
            }
        }

        // 4. Organiza os trechos por cidade de origem.
        Map<String, List<TrechoDisponivel>> porOrigem = new HashMap<>();

        for (TrechoDisponivel trecho : trechosDisponiveis) {

            porOrigem.computeIfAbsent(
                    trecho.origem(),
                    k -> new ArrayList<>()
            ).add(trecho);
        }

        // 5. Procura soluções compostas por quantidade de corridas.
        List<CaminhoEncontrado> solucoes = new ArrayList<>();

        int quantidade = 2;

        while (quantidade <= trechosDisponiveis.size()) {

            buscarCaminhos(origem, destino, quantidade,
                    null,
                    new ArrayList<>(),
                    new ArrayList<>(List.of(origem)),
                    new HashSet<>(),
                    porOrigem, solucoes);

            // Encontrou soluções neste nível: não procura níveis maiores.
            if (!solucoes.isEmpty()) {
                break;
            }

            quantidade++;
        }

        // 6. Monta os objetos corridaComposta encontrados.
        List<String> resultados = new ArrayList<>();

        for (TrechoDisponivel direta : diretas) {
            resultados.add(formatarDireta(direta));
        }

        for (CaminhoEncontrado caminho : solucoes) {

            corridaComposta composta = criarComposta(caminho);

            compostas.put(composta.getID(), composta);

            resultados.add(formatarComposta(composta, caminho.trechos()));
        }

        if (resultados.isEmpty()) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        return "OK|" + okays.CORRIDA_ENCONTRADA + "|" + String.join("~", resultados);
    }

    private void buscarCaminhos(String atual, String destino, int quantidadeMaxima, LocalDateTime ultimaPartida,
        List<TrechoDisponivel> caminho, List<String> paradas, Set<String> idsUtilizados,
        Map<String, List<TrechoDisponivel>> porOrigem, List<CaminhoEncontrado> solucoes) {

        // Chegamos ao destino.
        if (atual.equals(destino)) {

            if (caminho.size() == quantidadeMaxima) {

                solucoes.add(new CaminhoEncontrado(
                        new ArrayList<>(caminho),
                        new ArrayList<>(paradas)
                ));
            }

            return;
        }

        // Já utilizamos a quantidade máxima de corridas.
        if (caminho.size() >= quantidadeMaxima) {
            return;
        }

        List<TrechoDisponivel> proximos = porOrigem.get(atual);

        if (proximos == null) {
            return;
        }

        for (TrechoDisponivel proximo : proximos) {

            Detalhes detalhes = proximo.detalhes();

            String id = detalhes.id();
            String proximaCidade = proximo.destino();

            // Não reutiliza a mesma corrida.
            if (idsUtilizados.contains(id)) {
                continue;
            }

            // Evita retornar a uma cidade já visitada.
            if (paradas.contains(proximaCidade)) {
                continue;
            }

            LocalDateTime horario;

            try {
                horario = converterHorario(detalhes.horario());
            } catch (RuntimeException e) {
                continue;
            }

            // A próxima partida deve ocorrer pelo menos uma hora
            // depois da partida da corrida anterior.
            if (ultimaPartida != null
                    && horario.isBefore(ultimaPartida.plusHours(1))) {
                continue;
            }

            // Adiciona a corrida e a cidade ao caminho atual.
            caminho.add(proximo);
            paradas.add(proximaCidade);
            idsUtilizados.add(id);

            buscarCaminhos(proximaCidade, destino, quantidadeMaxima,
                    horario, caminho, paradas, idsUtilizados,
                    porOrigem, solucoes);

            // Desfaz as alterações para testar outras possibilidades.
            caminho.remove(caminho.size() - 1);
            paradas.remove(paradas.size() - 1);
            idsUtilizados.remove(id);
        }
    }


    private corridaComposta criarComposta(CaminhoEncontrado caminho) {
        List<TrechoDisponivel> trechos = caminho.trechos();

        Map<String, int[]> corridas = new LinkedHashMap<>();
        List<String> motoristas = new ArrayList<>();

        int precoTotal = 0;

        // Cada corrida cobre um trecho do itinerário.
        for (int i = 0; i < trechos.size(); i++) {

            Detalhes detalhes = trechos.get(i).detalhes();

            int[] vetor = new int[trechos.size()];
            vetor[i] = 1;

            corridas.put(detalhes.id(), vetor);

            motoristas.add(detalhes.motorista());

            precoTotal += detalhes.preco();
        }

        String id = "COM" + UUID.randomUUID()
                .toString().replace("-", "").substring(0, 8);

        corridaComposta composta = new corridaComposta(id, caminho.paradas(),
            corridas, motoristas, precoTotal);

        etapasCompostas.put(composta.getID(), new ArrayList<>(caminho.trechos()));

        compostas.put(composta.getID(), composta);

        return composta;
    }

    private String formatarDireta(TrechoDisponivel trecho) {
        Detalhes d = trecho.detalhes();

        return "DIRETA;" +
            d.id() + ";" +
            trecho.origem() + ";" +
            trecho.destino() + ";" +
            d.preco() + ";" +
            d.horario() + ";" +
            d.motorista() + ";" +
            d.vagas();
    }

    private String formatarComposta(
            corridaComposta composta,
            List<TrechoDisponivel> etapas) {

        List<String> dadosEtapas = new ArrayList<>();

        for (TrechoDisponivel etapa : etapas) {
            Detalhes d = etapa.detalhes();

            dadosEtapas.add(
                d.id() + ";" +
                etapa.origem() + ";" +
                etapa.destino() + ";" +
                d.preco() + ";" +
                d.horario() + ";" +
                d.motorista() + ";" +
                d.vagas()
            );
        }

        return "COMPOSTA;" +
            composta.getID() + ";" +
            composta.getOrigem() + ";" +
            composta.getDestino() + ";" +
            composta.getPreco() + ";" +
            String.join("#", dadosEtapas);
    }

    private Map<ConsultaTrecho, List<String>> gerarTrechosCandidatos() {
        Map<ConsultaTrecho, List<String>> candidatos = new HashMap<>();

        synchronized (travaIndice) {

            for (Oferta oferta : indice.values()) {

                List<String> cidades = oferta.cidades();

                // Gera todos os pares possíveis de cidades da rota.
                for (int i = 0; i < cidades.size() - 1; i++) {

                    for (int j = i + 1; j < cidades.size(); j++) {

                        String origem = cidades.get(i);
                        String destino = cidades.get(j);

                        ConsultaTrecho consulta = new ConsultaTrecho(
                            oferta.empresa(),
                            origem,
                            destino
                        );

                        candidatos.computeIfAbsent(
                            consulta,
                            k -> new ArrayList<>()
                        ).add(oferta.chave());
                    }
                }
            }
        }

        return candidatos;
    }
        
    private List<TrechoDisponivel> consultarTodosTrechos(Map<ConsultaTrecho, List<String>> candidatos) {

        List<CompletableFuture<List<TrechoDisponivel>>> futuros =
            new ArrayList<>();

        // Cria uma consulta paralela para cada grupo de empresa, origem e destino.
        for (var entrada : candidatos.entrySet()) {

            ConsultaTrecho consulta = entrada.getKey();
            List<String> ids = List.copyOf(entrada.getValue());

            futuros.add(
                CompletableFuture.supplyAsync(() -> {

                    List<Detalhes> detalhes = consultarGrupo(consulta, ids);

                    List<TrechoDisponivel> confirmados = new ArrayList<>();

                    for (Detalhes d : detalhes) {
                        confirmados.add(new TrechoDisponivel(
                            d,
                            consulta.origem(),
                            consulta.destino()
                        ));
                    }

                    return confirmados;

                }, consultas)
            );
        }

        // Reúne as respostas.
        List<TrechoDisponivel> resultados = new ArrayList<>();

        for (CompletableFuture<List<TrechoDisponivel>> futuro : futuros) {

            try {
                resultados.addAll(futuro.get(5, TimeUnit.SECONDS));

            } catch (TimeoutException e) {
                futuro.cancel(true);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return resultados;

            } catch (ExecutionException e) {
                System.err.println(
                    "Erro consultando trechos: " + e.getCause()
                );
            }
        }
        
        System.out.println("=== TRECHOS CANDIDATOS ===");

        for (var entrada : candidatos.entrySet()) {
            System.out.println(
                entrada.getKey() + " -> " + entrada.getValue()
            );
        }

        return resultados;
    }


    // Recebe uma empresa, as ofertas candidatas dessa empresa e a origem e o destino desejados.
    private List<Detalhes> consultarGrupo(ConsultaTrecho consulta, List<String> ids) {
        // Lista local de resultados
        List<Detalhes> detalhes = new ArrayList<>();

        String proprietario = consulta.proprietario();
        String origem = consulta.origem();
        String destino = consulta.destino();

        try {

            // Consulta diretamente o armazenamento local.
            if (proprietario.equals(empresa)) {

                for (String id : ids) {
                    String idLocal = identificadorGlobal.obterIdLocal(id);

                    corrida c = servicosServidor.obterCorridaDisponivel(idLocal, origem, destino);

                    if (c != null) {
                         detalhes.add(new Detalhes(
                                empresa,
                                id,
                                true,
                                c.getPreco(),
                                c.getHorario().toString(),
                                identificadorGlobal.gerar(empresa, c.getmotorista()),
                                vagasDisponiveis(c, origem, destino)));
                    }
                }

            } else {
                // Consulta a empresa proprietária pela REST.
                URI base = enderecos.get(proprietario);

                if (base == null) {
                    return detalhes;
                }

                for (int i = 0; i < ids.size(); i += 40) {

                    int fim = Math.min(i + 40, ids.size());

                    String lote = String.join(",", ids.subList(i, fim));

                    String parametros = "ids=" + URLEncoder.encode(lote, StandardCharsets.UTF_8) +
                                    "&origem=" + URLEncoder.encode(origem, StandardCharsets.UTF_8) +
                                    "&destino=" + URLEncoder.encode(destino, StandardCharsets.UTF_8);

                    URI uri = base.resolve("/api/corridas?" + parametros);
                    
                    System.out.println("Consultando servidor: " + proprietario);
                    System.out.println("URI: " + uri);
                    System.out.println("IDs: " + ids);

                    HttpResponse<String> resp = get(uri);

                    if (resp.statusCode() != 200) {
                        return detalhes;
                    }

                    System.out.println("Status HTTP: " + resp.statusCode());
                    System.out.println("Resposta: " + resp.body());

                    List<Detalhes> recebidos = AdaptadorJson.ler(resp.body(), TIPO_DETALHES);

                    if (recebidos != null) {
                        detalhes.addAll(recebidos);
                    }
                }
            }

            // Filtra os resultados confirmados pelo proprietário.
            Set<String> idsPermitidos = new HashSet<>(ids);

             detalhes.removeIf(d -> d == null || !idsPermitidos.contains(d.id()) ||
                    !d.disponivel() || d.preco() < 0 || !proprietario.equals(d.empresa()));

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

        } catch (IOException | RuntimeException e) {

            System.err.println("Falha consultando " + proprietario + ": " + e.getMessage());
        }

        return detalhes;
    }

    // Concentra a criação e o envio das requisições GET.
    private HttpResponse<String> get(URI uri) throws IOException, InterruptedException {

        return http.send(HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(3)) // define um limite para a requisição
                        .GET() // define o método HTTP
                        .build(),
                            HttpResponse.BodyHandlers.ofString());
    }

    // Valida o verbo HTTP
    private static boolean verificarMetodo(HttpExchange ex, String esperado) throws IOException {
        // Se o método recebido for o esperado, a função retorna true, permitindo continuar o processamento.
        if (esperado.equals(ex.getRequestMethod()))
            return true;

        // Retorna HTTP 405, que indica método não permitido para aquele endpoint
        responder(ex, 405, new Erro(erros.METODO_INVALIDO));

        return false;
    }

    // Extraí parâmetros da URL
    private static String parametro(String query, String nome) {
        // Se a URL não tiver parâmetros, retornamos uma string vazia.
        if (query == null) return "";

        // Cada parte é separada em chave e valor, limitando a divisão a duas partes
        for (String parte : query.split("&")) {
            String[] kv = parte.split("=", 2);
            
            // Quando a chave procurada é encontrada, decodificamos o valor e o devolvemos
            if (kv[0].equals(nome)) {
                return URLDecoder.decode(
                        kv.length > 1 ? kv[1] : "",
                        StandardCharsets.UTF_8);
            }
        }

        // Retornamos uma string vazia se a chave não existir
        return "";
    }   

    // Retorna true quando a string é nula, vazia ou composta somente por espaços em branco.
    // Evita repetir verificações de nulidade e espaços em todos os métodos.
    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    // Recebe a requisição HTTP, o código de resposta e o objeto que será enviado e envia Json pela API REST
    private static void responder(HttpExchange ex, int status, Object dados) throws IOException {

        byte[] bytes = AdaptadorJson.gerar(dados) // Transforma o objeto em JSON
                .getBytes(StandardCharsets.UTF_8); // Converte o texto em bytes para a transmissão pela rede.

        // Informa ao destinatário que o corpo da resposta é JSON codificado em UTF-8.
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");

        // Envia o código HTTP e o tamanho do corpo.
        ex.sendResponseHeaders(status, bytes.length);
        
        // Escreve os bytes da resposta e fecha o fluxo automaticamente ao sair do try.
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
