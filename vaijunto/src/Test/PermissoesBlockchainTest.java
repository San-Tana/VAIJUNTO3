package vaijunto.src.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.web3j.utils.Convert;

import vaijunto.src.Blockchain.ServicoBlockchain;

public class PermissoesBlockchainTest  {

    private static final String CARTEIRA_ADMIN =
        "0x1447cdec74a1a3699741148ecfc78c229aab6cec";

    private static final String CARTEIRA_GUN =
        "0x66c9b561e6b8c136b1a1a19fefac29c68b1a3657";

    @Test
    public void testarPermissoesESaldos() throws Exception {

        try (ServicoBlockchain blockchain =
                new ServicoBlockchain()) {

            // 1. Verifica o administrador registrado no contrato
            String administrador =
                blockchain.consultarAdministrador();

            System.out.println(
                "Administrador do contrato: " + administrador
            );

            assertEquals(
                CARTEIRA_ADMIN.toLowerCase(),
                administrador.toLowerCase(),
                "O administrador do contrato não corresponde à carteira esperada."
            );

            // 2. Verifica a autorização da carteira administrativa
            assertTrue(
                blockchain.carteiraAtualEhAdministradora(),
                "A carteira carregada pelo Java não é administradora."
            );

            // 3. Consulta o saldo nativo do administrador
            BigInteger saldoAdmin =
                blockchain.consultarSaldoNativo(CARTEIRA_ADMIN);

            System.out.println(
                "Saldo administrativo: "
                + Convert.fromWei(saldoAdmin.toString(), Convert.Unit.ETHER)
                + " ETH"
            );

            assertTrue(
                saldoAdmin.signum() >= 0,
                "Saldo administrativo inválido."
            );

            // 4. Consulta o saldo nativo de Gun
            BigInteger saldoGun =
                blockchain.consultarSaldoNativo(CARTEIRA_GUN);

            System.out.println(
                "Saldo ETH de Gun: "
                + Convert.fromWei(saldoGun.toString(), Convert.Unit.ETHER)
                + " ETH"
            );

            assertTrue(
                saldoGun.signum() >= 0,
                "Saldo de ETH de Gun inválido."
            );

            // 5. Consulta a identidade registrada de Gun
            String identidade =
                blockchain.consultarIdentidade(CARTEIRA_GUN);

            System.out.println(
                "Identidade registrada de Gun: " + identidade
            );

            assertNotNull(identidade);
            assertFalse(
                identidade.equalsIgnoreCase(
                    "0x" + "0".repeat(64)
                ),
                "Gun não possui identidade registrada."
            );
        }
    }
}
