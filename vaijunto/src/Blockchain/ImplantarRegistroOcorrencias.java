
package vaijunto.src.Blockchain;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthGetCode;
import org.web3j.tx.gas.StaticGasProvider;

public class ImplantarRegistroOcorrencias {

    private static final String CAMINHO_CARTEIRA =
            "wallets/UTC--2026-12-07T21-19-04.607019661Z--1447cdec74a1a3699741148ecfc78c229aab6cec.json";

    private static final String CAMINHO_CONTRATO_PRINCIPAL =
            "contracts/ContratoVAIJUNTO.v2.address";

    private static final String CAMINHO_ENDERECO =
            "contracts/RegistroOcorrencias.address";

    private static final BigInteger CHAIN_ID =
            BigInteger.valueOf(2026);

    private static final BigInteger LIMITE_GAS =
            BigInteger.valueOf(7_000_000);

    public static void main(String[] args) {

        Web3j web3j = null;

        try {
            System.out.println("=== IMPLANTACAO REGISTRO DE OCORRENCIAS ===");

            // Conecta ao nó Besu.
            String rpc = System.getenv("BESU_RPC_URL");

            if (rpc == null || rpc.isBlank()) {
                throw new IllegalStateException(
                        "Variavel BESU_RPC_URL nao configurada."
                );
            }

            web3j = Web3j.build(new HttpService(rpc));

            // Confere a rede.
            BigInteger chainId = web3j.ethChainId()
                    .send()
                    .getChainId();

            if (!CHAIN_ID.equals(chainId)) {
                throw new IllegalStateException(
                        "Chain ID incorreto: " + chainId
                );
            }

            // Verifica se o contrato já foi implantado.
            Path arquivoEndereco = Path.of(CAMINHO_ENDERECO);

            if (Files.exists(arquivoEndereco)) {

                String enderecoExistente =
                        Files.readString(arquivoEndereco).trim();

                if (possuiCodigo(web3j, enderecoExistente)) {
                    System.out.println(
                            "Contrato ja implantado: " + enderecoExistente
                    );
                    return;
                }

                throw new IllegalStateException(
                        "Existe um endereco registrado, mas nenhum codigo "
                        + "foi encontrado nele."
                );
            }

            // Carrega o endereço do contrato principal.
            Path arquivoPrincipal =
                    Path.of(CAMINHO_CONTRATO_PRINCIPAL);

            if (!Files.exists(arquivoPrincipal)) {
                throw new IllegalStateException(
                        "Endereco do contrato principal nao encontrado."
                );
            }

            String enderecoPrincipal =
                    Files.readString(arquivoPrincipal).trim();

            if (!WalletUtils.isValidAddress(enderecoPrincipal)
                    || !possuiCodigo(web3j, enderecoPrincipal)) {

                throw new IllegalStateException(
                        "Contrato principal invalido ou inexistente."
                );
            }

            // Carrega a carteira administrativa.
            String senha = System.getenv("WALLET_PASSWORD");

            if (senha == null || senha.isBlank()) {
                throw new IllegalStateException(
                        "Variavel WALLET_PASSWORD nao configurada."
                );
            }

            Credentials carteira = WalletUtils.loadCredentials(
                    senha,
                    CAMINHO_CARTEIRA
            );

            // Configura o gas.
            BigInteger precoGas = web3j.ethGasPrice()
                    .send()
                    .getGasPrice();

            StaticGasProvider provedorGas =
                    new StaticGasProvider(precoGas, LIMITE_GAS);

            // Implanta o contrato, informando o endereço principal.
            System.out.println("Implantando contrato...");

            RegistroOcorrencias contrato =
                    RegistroOcorrencias.deploy(
                            web3j,
                            carteira,
                            provedorGas,
                            enderecoPrincipal
                    ).send();

            // Verifica o recibo.
            TransactionReceipt recibo =
                    contrato.getTransactionReceipt()
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Recibo da implantacao nao encontrado."
                                    )
                            );

            if (!recibo.isStatusOK()) {
                throw new IllegalStateException(
                        "Falha na implantacao."
                );
            }

            String enderecoContrato =
                    contrato.getContractAddress();

            if (!possuiCodigo(web3j, enderecoContrato)) {
                throw new IllegalStateException(
                        "Contrato implantado sem codigo no endereco retornado."
                );
            }

            // Salva o endereço para uso pela aplicação.
            Files.writeString(
                    Path.of(CAMINHO_ENDERECO),
                    enderecoContrato
            );

            System.out.println("\n=== CONTRATO IMPLANTADO ===");
            System.out.println("Endereco: " + enderecoContrato);
            System.out.println(
                    "Transacao: " + recibo.getTransactionHash()
            );
            System.out.println(
                    "Endereco salvo em: " + CAMINHO_ENDERECO
            );

            System.out.println(
                    "\nIMPLANTACAO CONCLUIDA COM SUCESSO!"
            );

        } catch (Exception e) {
            throw new RuntimeException(
                    "Falha ao implantar RegistroOcorrencias.", e
            );

        } finally {
            if (web3j != null) {
                web3j.shutdown();
            }
        }
    }

    private static boolean possuiCodigo(
            Web3j web3j,
            String endereco
    ) throws Exception {

        if (!WalletUtils.isValidAddress(endereco)) {
            return false;
        }

        EthGetCode resposta = web3j.ethGetCode(
                endereco,
                DefaultBlockParameterName.LATEST
        ).send();

        String codigo = resposta.getCode();

        return codigo != null
                && !codigo.equals("0x")
                && !codigo.equals("0x0");
    }
}
