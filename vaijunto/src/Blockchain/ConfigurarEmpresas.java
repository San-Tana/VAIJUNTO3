
package vaijunto.src.Blockchain;

import java.math.BigInteger;

import org.web3j.utils.Convert;

public class ConfigurarEmpresas {

    // Saldo nativo desejado para cada empresa: 10 ETH.
    private static final BigInteger SALDO_EMPRESA =
            Convert.toWei("10", Convert.Unit.ETHER)
                    .toBigIntegerExact();

    public static void main(String[] args) throws Exception {

        String[] empresas = {"EMP_A", "EMP_B", "EMP_C"};

        System.out.println("=== CONFIGURACAO DAS EMPRESAS ===");

        try (ServicoBlockchain blockchain =
                new ServicoBlockchain()) {

            // Confere a carteira administrativa.
            if (!blockchain.carteiraAtualEhAdministradora()) {
                throw new IllegalStateException(
                        "A carteira atual nao e administradora."
                );
            }

            for (String empresa : empresas) {

                String endereco =
                        GerenciadorCarteirasEmpresas
                                .obterEndereco(empresa);

                System.out.println("\nEmpresa: " + empresa);
                System.out.println("Carteira: " + endereco);

                // Autoriza a empresa no contrato.
                blockchain.autorizarEmpresa(empresa);

                System.out.println("Empresa autorizada.");

                // Consulta o saldo nativo atual.
                BigInteger saldo =
                        blockchain.consultarSaldoNativo(endereco);

                // Financia somente o valor que estiver faltando.
                if (saldo.compareTo(SALDO_EMPRESA) < 0) {

                    BigInteger valor =
                            SALDO_EMPRESA.subtract(saldo);

                    blockchain.financiarGasEmpresa(
                            empresa,
                            valor
                    );

                    System.out.println("Carteira financiada.");

                } else {
                    System.out.println(
                            "Carteira ja possui saldo suficiente."
                    );
                }

                BigInteger saldoFinal =
                        blockchain.consultarSaldoNativo(endereco);

                System.out.println(
                        "Saldo final: "
                        + Convert.fromWei(
                                saldoFinal.toString(),
                                Convert.Unit.ETHER
                        )
                        + " ETH"
                );
            }
        }

        System.out.println(
                "\nEmpresas configuradas com sucesso!"
        );
    }
}
