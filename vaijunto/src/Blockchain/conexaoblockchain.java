package vaijunto.src.Blockchain;

import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.core.methods.response.Web3ClientVersion;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthBlockNumber;

import java.io.IOException;

public class conexaoblockchain implements AutoCloseable {

    private final Web3j web3j;

    public conexaoblockchain(String endereco) {

        if (endereco == null || endereco.isBlank()) {
            throw new IllegalArgumentException(
                "O endereço do nó blockchain é inválido."
            );
        }

        this.web3j = Web3j.build(
            new HttpService(endereco)
        );
    }

    // Consulta a versão do cliente conectado.
    public String obterVersaoCliente() throws IOException {

        Web3ClientVersion resposta =
            web3j.web3ClientVersion().send();

        return resposta.getWeb3ClientVersion();
    }

    // Consulta o identificador da rede.
    public String obterChainId() throws IOException {

        EthChainId resposta =
            web3j.ethChainId().send();

        return resposta.getChainId().toString();
    }

    // Disponibiliza o cliente Web3j para outras classes.
    public Web3j getWeb3j() {
        return web3j;
    }


    public String obterNumeroBloco() throws IOException {
        EthBlockNumber resposta =
            web3j.ethBlockNumber().send();

        return resposta.getBlockNumber().toString();
    }

    // Encerra os recursos da conexão.
    @Override
    public void close() {
        web3j.shutdown();
    }
}