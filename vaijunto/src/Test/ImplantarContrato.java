package vaijunto.src.Test;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.gas.StaticGasProvider;

import vaijunto.src.Blockchain.conexaoblockchain;

public class ImplantarContrato {

    // Endereço RPC do nó A da blockchain.
    private static final String ENDERECO_NO = "http://localhost:8545";

    // Caminho da carteira criada anteriormente.
    private static final String CAMINHO_CARTEIRA =
            "wallets/UTC--2026-12-07T21-19-04.607019661Z--1447cdec74a1a3699741148ecfc78c229aab6cec.json";

    // Endereço público esperado da carteira.
    private static final String ENDERECO_CARTEIRA =
            "0x1447cdec74a1a3699741148ecfc78c229aab6cec";

    // Limite máximo de gas para a implantação.
    private static final BigInteger LIMITE_GAS =
            BigInteger.valueOf(3_000_000L);

    public static void main(String[] args) throws Exception {

        // A senha é recebida por variável de ambiente.
        // Assim, não precisamos escrever a senha no código.
        String senha = System.getenv("WALLET_PASSWORD");

        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "A variável WALLET_PASSWORD não foi definida."
            );
        }

        // Abre a conexão com a blockchain.
        try (conexaoblockchain conexao =
                     new conexaoblockchain(ENDERECO_NO)) {

            Web3j web3j = conexao.getWeb3j();

            System.out.println("=== IMPLANTACAO DO CONTRATO ===");

            // Confere se estamos conectados à blockchain esperada.
            String chainId = conexao.obterChainId();

            if (!chainId.equals("2026")) {
                throw new IllegalStateException(
                        "Chain ID inesperado: " + chainId
                );
            }

            System.out.println("Chain ID: " + chainId);

            // Carrega a carteira da aplicação.
            Credentials carteira = WalletUtils.loadCredentials(
                    senha,
                    CAMINHO_CARTEIRA
            );

            // Confere se a carteira carregada é a esperada.
            if (!carteira.getAddress().equalsIgnoreCase(
                    ENDERECO_CARTEIRA)) {
                throw new IllegalStateException(
                        "A carteira carregada possui endereço inesperado."
                );
            }

            System.out.println(
                    "Carteira: " + carteira.getAddress()
            );

            // Consulta o preço de gas informado pelo nó.
            BigInteger precoGas =
                    web3j.ethGasPrice().send().getGasPrice();

            System.out.println("Gas price: " + precoGas + " wei");

            // Configura o preço e o limite de gas da transação.
            StaticGasProvider gasProvider =
                    new StaticGasProvider(precoGas, LIMITE_GAS);

            System.out.println("Enviando transacao de implantacao...");

            // Implanta o contrato utilizando o wrapper Java gerado.
            EventoTeste contrato = EventoTeste.deploy(
                    web3j,
                    carteira,
                    gasProvider
            ).send();

            // Obtém o recibo da transação.
            TransactionReceipt recibo = contrato
                    .getTransactionReceipt()
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "A transacao nao retornou um recibo."
                            )
                    );

            // Verifica se a implantação foi bem-sucedida.
            if (!"0x1".equalsIgnoreCase(recibo.getStatus())) {
                throw new IllegalStateException(
                        "A implantacao do contrato falhou."
                );
            }

            // Endereço público do contrato na blockchain.
            String enderecoContrato = contrato.getContractAddress();

            System.out.println("\n=== CONTRATO IMPLANTADO ===");
            System.out.println(
                    "Endereco: " + enderecoContrato
            );
            System.out.println(
                    "Hash da transacao: " + recibo.getTransactionHash()
            );
            System.out.println(
                    "Bloco: " + recibo.getBlockNumber()
            );

            // Salva o endereço para que o restante do sistema
            // possa carregar o contrato posteriormente.
            Path arquivoEndereco =
                    Path.of("contracts/EventoTeste.address");

            Files.writeString(
                    arquivoEndereco,
                    enderecoContrato
            );

            System.out.println(
                    "Endereco salvo em: " + arquivoEndereco
            );

            System.out.println("\nImplantacao concluida!");
        }
    }
}
