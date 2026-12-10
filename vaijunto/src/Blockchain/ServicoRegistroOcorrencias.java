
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

import vaijunto.src.model.cliente;

public class ServicoRegistroOcorrencias implements AutoCloseable {

    public enum Tipo {
        DENUNCIA(0),
        AUSENCIA_ALEGADA(1);

        private final BigInteger codigo;

        Tipo(int codigo) {
            this.codigo = BigInteger.valueOf(codigo);
        }
    }

    private static final String CAMINHO_CONTRATO =
            "contracts/RegistroOcorrencias.address";

    private static final BigInteger CHAIN_ID =
            BigInteger.valueOf(2026);

    private static final BigInteger LIMITE_GAS =
            BigInteger.valueOf(3_000_000);

    private Web3j web3j;
    private RegistroOcorrencias contrato;

    public ServicoRegistroOcorrencias(cliente autor)
            throws Exception {

        if (autor == null) {
            throw new IllegalArgumentException(
                    "Autor nao informado."
            );
        }

        // Conecta ao mesmo nó Besu utilizado pelo projeto.
        String rpc = System.getenv("BESU_RPC_URL");

        if (rpc == null || rpc.isBlank()) {
            throw new IllegalStateException(
                    "Variavel BESU_RPC_URL nao configurada."
            );
        }

        this.web3j = Web3j.build(new HttpService(rpc));

        try {

            // Confirma que estamos na rede correta.
            BigInteger chainId = web3j.ethChainId()
                    .send()
                    .getChainId();

            if (!CHAIN_ID.equals(chainId)) {
                throw new IllegalStateException(
                        "Rede blockchain incorreta."
                );
            }

            // Carrega o endereço do contrato implantado.
            Path arquivo = Path.of(CAMINHO_CONTRATO);

            if (!Files.exists(arquivo)) {
                throw new IllegalStateException(
                        "Endereco do contrato nao encontrado."
                );
            }

            String endereco = Files.readString(arquivo).trim();

            if (!WalletUtils.isValidAddress(endereco)) {
                throw new IllegalStateException(
                        "Endereco do contrato invalido."
                );
            }

            // Carrega a carteira individual do autor.
            Credentials credenciais =
                    GerenciadorCarteiras.carregar(autor);

            // Configura o gas e carrega o contrato.
            BigInteger precoGas = web3j.ethGasPrice()
                    .send()
                    .getGasPrice();

            StaticGasProvider provedorGas =
                    new StaticGasProvider(precoGas, LIMITE_GAS);

            this.contrato = RegistroOcorrencias.load(
                    endereco,
                    web3j,
                    credenciais,
                    provedorGas
            );

        } catch (Exception e) {
            web3j.shutdown();
            throw e;
        }
    }

    public TransactionReceipt registrar(
            Tipo tipo,
            String idCorrida,
            String idUsuarioRelacionado,
            String descricao
    ) throws Exception {

        if (tipo == null) {
            throw new IllegalArgumentException(
                    "Tipo de registro invalido."
            );
        }

        if (idCorrida == null || idCorrida.isBlank()
                || idUsuarioRelacionado == null
                || idUsuarioRelacionado.isBlank()) {

            throw new IllegalArgumentException(
                    "Identificadores invalidos."
            );
        }

        if (descricao == null || descricao.isBlank()
                || descricao.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                ).length > 500) {

            throw new IllegalArgumentException(
                    "Descricao invalida."
            );
        }

        TransactionReceipt recibo = contrato.registrar(
                tipo.codigo,
                idCorrida,
                idUsuarioRelacionado,
                descricao
        ).send();

        if (recibo == null || !recibo.isStatusOK()) {
            throw new IllegalStateException(
                    "Registro rejeitado pela blockchain."
            );
        }

        return recibo;
    }

    @Override
    public void close() {
        if (web3j != null) {
            web3j.shutdown();
        }
    }
}
