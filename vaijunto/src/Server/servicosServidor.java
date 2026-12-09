package vaijunto.src.Server;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.HashMap;

import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.ZoneId;

import vaijunto.src.Blockchain.GerenciadorCarteiras;
import vaijunto.src.Blockchain.ServicoBlockchain;
import vaijunto.src.model.*;

public class servicosServidor {
    
    public record ResultadoCancelamento(
        String resposta,
        List<String> passageirosAfetados
    ) {}


    private static String empresa;

    private static Map<String, cliente> registros = new HashMap<String, cliente>();
    private static Map<String, corrida> corridas = new HashMap<String, corrida>();
    private static Map<String, Consorcio.ReservaComposta> reservasCompostas = new HashMap<>();
    private static int IDcounter = 1;

    // registra o nome da empresa responsavel pela instância para identificação
    public static synchronized String configurarEmpresa(String nomeEmpresa) {
        if (!"EMP_A".equals(nomeEmpresa)
            && !"EMP_B".equals(nomeEmpresa)
            && !"EMP_C".equals(nomeEmpresa)) {

            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        empresa = nomeEmpresa;

        try {
            PersistenciaJson.Snapshot snapshot = PersistenciaJson.carregar(empresa);

            if (snapshot != null) {
                // Recupera os dados salvos anteriormente.
                registros = snapshot.registros;
                corridas = snapshot.corridas;
                IDcounter = snapshot.IDcounter;

                System.out.println("Dados recuperados da empresa: " + empresa);
                System.out.println("Clientes carregados: " + registros.size());
                System.out.println("Corridas carregadas: " + corridas.size());
            } else {
                // Primeira inicialização dessa empresa.
                registros = new HashMap<>();
                corridas = new HashMap<>();
                IDcounter = 1;

                System.out.println("Nenhum arquivo anterior encontrado para " + empresa);
            }

            return "OK|" + okays.EMPRESA_CONFIGURADA;

        } catch (java.io.IOException e) {
            System.err.println("Falha ao carregar dados: " + e.getMessage());
            return "ERRO|" + erros.FALHA_AO_CARREGAR;
        }
    }

    public static boolean salvarDados() {
        try {
            PersistenciaJson.salvar(
                    empresa,
                    registros,
                    corridas,
                    reservasCompostas,
                    IDcounter);

            return true;

        } catch (java.io.IOException e) {
            System.err.println(
                    "Falha ao salvar dados da empresa " + empresa
                    + ": " + e.getMessage());

            return false;
        }
    }

    static ServicoBlockchain criarBlockchain() throws Exception {

        ServicoBlockchain blockchain = new ServicoBlockchain();

        try {
            blockchain.configurarEmpresa(empresa);
            return blockchain;

        } catch (Exception e) {
            blockchain.close();
            throw e;
        }
    }

    private static void registrarCorridaBlockchain(
            String idGlobal,
            String idMotoristaGlobal,
            String origem,
            String destino,
            long horarioPartida,
            int bancos,
            int preco
    ) throws Exception {
    
        ServicoBlockchain blockchain = criarBlockchain();
    
        try {
            blockchain.registrarCorridaDaEmpresa(
                    idGlobal,
                    idMotoristaGlobal,
                    origem,
                    destino,
                    BigInteger.valueOf(horarioPartida),
                    BigInteger.valueOf(bancos),
                    BigInteger.valueOf(preco)
            );
    
        } finally {
            try {
                blockchain.close();
    
            } catch (Exception e) {
                System.err.println(
                        "Falha ao fechar o serviço blockchain: "
                        + e.getMessage()
                );
            }
        }
    }

    public synchronized static void configurarReservasCompostas(
        Map<String, Consorcio.ReservaComposta> reservas) {
        reservasCompostas = reservas;
    }
    
    public synchronized static java.util.List<corrida> listarCorridasLocais() {
        return new java.util.ArrayList<>(corridas.values());
    }

    public synchronized static corrida obterCorridaLocal(String id) {
        return corridas.get(id);
    }
    
    // Faz o login do cliente, verificando se o usuário não está logado, se a senha está correta e se o usuário existe no sistema
    // login[0] = usuario
    // login[1] = senha
    public synchronized static String login(String dados) {
        String[] login = dados.split(";", -1);

        if (login.length != 2 ||
                login[0].isBlank() ||
                login[1].isBlank()) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        cliente usuario = registros.get(login[0]);

        if (usuario == null) {
            return "ERRO|" + erros.USUARIO_SEM_REGISTRO;
        }

        if (!usuario.getSenha().equals(login[1])) {
            return "ERRO|" + erros.SENHA_ERRADA;
        }

        System.out.println("Login realizado: " + usuario.getUsuario());

        return "OK|" + okays.USUARIO_LOGADO + "|" + login[0];
    }


    // Adiciona um usuário novo nos registros, verificando se no meio tempo outro usuário não criou uma conta com mesmo nome
    // registro[0] = usuario
    // registro[1] = senha
    // registro[2] = cpf
    // registro[3] = veiculo
    public synchronized static String registro(String dados) {

        String registro[] = dados.split("\\;");

        if (registro.length < 3 || registro.length > 4
                || registro[0].isBlank()
                || registro[1].isBlank()) {

            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        if (empresa == null) {
            return "ERRO|" + erros.MENSAGEM_INVALIDA;
        }

        // Verifica se o usuário já existe.
        String checagem = existeUsuario(registro[0]);

        if (checagem.startsWith("ERRO")) {
            return checagem;
        }

        cliente novo;

        if (registro.length == 4) {

            String dadosMotorista[] = registro[3].split("\\&");

            if (dadosMotorista.length != 4) {
                return "ERRO|" + erros.ENTRADA_INVALIDA;
            }

            motorista veiculo = new motorista(
                    dadosMotorista[0],
                    dadosMotorista[1],
                    dadosMotorista[2],
                    dadosMotorista[3]
            );

            novo = new cliente(
                    registro[0],
                    registro[1],
                    registro[2],
                    empresa,
                    veiculo
            );

        } else {

            novo = new cliente(
                    registro[0],
                    registro[1],
                    registro[2],
                    empresa
            );
        }

        // Garante que o usuário tenha uma identidade.
        novo.garantirIdentidade();

        // Cria a carteira individual.
        try {

            GerenciadorCarteiras.criarPara(novo);

        } catch (Exception e) {

            System.err.println(
                    "Falha ao criar carteira: " + e.getMessage()
            );

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        // Registra a identidade e financia o gás na blockchain.
        try (ServicoBlockchain blockchain =
                new ServicoBlockchain()) {

            // 0,001 ETH = 10^15 wei.
            BigInteger valorGas = new BigInteger(
                    "1000000000000000"
            );

            // Primeiro, a carteira administrativa financia
            // a carteira individual.
            blockchain.financiarGas(novo, valorGas);

            // Depois, o próprio usuário registra sua identidade.
            blockchain.registrarIdentidade(novo);

        } catch (Exception e) {

            System.err.println(
                    "Falha na integracao blockchain do cadastro: "
                    + e.getMessage()
            );

            System.err.println(
                    "Carteira criada e preservada para recuperacao: "
                    + novo.getCaminhoCarteira()
            );

            // Não apagamos a carteira automaticamente:
            // uma falha de comunicação pode ocorrer depois
            // de uma transação ter sido enviada ou confirmada.
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        // Somente agora o usuário entra nos registros locais.
        registros.put(novo.getUsuario(), novo);

        // Salva o cadastro e os dados da carteira.
        if (!salvarDados()) {

            registros.remove(novo.getUsuario());

            // A identidade já pode estar registrada na blockchain.
            // Portanto, preservamos a carteira para não perder
            // o acesso à identidade on-chain.
            System.err.println(
                    "Falha ao persistir cadastro. Carteira preservada: "
                    + novo.getCaminhoCarteira()
            );

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        System.out.println(
                "Cliente registrado: " + novo.getUsuario()
                + " | Carteira: " + novo.getEnderecoCarteira()
        );

        return "OK|" + okays.USUARIO_REGISTRADO + "|" + registro[0];
    }

    // Checa se o nome escolhido para registro não está em uso por outro usuário, para evitar duplicidade de nomes
    public synchronized static String existeUsuario(String usuario) { 
        if (!registros.containsKey(usuario)) return "OK|" + okays.NOME_DISPONIVEL;
        else return "ERRO|" + erros.USUARIO_IGUAL;
    }

    public static String usuarioMotorista(String usuario) {
        if (registros.get(usuario).getVeiculo() != null) return "OK|" + okays.USUARIO_MOTORISTA;
        return "ERRO|" + erros.USUARIO_PASSAGEIRO;
    }

    public synchronized static cliente obterClienteLocal(String usuario) {

        if (usuario == null || usuario.isBlank()) {
            return null;
        }

        return registros.get(usuario);
    }

    // Verifica a disponibilidade de uma corrida
    public synchronized static boolean corridaDisponivel(String id, String origem, String destino) {
        corrida c = corridas.get(id);

        if (c == null || !c.aceitaReservas()) {
            return false;
        }

        return c.temVagas(origem, destino);
    }   

    // Devolve uma corrida a ser consultada 
    public synchronized static corrida obterCorridaDisponivel(String id, String origem, String destino) {
        corrida c = corridas.get(id);

        if (c == null || !c.aceitaReservas()) {
            return null;
        }

        try {
            if (!c.temVagas(origem, destino)) {
                return null;
            }
        } catch (IllegalArgumentException e) {
            return null;
        }

        return c;
    }

    // Registra uma nova corrida, seja ela com ou sem paradas, e adiciona a corrida no histórico do usuário
    // corrida[0] = origem
    // corrida[1] = destino
    // corrida[2] = horario
    // corrida[3] = assentos
    // corrida[4] = preco;
    // corrida[5] = paradas
    public synchronized static String publicarCorrida(String usuario, String dados) {
        String corrida[] = dados.split("\\;");

        if (corrida.length != 6) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        if (!registros.containsKey(usuario)) {
            return "ERRO|" + erros.USUARIO_SEM_REGISTRO;
        }

        String data[] = corrida[2].split("\\&");

        if (data.length != 4) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        data horario = new data(data[0], data[1], data[2], data[3]);

        long horarioPartida;
        try {
            horarioPartida = horario.paraLocalDateTime()
                    .atZone(ZoneId.of("America/Sao_Paulo"))
                    .toEpochSecond();
        } catch (DateTimeException | NumberFormatException e) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }
        int bancos;
        int preco;

        try {
            bancos = Integer.parseInt(corrida[3]);
            preco = Integer.parseInt(corrida[4]);
        } catch (NumberFormatException e) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        // Converte a String recebida em uma lista com o percurso completo.
        List<String> paradas = Arrays.asList(corrida[5].split("\\&"));

        // Confere se o percurso corresponde à origem e ao destino informados.
        if (paradas.size() < 2
                || !paradas.get(0).equals(corrida[0])
                || !paradas.get(paradas.size() - 1).equals(corrida[1])) {
            return "ERRO|" + erros.PERCURSO_INVALIDO;
        }

        // Guarda o contador anterior para reverter caso a persistência falhe.
        int contadorAnterior = IDcounter;

        // O ID só é gerado depois que os dados foram validados.
        String ID = String.format("CAR%03d", IDcounter);
        String idGlobal = identificadorGlobal.gerar(empresa, ID);

        corrida nova = new corrida(
                ID, usuario, corrida[0], corrida[1],
                horario, bancos, preco, paradas
        );

        String motoristaGlobal = identificadorGlobal.gerar(empresa, usuario);

        nova.registrarMotoristaHistorico(motoristaGlobal);

        // Altera os dados locais.
        corridas.put(ID, nova);
        registros.get(usuario).addCorrida(
                ID,
                cliente.StatusHistorico.PUBLICADA
        );
        IDcounter++;
        
        // Persiste a alteração local.
        if (!salvarDados()) {
            reverterPublicacao(ID, usuario, contadorAnterior);
        
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
        
        // Registra na blockchain.
        try {
        
            registrarCorridaBlockchain(
                    idGlobal,
                    motoristaGlobal,
                    corrida[0],
                    corrida[1],
                    horarioPartida,
                    bancos,
                    preco
            );
        
        } catch (ServicoBlockchain.ResultadoTransacaoDesconhecidoException e) {
        
            System.err.println(
                        "Resultado da transação desconhecido. Hash: "
                        + e.getHashTransacao());
            
            nova.atualizarStatusBlockchain(
                        vaijunto.src.model.corrida.StatusBlockchain.PENDENTE,
                        e.getHashTransacao());
            
            if (!salvarDados()) {
                System.err.println(
                        "Falha ao persistir o estado pendente da corrida."
                );
            }
        
            return "ERRO|" + erros.FALHA_AO_SALVAR;

        } catch (Exception e) {
        
            System.err.println(
                    "Falha ao registrar corrida na blockchain: "
                    + e.getMessage()
            );
        
            boolean revertido = reverterPublicacao(
                    ID,
                    usuario,
                    contadorAnterior
            );
        
            if (!revertido) {
                System.err.println(
                        "ATENÇÃO: falha ao persistir o rollback da publicação."
                );
            }
        
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
        
        System.out.println("Corrida registrada: " + nova.getID());
        
        return "OK|" + okays.CORRIDA_CRIADA;
    }

    private static boolean reverterPublicacao(
            String id,
            String usuario,
            int contadorAnterior
    ) {
        corridas.remove(id);
        registros.get(usuario).removerCorrida(id);

        IDcounter = contadorAnterior;

        return salvarDados();
    }

    public static synchronized void reconciliarCorridasBlockchain() {
        
        if (empresa == null) {
            System.err.println(
                    "Não é possível reconciliar corridas: empresa não configurada."
            );
            return;
        }
        
        boolean existemPendentes = corridas.values().stream()
                .anyMatch(c -> c.getStatusBlockchain()
                        == corrida.StatusBlockchain.PENDENTE);
        
        if (!existemPendentes) {
            return;
        }        
    
        ServicoBlockchain blockchain;
    
        try {
            blockchain = criarBlockchain();
    
        } catch (Exception e) {
            System.err.println(
                    "Falha ao iniciar serviço blockchain para reconciliação: "
                    + e.getMessage()
            );
            return;
        }
    
        boolean houveAlteracao = false;
    
        try {
            for (Map.Entry<String, corrida> entrada : corridas.entrySet()) {
    
                String idLocal = entrada.getKey();
                corrida nova = entrada.getValue();
    
                // Ignora corridas antigas ou que já foram reconciliadas.
                if (nova.getStatusBlockchain()
                        != corrida.StatusBlockchain.PENDENTE) {
                    continue;
                }
    
                try {
                    // Recupera o identificador global da corrida.
                    String idGlobal =
                            identificadorGlobal.gerar(empresa, nova.getID());
    
                    // Recupera o identificador global do motorista.
                    java.util.List<String> participantes =
                            nova.getParticipantesHistoricos();
    
                    if (participantes.isEmpty()) {
                        System.err.println(
                                "Não foi possível reconciliar " + idLocal
                                + ": histórico de participantes vazio."
                        );
                        continue;
                    }
    
                    String idMotoristaGlobal = participantes.get(0);
    
                    // Consulta a corrida na blockchain.
                    var dadosBlockchain =
                            blockchain.consultarCorrida(idGlobal);
    
                    // Converte o horário local para timestamp Unix.
                    long horarioPartida = nova.getHorario()
                            .paraLocalDateTime()
                            .atZone(java.time.ZoneId.systemDefault())
                            .toEpochSecond();
    
                    // Compara os dados locais com os dados da blockchain.
                    boolean dadosCoincidem =
                            dadosBlockchain.component1().equals(idGlobal)
                            && dadosBlockchain.component2().equals(idMotoristaGlobal)
                            && dadosBlockchain.component3().equals(nova.getOrigem())
                            && dadosBlockchain.component4().equals(nova.getDestino())
                            && dadosBlockchain.component5().equals(
                                    java.math.BigInteger.valueOf(horarioPartida))
                            && dadosBlockchain.component6().equals(
                                    java.math.BigInteger.valueOf(nova.getBancos()))
                            && dadosBlockchain.component7().equals(
                                    java.math.BigInteger.valueOf(nova.getPreco()));
    
                    if (dadosCoincidem) {
    
                        nova.atualizarStatusBlockchain(
                                corrida.StatusBlockchain.CONFIRMADA,
                                nova.getHashTransacao()
                        );
    
                        System.out.println(
                                "Corrida " + idLocal
                                + " confirmada na blockchain."
                        );
    
                    } else {
    
                        nova.atualizarStatusBlockchain(
                                corrida.StatusBlockchain.INCONSISTENTE,
                                nova.getHashTransacao()
                        );
    
                        System.err.println(
                                "Inconsistência encontrada na corrida " + idLocal
                                + ": os dados locais diferem dos dados da blockchain."
                        );
                    }
    
                    houveAlteracao = true;
    
                } catch (Exception e) {
    
                    // Não sabemos se a corrida existe ou se a consulta falhou.
                    // Portanto, mantemos PENDENTE para uma nova tentativa.
                    System.err.println(
                            "Não foi possível reconciliar a corrida "
                            + idLocal + ": " + e.getMessage()
                    );
                }
            }
    
        } finally {
            try {
                blockchain.close();
    
            } catch (Exception e) {
                System.err.println(
                        "Falha ao fechar serviço blockchain: "
                        + e.getMessage()
                );
            }
        }
    
        // Persiste os novos estados encontrados.
        if (houveAlteracao && !salvarDados()) {
            System.err.println(
                    "Falha ao salvar os resultados da reconciliação."
            );
        }
    }

    static boolean compararDadosBlockchain(
            corrida local,
            String idGlobal,
            String idMotoristaGlobal,
            org.web3j.tuples.generated.Tuple10<
                    String, String, String, String,
                    java.math.BigInteger, java.math.BigInteger,
                    java.math.BigInteger, java.math.BigInteger,
                    java.math.BigInteger, java.math.BigInteger
            > blockchain
    ) {
    
        long horarioPartida = local.getHorario()
                .paraLocalDateTime()
                .atZone(java.time.ZoneId.systemDefault())
                .toEpochSecond();
    
        boolean dadosCoincidem =
                blockchain.component1().equals(idGlobal)
                && blockchain.component2().equals(idMotoristaGlobal)
                && blockchain.component3().equals(local.getOrigem())
                && blockchain.component4().equals(local.getDestino())
                && blockchain.component5().equals(
                        java.math.BigInteger.valueOf(horarioPartida))
                && blockchain.component6().equals(
                        java.math.BigInteger.valueOf(local.getBancos()))
                && blockchain.component7().equals(
                        java.math.BigInteger.valueOf(local.getPreco()));
    
        if (dadosCoincidem) {
            local.atualizarStatusBlockchain(
                    corrida.StatusBlockchain.CONFIRMADA,
                    local.getHashTransacao()
            );
        } else {
            local.atualizarStatusBlockchain(
                    corrida.StatusBlockchain.INCONSISTENTE,
                    local.getHashTransacao()
            );
        }
    
        return dadosCoincidem;
    }

    // Inicia a corrida
    public static synchronized String iniciarCorridaMotorista(
            String usuario, String idLocal, String idGlobal) {

        // Verifica se a corrida existe nesta empresa.
        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|Corrida não encontrada.";
        }

        // Confere se o identificador global corresponde à corrida local.
        String idEsperado = identificadorGlobal.gerar(empresa, idLocal);

        if (!idEsperado.equals(idGlobal)) {
            return "ERRO|Identificador da corrida inválido.";
        }

        // Verifica se o usuário é realmente o motorista.
        if (!c.getmotorista().equals(usuario)) {
            return "ERRO|Apenas o motorista pode iniciar esta corrida.";
        }

        // Só é permitido iniciar corridas ainda publicadas.
        if (c.getStatus() != corrida.StatusCorrida.PUBLICADA) {
            return "ERRO|Esta corrida não pode mais ser iniciada.";
        }

        // Altera o estado da corrida.
        if (!c.iniciarCorrida()) {
            return "ERRO|Não foi possível iniciar a corrida.";
        }

        // Persiste a alteração.
        if (!salvarDados()) {

            // Se a gravação falhar, retorna a corrida ao estado anterior.
            c.reverterInicio();

            return "ERRO|Falha ao salvar o início da corrida.";
        }

        // Registra o início na blockchain.
        if (!registrarEventoBlockchain(
                idGlobal,
                5,
                "",
                "Corrida iniciada pelo motorista")) {

            return "ERRO|Corrida iniciada localmente, mas pendente de registro na blockchain.";
        }

        return "OK|Corrida iniciada com sucesso.";
    }


    // Registra um evento de uma corrida na blockchain.
    private static boolean registrarEventoBlockchain(
            String idGlobal,
            int tipo,
            String referencia,
            String detalhes) {

        try (ServicoBlockchain blockchain = criarBlockchain()) {

            blockchain.registrarEventoDaEmpresa(
                    idGlobal,
                    BigInteger.valueOf(tipo),
                    referencia,
                    detalhes
            );

            System.out.println(
                    "Evento registrado na blockchain: "
                    + idGlobal + " | Tipo: " + tipo
            );

            return true;

        } catch (Exception e) {

            System.err.println(
                    "Falha ao registrar evento na blockchain: "
                    + e.getMessage()
            );

            return false;
        }
    }


    // Reserva local: recebe o nome de usuário e gera seu ID global.
    public synchronized static String reservarCorridaLocal(
            String usuario, String idLocal, String idGlobal, String origem, String destino) {

        String idPassageiro = identificadorGlobal.gerar(empresa, usuario);

        return reservarCorridaGlobal(idPassageiro, usuario, idLocal, idGlobal, origem, destino);
    }


    // Reserva distribuída: recebe diretamente o ID global do passageiro.
    public synchronized static String reservarCorridaGlobal(
            String idPassageiro, String usuarioLocal,
            String idLocal, String idGlobal, String origem, String destino) {

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        if (!c.aceitaReservas()) {
            return "ERRO|" + erros.CORRIDA_FINALIZADA;
        }

        String idMotorista = identificadorGlobal.gerar(
                empresa, c.getmotorista()
        );

        if (idMotorista.equals(idPassageiro)) {
            return "ERRO|" + erros.CORRIDA_MOTORISTA;
        }

        if (c.getCarona().containsKey(idPassageiro)) {
            return "ERRO|" + erros.CORRIDA_JA_RESERVADA;
        }

        if (!c.addCarona(idPassageiro, origem, destino)) {
            return "ERRO|" + erros.CORRIDA_CHEIA;
        }

        boolean atualizouHistorico =
            usuarioLocal != null && registros.containsKey(usuarioLocal);

        cliente passageiro = atualizouHistorico
                ? registros.get(usuarioLocal)
                : null;

        // Guarda o status anterior. Será null se ainda não havia registro.
        cliente.StatusHistorico statusAnterior = atualizouHistorico
                ? passageiro.getStatusCorrida(idGlobal)
                : null;

        if (atualizouHistorico) {
            passageiro.addCorrida(
                idGlobal,
                cliente.StatusHistorico.RESERVADA
            );
        }

        // Persiste a reserva e o histórico atualizado.
        if (!salvarDados()) {
            c.removeCarona(idPassageiro);

            if (atualizouHistorico) {
                if (statusAnterior == null) {
                    passageiro.removerCorrida(idGlobal);
                } else {
                    passageiro.addCorrida(idGlobal, statusAnterior);
                }
            }

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        return "OK|" + okays.CORRIDA_RESERVADA;
    }

    // Prepara uma reserva global e persiste o bloqueio das vagas.
    public synchronized static String prepararReservaGlobal(
            String idTransacao,
            String idPassageiro,
            String idLocal,
            String origem,
            String destino) {

        if (idTransacao == null || idPassageiro == null
                || idLocal == null || origem == null || destino == null) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        if (!c.aceitaReservas()) {
            return "ERRO|" + erros.CORRIDA_FINALIZADA;
        }

        String idMotorista = identificadorGlobal.gerar(
                empresa, c.getmotorista()
        );

        if (idMotorista.equals(idPassageiro)) {
            return "ERRO|" + erros.CORRIDA_MOTORISTA;
        }

        String estado = c.obterEstadoTransacao(idTransacao);

        if (estado != null) {
            if (!c.correspondeTransacao(
                    idTransacao, idPassageiro, origem, destino)) {
                return "ERRO|" + erros.FALHA_NA_RESERVA;
            }

            if (estado.equals("PREPARADA")) {
                return "OK|" + okays.RESERVA_PREPARADA;
            }

            if (estado.equals("CONFIRMADA")) {
                return "OK|" + okays.RESERVA_CONFIRMADA;
            }

            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        if (!c.prepararCarona(
                idTransacao, idPassageiro, origem, destino)) {
            return "ERRO|" + erros.CORRIDA_CHEIA;
        }

        // O bloqueio só é considerado preparado após ser salvo.
        if (!salvarDados()) {
            c.abortarCarona(idTransacao);

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        return "OK|" + okays.RESERVA_PREPARADA;
    }

    // Confirma uma reserva previamente preparada.
    public synchronized static String confirmarReservaGlobal(
            String idTransacao, String idLocal) {
    
        if (idTransacao == null || idLocal == null) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }
    
        corrida c = corridas.get(idLocal);
    
        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }
    
        String estado = c.obterEstadoTransacao(idTransacao);
    
        if ("CONFIRMADA".equals(estado)) {
            return "OK|" + okays.RESERVA_CONFIRMADA;
        }
    
        if (!"PREPARADA".equals(estado)) {
            return "ERRO|" + erros.RESERVA_NAO_PREPARADA;
        }
    
        String idPassageiro = c.obterPassageiroPendente(idTransacao);
    
        if (idPassageiro == null) {
            return "ERRO|" + erros.RESERVA_NAO_PREPARADA;
        }
    
        if (!c.confirmarCarona(idTransacao)) {
            return "ERRO|" + erros.FALHA_AO_CONFIRMAR;
        }
    
        // Registra o passageiro no histórico após o COMMIT.
        boolean participanteAdicionado =
                c.adicionarParticipanteHistorico(idPassageiro);
    
        if (!participanteAdicionado) {
            // A reserva foi confirmada, mas não conseguimos
            // atualizar o histórico. Tentamos reverter o COMMIT.
            boolean restaurou = c.reverterConfirmacao(
                    idTransacao, idPassageiro
            );
    
            if (!restaurou) {
                System.err.println(
                        "ERRO CRÍTICO: falha ao reverter COMMIT "
                        + idTransacao
                );
            }
    
            return "ERRO|" + erros.FALHA_AO_CONFIRMAR;
        }
    
        if (!salvarDados()) {
            // Recupera a pendência se a persistência falhar.
            boolean restaurou = c.reverterConfirmacao(
                    idTransacao, idPassageiro
            );
    
            if (restaurou && participanteAdicionado) {
                c.removerParticipanteHistorico(idPassageiro);
            }

    
            if (!restaurou) {
                System.err.println(
                        "ERRO CRÍTICO: falha ao reverter COMMIT "
                        + idTransacao
                );
            }
    
            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }
    
        return "OK|" + okays.RESERVA_CONFIRMADA;
    }

    // Aborta uma reserva preparada e devolve as vagas.
    public synchronized static String abortarReservaGlobal(
            String idTransacao,
            String idLocal) {

        if (idTransacao == null || idLocal == null) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        String estado = c.obterEstadoTransacao(idTransacao);

        if ("ABORTADA".equals(estado)) {
            return "OK|" + okays.RESERVA_ABORTADA;
        }

        if (!"PREPARADA".equals(estado)) {
            return "ERRO|" + erros.RESERVA_NAO_PREPARADA;
        }

        String idPassageiro = c.obterPassageiroPendente(idTransacao);
        int[] reserva = c.obterVetorPendente(idTransacao);

        if (idPassageiro == null || reserva == null) {
            return "ERRO|" + erros.RESERVA_NAO_PREPARADA;
        }

        if (!c.abortarCarona(idTransacao)) {
            return "ERRO|" + erros.FALHA_AO_ABORTAR;
        }

        if (!salvarDados()) {
            // Restaura o bloqueio caso o cancelamento não seja persistido.
            boolean restaurou = c.restaurarPendencia(
                    idTransacao, idPassageiro, reserva
            );

            if (!restaurou) {
                System.err.println(
                        "ERRO CRÍTICO: falha ao restaurar ABORT "
                        + idTransacao
                );
            }

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        return "OK|" + okays.RESERVA_ABORTADA;
    }

    // Gera um ID global para o passageiro local e reaproveita o método de cancelamento global
    public synchronized static String cancelarCorridaLocal(String usuario, String idLocal, String IdGlobal) {
        String idPassageiro = identificadorGlobal.gerar(empresa, usuario);

        return cancelarCorridaGlobal(idPassageiro, usuario, idLocal, IdGlobal);
    }

    // Cancela a reserva de um passageiro em uma corrida local, independende de onde seja o usuario
    public synchronized static String cancelarCorridaGlobal(
        String idPassageiro,
        String usuarioLocal,
        String idLocal,
        String idGlobal) {

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        if (!c.aceitaReservas()) {
            return "ERRO|" + erros.CORRIDA_FINALIZADA;
        }

        if (!identificadorGlobal.gerar(empresa, idLocal).equals(idGlobal)) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        int[] reservaOriginal = c.getCarona().get(idPassageiro);

        if (reservaOriginal == null) {
            return "ERRO|" + erros.CORRIDA_NAO_RESERVADA;
        }

        // Preserva uma cópia para eventual rollback.
        int[] reserva = reservaOriginal.clone();

        // Verifica se a reserva pertence a uma transação distribuída.
        String idTransacao =
                c.obterTransacaoConfirmada(idPassageiro);

        if ("".equals(idTransacao)) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        boolean cancelou;

        if (idTransacao != null) {
            // Reserva composta: atualiza também o estado da transação.
            cancelou = c.cancelarReservaConfirmada(
                    idTransacao, idPassageiro
            );
        } else {
            // Reserva direta: não existe transação distribuída.
            cancelou = c.removeCarona(idPassageiro);
        }

        if (!cancelou) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        boolean atualizouHistorico =
                usuarioLocal != null && registros.containsKey(usuarioLocal);

        cliente.StatusHistorico statusAnterior = null;

        if (atualizouHistorico) {
            statusAnterior = registros.get(usuarioLocal)
                .getStatusCorrida(idGlobal);

            registros.get(usuarioLocal).atualizarStatusCorrida(
                idGlobal, cliente.StatusHistorico.CANCELADA_POR_PASSAGEIRO
            );
        }

        // Persiste o cancelamento.
        if (!salvarDados()) {

            boolean restaurou;

            if (idTransacao != null) {
                // Restaura a reserva composta e seu estado CONFIRMADA.
                restaurou = c.restaurarCancelamento(
                        idTransacao, idPassageiro
                );
            } else {
                // Restaura a reserva direta.
                restaurou = c.restaurarCarona(
                        idPassageiro, reserva
                );
                c.removerParticipanteHistorico(idPassageiro);
            }

            if (atualizouHistorico && statusAnterior != null) {
                registros.get(usuarioLocal).atualizarStatusCorrida(idGlobal, statusAnterior);
            }

            if (!restaurou) {
                System.err.println(
                        "ERRO CRÍTICO: não foi possível restaurar a reserva "
                        + idPassageiro + " na corrida " + idGlobal
                );
            }

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        return "OK|" + okays.CORRIDA_CANCELADA;
    }

    // Cancela uma etapa pertencente a uma reserva composta.
    public synchronized static String cancelarReservaCompostaGlobal(
            String transacaoId,
            String idPassageiro,
            String idLocal,
            String idGlobal,
            String origem,
            String destino) {

        if (transacaoId == null || transacaoId.isBlank()
                || idPassageiro == null || idPassageiro.isBlank()
                || idLocal == null || idLocal.isBlank()
                || idGlobal == null || idGlobal.isBlank()
                || origem == null || origem.isBlank()
                || destino == null || destino.isBlank()) {

            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|" + erros.CORRIDA_NAO_ENCONTRADA;
        }

        if (!identificadorGlobal.gerar(empresa, idLocal).equals(idGlobal)) {
            return "ERRO|" + erros.ENTRADA_INVALIDA;
        }

        if (!c.aceitaReservas()) {
            return "ERRO|" + erros.CORRIDA_FINALIZADA;
        }

        // Confere se a transação realmente pertence a esta reserva.
        if (!c.correspondeTransacao(
                transacaoId, idPassageiro, origem, destino)) {

            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        String estado = c.obterEstadoTransacao(transacaoId);

        // Permite repetir a solicitação sem cancelar duas vezes.
        if ("CANCELADA".equals(estado)) {
            return "OK|" + okays.CORRIDA_CANCELADA;
        }

        if (!"CONFIRMADA".equals(estado)) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        // Preserva a reserva para eventual rollback.
        int[] reservaOriginal = c.getCarona().get(idPassageiro);

        if (reservaOriginal == null) {
            return "ERRO|" + erros.CORRIDA_NAO_RESERVADA;
        }

        boolean cancelou = c.cancelarReservaConfirmada(
                transacaoId, idPassageiro
        );

        if (!cancelou) {
            return "ERRO|" + erros.FALHA_NA_RESERVA;
        }

        // Persiste o cancelamento.
        if (!salvarDados()) {

            boolean restaurou = c.restaurarCancelamento(
                    transacaoId, idPassageiro
            );

            if (!restaurou) {
                System.err.println(
                        "ERRO CRÍTICO: não foi possível restaurar a reserva "
                        + idPassageiro + " na corrida " + idGlobal
                );
            }

            return "ERRO|" + erros.FALHA_AO_SALVAR;
        }

        return "OK|" + okays.CORRIDA_CANCELADA;
    }

    public static synchronized ResultadoCancelamento cancelarCorridaMotorista(
            String usuario, String idLocal, String idGlobal) {

        // Verifica se a corrida existe nesta empresa.
        corrida c = corridas.get(idLocal);

        if (c == null) {
            return new ResultadoCancelamento(
                "ERRO|Corrida não encontrada.",
                List.of()
            );
        }

        // Confere se o identificador global corresponde à corrida local.
        String idEsperado = identificadorGlobal.gerar(empresa, idLocal);

        if (!idEsperado.equals(idGlobal)) {
            return new ResultadoCancelamento(
                "ERRO|Identificador da corrida inválido.",
                List.of()
            );
        }

        // Verifica se o usuário é realmente o motorista.
        if (!c.getmotorista().equals(usuario)) {
            return new ResultadoCancelamento(
                "ERRO|Apenas o motorista pode cancelar esta corrida.",
                List.of()
            );
        }

        // Só é permitido cancelar corridas ainda publicadas.
        if (c.getStatus() != corrida.StatusCorrida.PUBLICADA) {
            return new ResultadoCancelamento(
                "ERRO|Esta corrida não pode mais ser cancelada.",
                List.of()
            );
        }

        // Guarda os passageiros que possuem reservas confirmadas.
        List<String> passageirosAfetados =
            new ArrayList<>(c.getCarona().keySet());

        // Cria os snapshots antes de modificar qualquer informação.
        corrida.EstadoCancelamento snapshotCorrida =
            c.criarSnapshotCancelamento();

        Map<String, cliente.StatusHistorico> snapshotHistoricos =
            capturarHistoricosLocais(
                usuario,
                idGlobal,
                passageirosAfetados
            );

        // Executa o cancelamento da corrida.
        if (!c.cancelarCorrida()) {
            return new ResultadoCancelamento(
                "ERRO|Não foi possível cancelar a corrida.",
                List.of()
            );
        }

        // Atualiza o histórico do motorista.
        cliente motoristaLocal = registros.get(usuario);

        if (motoristaLocal != null) {
            motoristaLocal.addCorrida(
                idGlobal,
                cliente.StatusHistorico.CANCELADA_POR_MOTORISTA
            );
        }

        // Atualiza os históricos dos passageiros pertencentes à empresa.
        for (cliente pessoa : registros.values()) {

            if (passageirosAfetados.contains(pessoa.getIdGlobal())) {
                pessoa.atualizarStatusCorrida(
                    idGlobal,
                    cliente.StatusHistorico.CANCELADA_POR_MOTORISTA
                );
            }
        }

        // Persiste as alterações.
        if (!salvarDados()) {

            // Se a gravação falhar, restaura o estado anterior.
            c.restaurarEstadoCancelamento(snapshotCorrida);

            restaurarHistoricosLocais(
                idGlobal,
                snapshotHistoricos
            );

            return new ResultadoCancelamento(
                "ERRO|Falha ao salvar o cancelamento.",
                List.of()
            );
        }

        // Registra o cancelamento na blockchain.
        if (!registrarEventoBlockchain(
                idGlobal,
                6,
                "",
                "Corrida cancelada pelo motorista")) {

            System.err.println(
                    "Cancelamento local realizado; registro blockchain pendente."
            );
        }

        return new ResultadoCancelamento(
            "OK|Corrida cancelada com sucesso.",
            List.copyOf(passageirosAfetados)
        );
    }

    public static synchronized String concluirCorridaMotorista(
            String usuario, String idLocal, String idGlobal) {

        corrida c = corridas.get(idLocal);

        if (c == null) {
            return "ERRO|Corrida não encontrada.";
        }

        String idEsperado = identificadorGlobal.gerar(empresa, idLocal);

        if (!idEsperado.equals(idGlobal)) {
            return "ERRO|Identificador da corrida inválido.";
        }

        if (!c.getmotorista().equals(usuario)) {
            return "ERRO|Apenas o motorista pode concluir esta corrida.";
        }

        if (c.getStatus() != corrida.StatusCorrida.EM_ANDAMENTO) {
            return "ERRO|Esta corrida não pode ser concluída.";
        }

        // Identifica os passageiros com reservas confirmadas.
        List<String> passageirosAfetados =
            new ArrayList<>(c.getCarona().keySet());

        // Guarda os históricos anteriores.
        Map<String, cliente.StatusHistorico> snapshotHistoricos =
            capturarHistoricosLocais(
                usuario,
                idGlobal,
                passageirosAfetados
            );

        // Altera o estado da corrida.
        if (!c.concluirCorrida()) {
            return "ERRO|Não foi possível concluir a corrida.";
        }

        // Atualiza o histórico do motorista.
        cliente motoristaLocal = registros.get(usuario);

        if (motoristaLocal != null) {
            motoristaLocal.addCorrida(
                idGlobal,
                cliente.StatusHistorico.CONCLUIDA
            );
        }

        // Atualiza os históricos dos passageiros locais.
        for (cliente pessoa : registros.values()) {

            if (passageirosAfetados.contains(pessoa.getIdGlobal())) {
                pessoa.atualizarStatusCorrida(
                    idGlobal,
                    cliente.StatusHistorico.CONCLUIDA
                );
            }
        }

        // Persiste as alterações.
        if (!salvarDados()) {

            c.reverterConclusao();

            restaurarHistoricosLocais(
                idGlobal,
                snapshotHistoricos
            );

            return "ERRO|Falha ao salvar a conclusão.";
        }

        // Registra a conclusão na blockchain.
        if (!registrarEventoBlockchain(
                idGlobal,
                7,
                "",
                "Corrida concluída pelo motorista")) {

            System.err.println(
                    "Conclusão local realizada; registro blockchain pendente."
            ); 
        }

        return "OK|Corrida concluída com sucesso.";
    }


    public static synchronized List<String> historicoLocal(String participanteGlobal) {
        List<String> resultado = new ArrayList<>();

        for (Map.Entry<String, corrida> entrada : corridas.entrySet()) {
            corrida c = entrada.getValue();

            if (c.getParticipantesHistoricos().contains(participanteGlobal)) {
                String registro = "DIRETA;"
                        + identificadorGlobal.gerar(empresa, entrada.getKey()) + ";"
                        + c.getOrigem() + ";"
                        + c.getDestino() + ";"
                        + c.getPreco() + ";"
                        + c.getHorario().toString() + ";"
                        + c.getmotorista() + ";"
                        + c.getTrechos().stream().mapToInt(Integer::intValue).min().orElse(0);

                resultado.add(registro);
            }
        }

        return resultado;
    }

    public static synchronized boolean atualizarHistoricoLocal(String usuario, String idGlobal,
            cliente.StatusHistorico novoStatus) {

        cliente passageiro = registros.get(usuario);

        if (passageiro == null) {
            return false;
        }

        cliente.StatusHistorico statusAnterior =
                passageiro.getStatusCorrida(idGlobal);

        passageiro.addCorrida(idGlobal, novoStatus);

        if (salvarDados()) {
            return true;
        }

        // Restaura o estado anterior do histórico.
        if (statusAnterior == null) {
            passageiro.removerCorrida(idGlobal);
        } else {
            passageiro.addCorrida(idGlobal, statusAnterior);
        }

        return false;
    }

    public static synchronized boolean registrarHistoricoComposto(
            String passageiroGlobal, List<String> idsCorridas) {

        if (passageiroGlobal == null || passageiroGlobal.isBlank()
                || idsCorridas == null || idsCorridas.isEmpty()) {
            return false;
        }

        cliente passageiro = null;

        // Localiza o passageiro pelo identificador global.
        for (cliente c : registros.values()) {
            if (c.getIdGlobal().equals(passageiroGlobal)) {
                passageiro = c;
                break;
            }
        }

        if (passageiro == null) {
            return false;
        }

        // Guarda os status anteriores das etapas envolvidas.
        Map<String, cliente.StatusHistorico> statusAnteriores =
                new HashMap<>();

        for (String id : idsCorridas) {
            statusAnteriores.put(
                id,
                passageiro.getStatusCorrida(id)
            );

            cliente.StatusHistorico statusAtual =
                    passageiro.getStatusCorrida(id);
            
            if (statusAtual == null) {
                passageiro.addCorrida(
                    id,
                    cliente.StatusHistorico.RESERVADA
                );
            }
        }

        if (salvarDados()) {
            return true;
        }

        // Restaura cada etapa ao estado anterior.
        for (String id : idsCorridas) {
            cliente.StatusHistorico anterior = statusAnteriores.get(id);

            if (anterior == null) {
                passageiro.removerCorrida(id);
            } else {
                passageiro.addCorrida(id, anterior);
            }
        }

        return false;
    }

    // Atualiza o histórico de todas as etapas de uma reserva composta.
    public synchronized static boolean removerHistoricoComposto(
            String passageiroGlobal,
            List<String> idsCorridas,
            cliente.StatusHistorico novoStatus) {

        if (passageiroGlobal == null || passageiroGlobal.isBlank()
                || idsCorridas == null || idsCorridas.isEmpty()
                || novoStatus == null) {
            return false;
        }

        cliente passageiro = null;

        for (cliente c : registros.values()) {
            if (c.getIdGlobal().equals(passageiroGlobal)) {
                passageiro = c;
                break;
            }
        }

        if (passageiro == null) {
            return false;
        }

        // Guarda os registros anteriores para possibilitar rollback.
        Map<String, cliente.StatusHistorico> statusAnteriores =
                new HashMap<>();

        for (String id : idsCorridas) {

            statusAnteriores.put(
                id,
                passageiro.getStatusCorrida(id)
            );

            passageiro.addCorrida(id, novoStatus);
        }

        if (salvarDados()) {
            return true;
        }

        // Se a persistência falhar, restaura os status anteriores.
        for (String id : idsCorridas) {

            cliente.StatusHistorico anterior = statusAnteriores.get(id);

            if (anterior == null) {
                passageiro.removerCorrida(id);
            } else {
                passageiro.addCorrida(id, anterior);
            }
        }

        return false;
    }

    private static Map<String, cliente.StatusHistorico> capturarHistoricosLocais(
            String usuarioMotorista,
            String idCorridaGlobal,
            List<String> passageirosAfetados) {

        Map<String, cliente.StatusHistorico> snapshot = new HashMap<>();

        for (cliente pessoa : registros.values()) {

            boolean ehMotorista =
                pessoa.getUsuario().equals(usuarioMotorista);

            boolean ehPassageiro =
                passageirosAfetados.contains(pessoa.getIdGlobal());

            if (ehMotorista || ehPassageiro) {
                snapshot.put(
                    pessoa.getUsuario(),
                    pessoa.getStatusCorrida(idCorridaGlobal)
                );
            }
        }

        return snapshot;
    }

    private static void restaurarHistoricosLocais(
            String idCorridaGlobal,
            Map<String, cliente.StatusHistorico> snapshot) {

        for (Map.Entry<String, cliente.StatusHistorico> entrada
                : snapshot.entrySet()) {

            cliente pessoa = registros.get(entrada.getKey());

            if (pessoa == null) {
                continue;
            }

            cliente.StatusHistorico statusAnterior = entrada.getValue();

            if (statusAnterior == null) {
                pessoa.removerCorrida(idCorridaGlobal);
            } else {
                pessoa.addCorrida(idCorridaGlobal, statusAnterior);
            }
        }
    }
}
