
package vaijunto.src.Blockchain;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.Hash;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.Transfer;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.utils.Convert;
import org.web3j.utils.Numeric;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthGetBalance;
import org.web3j.protocol.core.methods.response.EthGetCode;
import org.web3j.tuples.generated.Tuple3;
import org.web3j.tuples.generated.Tuple4;
import org.web3j.tuples.generated.Tuple6;
import org.web3j.tuples.generated.Tuple10;
import org.web3j.protocol.core.methods.response.EthGetTransactionReceipt;
import org.web3j.protocol.exceptions.TransactionException;

import vaijunto.src.model.cliente;

public class ServicoBlockchain implements AutoCloseable {
    public enum EstadoConsultaTransacao {
        CONFIRMADA,
        REJEITADA,
        PENDENTE
    }    

    private static final String CAMINHO_CARTEIRA =
            "wallets/UTC--2026-12-07T21-19-04.607019661Z--1447cdec74a1a3699741148ecfc78c229aab6cec.json";

    private static final String CAMINHO_CONTRATO =
        "contracts/ContratoVAIJUNTO.v2.address";

    private static final BigInteger CHAIN_ID =
            BigInteger.valueOf(2026);

    private static final BigInteger LIMITE_GAS =
            BigInteger.valueOf(3_000_000);

    private final Web3j web3j;
    private final Credentials carteira;
    private final ContratoVAIJUNTO contrato;
    private final StaticGasProvider provedorGas;
    private final String enderecoContrato;
    private String empresaInstancia;

    public ServicoBlockchain() throws Exception {

        // 1. Conecta ao nó Besu.
        this.web3j = Web3j.build(
                new HttpService(obterEnderecoNodo())
        );

        // 2. Confere se estamos na rede correta.
        BigInteger chainId = web3j.ethChainId()
                .send()
                .getChainId();

        if (!CHAIN_ID.equals(chainId)) {
            web3j.shutdown();
            throw new IllegalStateException(
                    "Conectado a uma rede blockchain incorreta."
            );
        }

        // 3. Carrega a senha da carteira administrativa.
        String senha = System.getenv("WALLET_PASSWORD");

        if (senha == null || senha.isBlank()) {
            web3j.shutdown();
            throw new IllegalStateException(
                    "Variavel WALLET_PASSWORD nao configurada."
            );
        }

        // 4. Carrega a carteira administrativa.
        this.carteira = WalletUtils.loadCredentials(
                senha,
                CAMINHO_CARTEIRA
        );

        // 5. Lê o endereço do contrato.
        Path arquivoContrato = Path.of(CAMINHO_CONTRATO);

        if (!Files.exists(arquivoContrato)) {
            throw new IllegalStateException(
                    "Arquivo de endereco do contrato nao encontrado."
            );
        }

        this.enderecoContrato = Files.readString(
                arquivoContrato
        ).trim();

        if (!WalletUtils.isValidAddress(enderecoContrato)) {
            throw new IllegalStateException(
                    "Endereco do contrato invalido."
            );
        }

        // 6. Verifica se existe código no endereço.
        EthGetCode resposta = web3j.ethGetCode(
                enderecoContrato,
                DefaultBlockParameterName.LATEST
        ).send();

        String codigo = resposta.getCode();

        if (codigo == null || codigo.equals("0x")
                || codigo.equals("0x0")) {
            throw new IllegalStateException(
                    "Nenhum contrato encontrado nesse endereco."
            );
        }

        // 7. Configura o preço e o limite de gas.
        BigInteger precoGas = web3j.ethGasPrice()
                .send()
                .getGasPrice();

        this.provedorGas = new StaticGasProvider(
                precoGas,
                LIMITE_GAS
        );

        // 8. Carrega o contrato usando a carteira administrativa.
        this.contrato = ContratoVAIJUNTO.load(
                enderecoContrato,
                web3j,
                carteira,
                provedorGas
        );
    }

    private static String obterEnderecoNodo() {

        String endereco = System.getenv("BESU_RPC_URL");

        if (endereco == null || endereco.isBlank()) {
                throw new IllegalStateException(
                        "Variável BESU_RPC_URL não configurada."
                );
        }

        return endereco;
    }

    public void configurarEmpresa(String empresa) throws Exception {

        if (!"EMP_A".equals(empresa)
                && !"EMP_B".equals(empresa)
                && !"EMP_C".equals(empresa)) {

                throw new IllegalArgumentException(
                        "Empresa não pertence ao consórcio."
                );
        }

        // Verifica se a carteira institucional existe e pode ser carregada.
        Credentials credenciais =
                GerenciadorCarteirasEmpresas.carregar(empresa);

        boolean autorizada = contrato.registradoresAutorizados(credenciais.getAddress()).send();
        
        if (!autorizada) {
            throw new SecurityException(
                    "A carteira da empresa não está autorizada na blockchain."
            );
        }

        String empresaRegistrada = contrato.empresaPorRegistrador(
                credenciais.getAddress()
        ).send();
        
        if (!empresa.equals(empresaRegistrada)) {
            throw new SecurityException(
                    "A carteira está vinculada a outra empresa."
            );
        }

        if (credenciais.getAddress() == null
                || credenciais.getAddress().isBlank()) {

                throw new IllegalStateException(
                        "Carteira institucional inválida."
                );
        }

        this.empresaInstancia = empresa;
    }

    private ContratoVAIJUNTO contratoDaEmpresa() throws Exception {

        if (empresaInstancia == null) {
                throw new IllegalStateException(
                        "Empresa da instância blockchain não configurada."
                );
        }

        Credentials credenciais =
                GerenciadorCarteirasEmpresas.carregar(
                        empresaInstancia
                );

        return ContratoVAIJUNTO.load(
                enderecoContrato,
                web3j,
                credenciais,
                provedorGas
        );
    }

    public TransactionReceipt autorizarEmpresa(String empresa) throws Exception {

        String endereco =
                GerenciadorCarteirasEmpresas
                        .obterEndereco(empresa);

        TransactionReceipt recibo =
                contrato.autorizarRegistrador(endereco, empresa)
                        .send();

        verificarTransacao(recibo);

        return recibo;
    }

    public TransactionReceipt revogarEmpresa(String empresa) throws Exception {

        String endereco =
                GerenciadorCarteirasEmpresas
                        .obterEndereco(empresa);

        TransactionReceipt recibo =
                contrato.revogarRegistrador(endereco)
                        .send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // CARTEIRAS E IDENTIDADES
    // =====================================================

    /**
     * Carrega uma instância do contrato assinada pela carteira
     * individual do usuário.
     */
    private ContratoVAIJUNTO contratoDoUsuario(
            cliente usuario
    ) throws Exception {

        if (usuario == null
                || usuario.getEnderecoCarteira() == null
                || usuario.getEnderecoCarteira().isBlank()) {

            throw new IllegalArgumentException(
                    "Usuario sem carteira cadastrada."
            );
        }

        Credentials credenciais =
                GerenciadorCarteiras.carregar(usuario);
        
        if (!credenciais.getAddress().equalsIgnoreCase(
                usuario.getEnderecoCarteira()
        )) {
            throw new SecurityException(
                    "A carteira carregada não corresponde ao usuário."
            );
        }

        return ContratoVAIJUNTO.load(
                enderecoContrato,
                web3j,
                credenciais,
                provedorGas
        );
    }

    /**
     * Converte uma identificação textual em bytes32
     * utilizando Keccak-256.
     */
    private static byte[] gerarHash32(String valor) {

        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    "Identificador invalido."
            );
        }

        return Hash.sha3(
                valor.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Verifica se um bytes32 retornado pela blockchain
     * contém somente zeros.
     */
    private static boolean hashVazio(byte[] valor) {

        if (valor == null) {
            return true;
        }

        for (byte b : valor) {
            if (b != 0) {
                return false;
            }
        }

        return true;
    }

    /**
     * Registra a identidade do usuário na blockchain.
     *
     * A transação é assinada pela própria carteira do usuário.
     *
     * Retorna null caso a identidade já esteja registrada
     * corretamente.
     */
    public TransactionReceipt registrarIdentidade(
            cliente usuario
    ) throws Exception {

        if (usuario == null
                || usuario.getIdIdentidade() == null
                || usuario.getIdIdentidade().isBlank()) {

            throw new IllegalArgumentException(
                    "Identidade do usuario invalida."
            );
        }

        byte[] identidade = gerarHash32(
                usuario.getIdIdentidade()
        );

        // Verifica se a carteira já possui identidade.
        byte[] identidadeAtual =
                contrato.identidadePorEndereco(
                        usuario.getEnderecoCarteira()
                ).send();

        if (!hashVazio(identidadeAtual)) {

            if (Arrays.equals(identidadeAtual, identidade)) {
                return null;
            }

            throw new IllegalStateException(
                    "Esta carteira ja esta vinculada a outra identidade."
            );
        }

        // Registra usando a carteira individual.
        ContratoVAIJUNTO contratoUsuario =
                contratoDoUsuario(usuario);

        TransactionReceipt recibo =
                contratoUsuario.registrarIdentidade(
                        identidade
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    public String consultarAdministrador() throws Exception {
        return contrato.administrador().send();
    }

    public boolean carteiraAtualEhAdministradora() throws Exception {
        String administrador = consultarAdministrador();

        return carteira.getAddress().equalsIgnoreCase(administrador);
    }

    public String consultarIdentidade(String endereco)
        throws Exception {

        byte[] identidade = contrato
                .identidadePorEndereco(endereco) 
                .send();

        return Numeric.toHexString(identidade);
    }

    public void registrarUsuarioGlobal(
            String idGlobal,
            String enderecoCarteira
    ) throws Exception {
    
        if (idGlobal == null || idGlobal.isBlank()) {
            throw new IllegalArgumentException(
                    "O identificador global não pode ser vazio."
            );
        }
    
        if (enderecoCarteira == null
                || !WalletUtils.isValidAddress(enderecoCarteira)) {
            throw new IllegalArgumentException(
                    "Endereço de carteira inválido."
            );
        }
    
        ContratoVAIJUNTO contratoEmpresa = contratoDaEmpresa();
    
        TransactionReceipt recibo =
                contratoEmpresa.registrarUsuarioGlobal(
                        idGlobal,
                        enderecoCarteira
                ).send();
    
        verificarTransacao(recibo);
    }

    public String consultarEnderecoPorIdGlobal(
            String idGlobal
    ) throws Exception {
    
        if (idGlobal == null || idGlobal.isBlank()) {
            throw new IllegalArgumentException(
                    "O identificador global não pode ser vazio."
            );
        }
    
        return contrato.consultarEnderecoPorIdGlobal(
                idGlobal
        ).send();
    }

    // =====================================================
    // EMISSÃO E CONSULTA DE CRÉDITOS
    // =====================================================

    /**
     * Emite créditos para um usuário. 
     * Somente a carteira administrativa pode executar
     * esta operação.
     */
    public TransactionReceipt emitirCreditos(
            cliente destinatario,
            BigInteger valor
    ) throws Exception {

        validarValor(valor);

        if (destinatario == null
                || destinatario.getEnderecoCarteira() == null) {

            throw new IllegalArgumentException(
                    "Destinatario sem carteira."
            );
        }

        TransactionReceipt recibo =
                contrato.emitirCreditos(
                        destinatario.getEnderecoCarteira(),
                        valor
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    public BigInteger consultarSaldoNativo(String endereco) throws Exception {
        EthGetBalance resposta = web3j
                .ethGetBalance(endereco, DefaultBlockParameterName.LATEST)
                .send();

        return resposta.getBalance();
    }

    /**
     * Consulta os saldos de uma carteira.
     *
     * Retorno:
     * componente 1 = saldo disponível
     * componente 2 = saldo comprometido
     * componente 3 = saldo total
     */
    public Tuple3<BigInteger, BigInteger, BigInteger> consultarSaldo(
            cliente usuario
    ) throws Exception {

        if (usuario == null
                || usuario.getEnderecoCarteira() == null) {

            throw new IllegalArgumentException(
                    "Usuario sem carteira."
            );
        }

        return contrato.consultarSaldo(
                usuario.getEnderecoCarteira()
        ).send();
    }

    public String consultarCarteiraMotoristaDaCorrida(
            String idGlobal
    ) throws Exception {
    
        if (idGlobal == null || idGlobal.isBlank()) {
            throw new IllegalArgumentException(
                    "Identificador global da corrida inválido."
            );
        }
    
        String enderecoMotorista = contrato
                .motoristaPorCorrida(gerarHash32(idGlobal))
                .send();
    
        if (enderecoMotorista == null
                || enderecoMotorista.isBlank()
                || enderecoMotorista.equalsIgnoreCase(
                        "0x0000000000000000000000000000000000000000"
                )) {
    
            throw new IllegalStateException(
                    "Nenhum motorista registrado para essa corrida."
            );
        }
    
        return enderecoMotorista;
    }

    /**
     * Consulta a quantidade de moeda nativa disponível
     * para pagar taxas de gas.
     */
    public BigInteger consultarGasNativo(
            cliente usuario
    ) throws Exception {

        if (usuario == null
                || usuario.getEnderecoCarteira() == null) {

            throw new IllegalArgumentException(
                    "Usuario sem carteira."
            );
        }

        return web3j.ethGetBalance(
                usuario.getEnderecoCarteira(),
                DefaultBlockParameterName.LATEST
        ).send().getBalance();
    }

    // =====================================================
    // TRANSFERÊNCIA DE CRÉDITOS
    // =====================================================

    /**
     * Transfere créditos entre dois usuários.
     *
     * A operação é assinada pelo remetente.
     */
    public TransactionReceipt transferirCreditos(
            cliente remetente,
            cliente destinatario,
            BigInteger valor
    ) throws Exception {

        validarValor(valor);

        if (destinatario == null
                || destinatario.getEnderecoCarteira() == null) {

            throw new IllegalArgumentException(
                    "Destinatario sem carteira."
            );
        }

        ContratoVAIJUNTO contratoRemetente =
                contratoDoUsuario(remetente);

        TransactionReceipt recibo =
                contratoRemetente.transferirCreditos(
                        destinatario.getEnderecoCarteira(),
                        valor
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // RESERVA FINANCEIRA DE ITINERÁRIO
    // =====================================================

    /**
     * Reserva os créditos de todos os trechos de um itinerário.
     * Cada motorista recebe o valor correspondente ao seu trecho.
     * A operação inteira é executada em uma única transação.
     */
    public TransactionReceipt reservarItinerario(
            cliente passageiro,
            String idReserva,
            List<String> idsCorridas,
            List<String> enderecosMotoristas,
            List<BigInteger> valores
    ) throws Exception {
    
        if (passageiro == null
                || idReserva == null || idReserva.isBlank()
                || idsCorridas == null
                || enderecosMotoristas == null
                || valores == null
                || idsCorridas.isEmpty()
                || idsCorridas.size() != enderecosMotoristas.size()
                || idsCorridas.size() != valores.size()) {
    
            throw new IllegalArgumentException(
                    "Dados dos trechos do itinerario invalidos."
            );
        }
    
        List<byte[]> idsHash = new ArrayList<>();
    
        for (int i = 0; i < idsCorridas.size(); i++) {
    
            String idCorrida = idsCorridas.get(i);
            String enderecoMotorista = enderecosMotoristas.get(i);
    
            if (idCorrida == null || idCorrida.isBlank()) {
                throw new IllegalArgumentException(
                        "Identificador de corrida invalido."
                );
            }
    
            if (enderecoMotorista == null
                    || !WalletUtils.isValidAddress(enderecoMotorista)) {
    
                throw new IllegalArgumentException(
                        "Endereco de carteira do motorista invalido."
                );
            }
    
            validarValor(valores.get(i));
            idsHash.add(gerarHash32(idCorrida));
        }
    
        byte[] reservaHash = gerarHash32(idReserva);
    
        // Carregar a carteira antes de iniciar o envio.
        ContratoVAIJUNTO contratoPassageiro =
                contratoDoUsuario(passageiro);
    
        TransactionReceipt recibo;
    
        try {
    
            recibo = contratoPassageiro.reservarItinerario(
                    reservaHash,
                    idsHash,
                    enderecosMotoristas,
                    valores
            ).send();
    
        } catch (TransactionException e) {
    
            Optional<TransactionReceipt> reciboExcecao =
                    e.getTransactionReceipt();
    
            if (reciboExcecao.isPresent()) {
                verificarTransacao(reciboExcecao.get());
                return reciboExcecao.get();
            }
    
            Optional<String> hash = e.getTransactionHash();
    
            if (hash.isPresent()) {
    
                try {
    
                    Optional<TransactionReceipt> reciboRede =
                            consultarReciboTransacao(hash.get());
    
                    if (reciboRede.isPresent()) {
                        verificarTransacao(reciboRede.get());
                        return reciboRede.get();
                    }
    
                } catch (IOException erroConsulta) {
    
                    throw new ResultadoTransacaoDesconhecidoException(
                            "Não foi possível consultar o recibo da reserva.",
                            hash.get(),
                            erroConsulta
                    );
                }
            }
    
            throw new ResultadoTransacaoDesconhecidoException(
                    "Não foi possível confirmar o resultado da reserva.",
                    hash.orElse(null),
                    e
            );
    
        } catch (Exception e) {
    
            // Qualquer falha inesperada durante o envio
            // será tratada conservadoramente como resultado desconhecido.
            throw new ResultadoTransacaoDesconhecidoException(
                    "Falha inesperada durante o envio da reserva financeira.",
                    null,
                    e
            );
        }
    
        if (recibo == null) {
            throw new ResultadoTransacaoDesconhecidoException(
                    "A blockchain não retornou um recibo.",
                    null,
                    null
            );
        }
    
        // A verificação fica fora do try do envio.
        // Assim, uma falha comprovada pelo recibo não vira resultado desconhecido.
        verificarTransacao(recibo);
    
        return recibo;
    }

    // =====================================================
    // CONCLUSÃO E PAGAMENTO DE TRECHO
    // =====================================================

    /**
     * O motorista conclui seu trecho e recebe o valor
     * correspondente diretamente na carteira.
     */
    public TransactionReceipt concluirTrecho(
            cliente motorista,
            String idReserva,
            BigInteger indice
    ) throws Exception {

        if (indice == null || indice.signum() < 0) {
            throw new IllegalArgumentException(
                    "Indice de trecho invalido."
            );
        }

        ContratoVAIJUNTO contratoMotorista =
                contratoDoUsuario(motorista);

        TransactionReceipt recibo =
                contratoMotorista.concluirTrecho(
                        gerarHash32(idReserva),
                        indice
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // CANCELAMENTO DE TRECHOS E RESERVAS
    // =====================================================


    /**
     * Cancela uma reserva inteira.
     */
    public TransactionReceipt cancelarReserva(
            cliente passageiro,
            String idReserva
    ) throws Exception {

        ContratoVAIJUNTO contratoPassageiro =
                contratoDoUsuario(passageiro);

        TransactionReceipt recibo =
                contratoPassageiro.cancelarReserva(
                        gerarHash32(idReserva)
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // CONSULTA DE RESERVAS FINANCEIRAS
    // =====================================================

    /**
     * Consulta os dados financeiros de uma reserva.
     *
     * Retorno:
     * componente 1 = endereço do passageiro
     * componente 2 = valor original da reserva
     * componente 3 = quantidade de trechos
     * componente 4 = existência da reserva
     */
    public Tuple4<String, BigInteger, BigInteger, Boolean>
            consultarReservaFinanceira(
                    String idReserva
            ) throws Exception {

        return contrato.consultarReservaFinanceira(
                gerarHash32(idReserva)
        ).send();
    }

    /**
     * Consulta um trecho financeiro específico.
     *
     * Retorno:
     * componente 1 = identificador da corrida
     * componente 2 = endereço do motorista
     * componente 3 = valor do trecho
     * componente 4 = estado financeiro
     */
    public Tuple4<byte[], String, BigInteger, BigInteger>
            consultarTrechoFinanceiro(
                    String idReserva,
                    BigInteger indice
            ) throws Exception {

        return contrato.consultarTrechoFinanceiro(
                gerarHash32(idReserva),
                indice
        ).send();
    }



    // =====================================================
    // REGISTRAR CORRIDA
    // =====================================================

    public TransactionReceipt registrarCorrida(
            String idGlobal,
            String idMotorista,
            String origem,
            String destino,
            BigInteger horarioPartida,
            BigInteger quantidadeAssentos,
            BigInteger preco
    ) throws Exception {

        TransactionReceipt recibo =
                contrato.registrarCorrida(
                        idGlobal,
                        idMotorista,
                        origem,
                        destino,
                        horarioPartida,
                        quantidadeAssentos,
                        preco
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    public TransactionReceipt registrarCorridaDaEmpresa(
            String idGlobal,
            String idMotorista,
            String origem,
            String destino,
            BigInteger horarioPartida,
            BigInteger quantidadeAssentos,
            BigInteger preco
    ) throws Exception {
    
        if (empresaInstancia == null) {
            throw new IllegalStateException(
                    "Empresa não configurada."
            );
        }
    
        if (!empresaInstancia.equals(
                vaijunto.src.model.identificadorGlobal
                        .obterEmpresa(idGlobal)
        )) {
            throw new SecurityException(
                    "A corrida não pertence à empresa desta instância."
            );
        }
    
        ContratoVAIJUNTO contratoEmpresa = contratoDaEmpresa();
    
        try {
            TransactionReceipt recibo =
                    contratoEmpresa.registrarCorrida(
                            idGlobal,
                            idMotorista,
                            origem,
                            destino,
                            horarioPartida,
                            quantidadeAssentos,
                            preco
                    ).send();
    
            if (recibo == null) {
                throw new ResultadoTransacaoDesconhecidoException(
                        "Nenhum recibo foi retornado.",
                        null,
                        null
                );
            }
    
            verificarTransacao(recibo);
    
            return recibo;
    
        } catch (TransactionException e) {
    
            Optional<TransactionReceipt> recibo =
                    e.getTransactionReceipt();
    
            if (recibo.isPresent()) {
                verificarTransacao(recibo.get());
                return recibo.get();
            }
    
            Optional<String> hash = e.getTransactionHash();
    
            if (hash.isPresent()) {
                try {
                    Optional<TransactionReceipt> reciboRede =
                            consultarReciboTransacao(hash.get());
    
                    if (reciboRede.isPresent()) {
                        verificarTransacao(reciboRede.get());
                        return reciboRede.get();
                    }
    
                } catch (IOException erroConsulta) {
                    throw new ResultadoTransacaoDesconhecidoException(
                            "Não foi possível consultar o recibo da transação.",
                            hash.get(),
                            erroConsulta
                    );
                }
            }
    
            throw new ResultadoTransacaoDesconhecidoException(
                    "Não foi possível confirmar o resultado da transação.",
                    hash.orElse(null),
                    e
            );
    
        } catch (IOException e) {
    
            throw new ResultadoTransacaoDesconhecidoException(
                    "Falha de comunicação durante o registro da corrida.",
                    null,
                    e
            );
        }
    }
    

    // =====================================================
    // REGISTRAR EVENTO DA CORRIDA
    // =====================================================

    public TransactionReceipt registrarEventoCorrida(
            String idGlobal,
            BigInteger tipo,
            String referencia,
            String detalhes
    ) throws Exception {

        TransactionReceipt recibo =
                contrato.registrarEventoCorrida(
                        idGlobal,
                        tipo,
                        referencia,
                        detalhes
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    public TransactionReceipt registrarEventoDaEmpresa(
                String idGlobal,
                BigInteger tipo,
                String referencia,
                String detalhes
        ) throws Exception {

        if (empresaInstancia == null) {
                throw new IllegalStateException(
                        "Empresa não configurada."
                );
        }

        if (!empresaInstancia.equals(
                vaijunto.src.model.identificadorGlobal
                        .obterEmpresa(idGlobal)
        )) {
                throw new SecurityException(
                        "A corrida não pertence à empresa desta instância."
                );
        }

        ContratoVAIJUNTO contratoEmpresa =
                contratoDaEmpresa();

        TransactionReceipt recibo =
                contratoEmpresa.registrarEventoCorrida(
                        idGlobal,
                        tipo,
                        referencia,
                        detalhes
                ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // VALIDAR VALORES
    // =====================================================

    private void validarValor(BigInteger valor) {

        if (valor == null || valor.signum() <= 0) {
            throw new IllegalArgumentException(
                    "O valor deve ser maior que zero."
            );
        }
    }

    // =====================================================
    // VERIFICAR RESULTADO DA TRANSACAO
    // =====================================================

    private void verificarTransacao(
            TransactionReceipt recibo
    ) {

        if (recibo == null || !recibo.isStatusOK()) {
            throw new IllegalStateException(
                    "A transacao blockchain foi rejeitada."
                    + (recibo == null
                    ? ""
                    : " Hash: " + recibo.getTransactionHash())
            );
        }
    }

    public static class ResultadoTransacaoDesconhecidoException
            extends Exception {
    
        private final String hashTransacao;
    
        public ResultadoTransacaoDesconhecidoException(
                String mensagem,
                String hashTransacao,
                Throwable causa
        ) {
            super(mensagem, causa);
            this.hashTransacao = hashTransacao;
        }
    
        public String getHashTransacao() {
            return hashTransacao;
        }
    }

    // =====================================================
    // CONSULTAS ANTIGAS DE CORRIDAS
    // =====================================================

    public BigInteger consultarTotalCorridas()
            throws Exception {

        return contrato.totalCorridas().send();
    }

    public boolean verificarCorrida(String idGlobal)
            throws Exception {

        return contrato.verificarCorrida(idGlobal).send();
    }

    /**
     * 0 = PUBLICADA
     * 1 = EM_ANDAMENTO
     * 2 = CONCLUIDA
     * 3 = CANCELADA
     */
    public BigInteger consultarEstadoCorrida(String idGlobal)
            throws Exception {

        return contrato.consultarEstadoCorrida(
                idGlobal
        ).send();
    }

    public BigInteger consultarQuantidadeEventos(
            String idGlobal
    ) throws Exception {

        return contrato.consultarQuantidadeEventos(
                idGlobal
        ).send();
    }

    public Tuple10<String, String, String, String,
            BigInteger, BigInteger, BigInteger, BigInteger,
            BigInteger, BigInteger> consultarCorrida(
                    String idGlobal
            ) throws Exception {

        return contrato.consultarCorrida(
                idGlobal
        ).send();
    }

    public Tuple6<BigInteger, BigInteger, String, BigInteger,
            String, String> consultarEventoCorrida(
                    String idGlobal,
                    BigInteger indice
            ) throws Exception {

        return contrato.consultarEventoCorrida(
                idGlobal,
                indice
        ).send();
    }

    private Optional<TransactionReceipt> consultarReciboTransacao(
            String hash
    ) throws IOException {
    
        EthGetTransactionReceipt resposta =
                web3j.ethGetTransactionReceipt(hash).send();
    
        return resposta.getTransactionReceipt();
    }

    public EstadoConsultaTransacao consultarEstadoTransacao(
            String hash
    ) throws IOException {
    
        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException(
                    "Hash da transacao invalido."
            );
        }
    
        Optional<TransactionReceipt> recibo =
                consultarReciboTransacao(hash);
    
        // Ainda não existe recibo disponível.
        if (recibo.isEmpty()) {
            return EstadoConsultaTransacao.PENDENTE;
        }
    
        // A transação foi incluída, mas sua execução falhou.
        if (!recibo.get().isStatusOK()) {
            return EstadoConsultaTransacao.REJEITADA;
        }
    
        // A transação foi executada com sucesso.
        return EstadoConsultaTransacao.CONFIRMADA;
    }
    
    

    // FINANCIAR GAS DE UMA CARTEIRA INDIVIDUAL
    /*Envia moeda nativa da carteira administrativa para a carteira de um usuário pagar as taxas de gas.
    * O valor recebido deve estar em wei.
    */
    public TransactionReceipt financiarGas(
            cliente usuario,
            BigInteger valorWei
    ) throws Exception {

        validarValor(valorWei);

        if (usuario == null
                || usuario.getEnderecoCarteira() == null) {

            throw new IllegalArgumentException(
                    "Usuario sem carteira."
            );
        }

        TransactionReceipt recibo = Transfer.sendFunds(
                web3j,
                carteira, 
                usuario.getEnderecoCarteira(),
                new BigDecimal(valorWei),
                Convert.Unit.WEI
        ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    public TransactionReceipt financiarGasEmpresa(
                String empresa, BigInteger valorWei) throws Exception {

        validarValor(valorWei);

        String endereco =
                GerenciadorCarteirasEmpresas
                        .obterEndereco(empresa);

        TransactionReceipt recibo = Transfer.sendFunds(
                web3j,
                carteira,
                endereco,
                new BigDecimal(valorWei),
                Convert.Unit.WEI
        ).send();

        verificarTransacao(recibo);

        return recibo;
    }

    // =====================================================
    // ENCERRAR CONEXAO
    // =====================================================

    @Override
    public void close() {
        web3j.shutdown(); 
    }
}
