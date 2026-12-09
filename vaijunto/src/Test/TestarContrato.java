package vaijunto.src.Test;

import java.io.IOException;
import java.math.BigInteger;

import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.gas.StaticGasProvider;

import vaijunto.src.Test.EventoTeste;
import vaijunto.src.Blockchain.conexaoblockchain;

import org.web3j.tuples.generated.Tuple4;
import org.web3j.crypto.WalletUtils;

public class TestarContrato {

    private static final String ENDERECO_NODO = "http://localhost:8545";

    private static final String ENDERECO_CONTRATO =
            "0xff8e7635b144ed088d86f6e6a149027c0f703d3c";

    private static final String CAMINHO_CARTEIRA =
            "wallets/UTC--2026-12-07T21-19-04.607019661Z--1447cdec74a1a3699741148ecfc78c229aab6cec.json";

    public static void main(String[] args) {

        try (
            conexaoblockchain conexao =
                    new conexaoblockchain(ENDERECO_NODO)
        ) {

            Web3j web3j = conexao.getWeb3j();

            // Recupera a carteira da aplicação.
            String senha = System.getenv("WALLET_PASSWORD");

            if (senha == null || senha.isBlank()) {
                throw new IllegalStateException(
                    "A variável WALLET_PASSWORD não foi definida."
                );
            }

            Credentials carteira = WalletUtils.loadCredentials(
                senha,
                CAMINHO_CARTEIRA
            );

            // Configura o pagamento de gás.
            BigInteger gasPrice = web3j.ethGasPrice()
                    .send()
                    .getGasPrice();

            StaticGasProvider gasProvider =
                    new StaticGasProvider(
                        gasPrice,
                        BigInteger.valueOf(500_000)
                    );

            // Carrega o contrato já implantado.
            EventoTeste contrato = EventoTeste.load(
                ENDERECO_CONTRATO,
                web3j,
                carteira,
                gasProvider
            );

            System.out.println("=== TESTE DO CONTRATO ===");

            // 1. Consulta a quantidade de eventos antes do registro.
            BigInteger totalAntes =
                    contrato.totalEventos().send();

            System.out.println(
                "Eventos antes: " + totalAntes
            );

            // 2. Registra um novo evento na blockchain.
            String descricao =
                    "Teste de integracao blockchain do VAIJUNTO";

            System.out.println("\nRegistrando evento...");

            TransactionReceipt recibo =
                    contrato.registrarEvento(descricao).send();

            if (!"0x1".equals(recibo.getStatus())) {
                throw new IllegalStateException(
                    "A transacao de registro falhou."
                );
            }

            System.out.println(
                "Transacao confirmada: " + recibo.getTransactionHash()
            );

            // 3. Consulta a quantidade de eventos depois do registro.
            BigInteger totalDepois =
                    contrato.totalEventos().send();

            System.out.println(
                "Eventos depois: " + totalDepois
            );

            // O novo evento recebe o próximo ID disponível.
            BigInteger idEvento =
                    totalAntes.add(BigInteger.ONE);

            // 4. Consulta os dados do evento registrado.
            Tuple4<BigInteger, String, BigInteger, String> evento =
                    contrato.consultarEvento(idEvento).send();

            System.out.println("\n=== EVENTO CONSULTADO ===");
            System.out.println("ID: " + evento.component1());
            System.out.println("Autor: " + evento.component2());
            System.out.println("Timestamp: " + evento.component3());
            System.out.println("Descricao: " + evento.component4());

            // 5. Confere se os dados foram armazenados corretamente.
            if (!descricao.equals(evento.component4())) {
                throw new IllegalStateException(
                    "A descricao consultada nao corresponde ao registro."
                );
            }

            if (!totalDepois.equals(totalAntes.add(BigInteger.ONE))) {
                throw new IllegalStateException(
                    "A quantidade de eventos nao foi incrementada corretamente."
                );
            }

            System.out.println(
                "\nTESTE CONCLUIDO COM SUCESSO!"
            );

        } catch (Exception e) {
            System.err.println(
                "Erro durante o teste: " + e.getMessage()
            );
            e.printStackTrace();
        }
    }
}
