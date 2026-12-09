
package vaijunto.src.Blockchain;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService; 
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthGetCode;

public class ImplantarContratoVAIJUNTO {

    private static final String CAMINHO_CARTEIRA =
            "wallets/UTC--2026-12-07T21-19-04.607019661Z--1447cdec74a1a3699741148ecfc78c229aab6cec.json";

    private static final String CAMINHO_ENDERECO =
        "contracts/ContratoVAIJUNTO.v2.address";

    private static final BigInteger CHAIN_ID =
            BigInteger.valueOf(2026);

    private static final BigInteger LIMITE_GAS =
            BigInteger.valueOf(3_000_000);

    public static void main(String[] args) {

        Web3j web3j = null;

        try {
            System.out.println("=== IMPLANTACAO CONTRATO VAIJUNTO ===");

            // 1. Conecta ao nó Besu.
            web3j = Web3j.build(
                new HttpService(obterEnderecoNodo()));

            // 2. Verifica a rede.
            BigInteger chainId = web3j.ethChainId()
                    .send()
                    .getChainId();

            if (!CHAIN_ID.equals(chainId)) {
                throw new IllegalStateException(
                        "Chain ID incorreto: " + chainId
                );
            }

            System.out.println("Conectado à rede Besu: " + chainId);

            // Verifica se já existe um endereço registrado.
            Path arquivoEndereco = Path.of(CAMINHO_ENDERECO);

            if (Files.exists(arquivoEndereco)) {

                String enderecoExistente =
                        Files.readString(arquivoEndereco).trim();

                if (enderecoExistente.isBlank()) {
                    throw new IllegalStateException(
                            "O arquivo de endereco existe, mas esta vazio."
                    );
                }

                EthGetCode resposta = web3j.ethGetCode(
                        enderecoExistente,
                        DefaultBlockParameterName.LATEST
                ).send();

                String codigo = resposta.getCode();

                if (codigo != null && !codigo.equals("0x")
                        && !codigo.equals("0x0")) {

                    System.out.println(
                            "Contrato ja registrado e presente na blockchain."
                    );
                    System.out.println(
                            "Endereco: " + enderecoExistente
                    );

                    return;
                }

                throw new IllegalStateException(
                        "Existe um endereco registrado, mas nenhum codigo "
                        + "foi encontrado nele. Verifique antes de continuar."
                );
            }

            // 3. Obtém a senha da carteira pelo ambiente.
            String senha = System.getenv("WALLET_PASSWORD");

            if (senha == null || senha.isBlank()) {
                throw new IllegalStateException(
                        "Variavel WALLET_PASSWORD nao configurada."
                );
            }

            // 4. Carrega a carteira da aplicação.
            Credentials carteira = WalletUtils.loadCredentials(
                    senha,
                    CAMINHO_CARTEIRA
            );

            System.out.println(
                    "Carteira: " + carteira.getAddress()
            );

            // 5. Consulta o saldo da carteira administrativa.
            BigInteger saldo = web3j.ethGetBalance(
                    carteira.getAddress(),
                    DefaultBlockParameterName.LATEST
            ).send().getBalance();
            
            System.out.println(
                    "Saldo da carteira: "
                    + saldo
                    + " wei"
            );

            // 6. Consulta o preço de gas atual.
            BigInteger precoGas = web3j.ethGasPrice()
                    .send()
                    .getGasPrice();

            StaticGasProvider provedorGas =
                    new StaticGasProvider(
                            precoGas,
                            LIMITE_GAS
                    );

            // 7. Implanta o contrato.
            System.out.println("Implantando contrato...");

            ContratoVAIJUNTO contrato =
                    ContratoVAIJUNTO.deploy(
                            web3j,
                            carteira,
                            provedorGas
                    ).send();

            // 8. Recupera o recibo da transação.
            TransactionReceipt recibo =
                    contrato.getTransactionReceipt()
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Recibo da implantacao nao encontrado."
                                    )
                            );

            if (!recibo.isStatusOK()) {
                throw new IllegalStateException(
                        "A implantacao do contrato falhou."
                );
            }

            // 9. Recupera o endereço do contrato.
            String enderecoContrato =
                    contrato.getContractAddress();
            
            // Confirma se o contrato realmente existe na blockchain.
            EthGetCode resposta = web3j.ethGetCode(
                    enderecoContrato,
                    DefaultBlockParameterName.LATEST
            ).send();

            String codigo = resposta.getCode();

            if (codigo == null || codigo.equals("0x")
                    || codigo.equals("0x0")) {

                throw new IllegalStateException(
                        "O contrato foi implantado, mas nenhum codigo "
                        + "foi encontrado no endereco retornado."
                );
            }

            // 10. Salva o endereço para uso pela aplicação.
            Files.writeString(
                    Path.of(CAMINHO_ENDERECO),
                    enderecoContrato
            );

            System.out.println("\n=== CONTRATO IMPLANTADO ===");
            System.out.println(
                    "Endereco: " + enderecoContrato
            );
            System.out.println(
                    "Transacao: " + recibo.getTransactionHash()
            );
            System.out.println(
                    "Bloco: " + recibo.getBlockNumber()
            );
            System.out.println(
                    "Endereco salvo em: " + CAMINHO_ENDERECO
            );

            System.out.println(
                    "\nIMPLANTACAO CONCLUIDA COM SUCESSO!"
            );

        } catch (Exception e) {

            System.err.println(
                    "\nERRO NA IMPLANTACAO DO CONTRATO:"
            );

            throw new RuntimeException(
            "Falha ao implantar o contrato VAIJUNTO.", e);

        } finally {

            if (web3j != null) {
                web3j.shutdown();
            }
        }
    }

    private static String obterEnderecoNodo() {
        String endereco = System.getenv("BESU_RPC_URL");

        if (endereco == null || endereco.isBlank()) {
                throw new IllegalStateException(
                        "Variavel BESU_RPC_URL nao configurada."
                );
        }

        return endereco;
    }
}
