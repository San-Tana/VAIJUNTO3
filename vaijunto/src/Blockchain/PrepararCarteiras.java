
package vaijunto.src.Blockchain;

import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;

public class PrepararCarteiras {

    public static void main(String[] args) throws Exception {

        String[] variaveis = {
                "WALLET_PASSWORD",
                "COMPANY_WALLET_PASSWORD",
                "USER_WALLET_PASSWORD"
        };

        // Confere as senhas antes de criar qualquer carteira.
        for (String variavel : variaveis) {
            String senha = System.getenv(variavel);

            if (senha == null || senha.isBlank()) {
                throw new IllegalStateException(
                        "Variável " + variavel + " não configurada."
                );
            }
        }

        System.out.println("=== PREPARAÇÃO DAS CARTEIRAS ===");

        // Cria ou recupera a carteira administrativa.
        Credentials administrador =
                GerenciadorCarteiraAdministrativa.criarOuCarregar();

        System.out.println(
                "ADMINISTRADOR: " + administrador.getAddress()
        );

        // Cria ou recupera as carteiras institucionais.
        String[] empresas = {"EMP_A", "EMP_B", "EMP_C"};

        for (String empresa : empresas) {

            Credentials carteira =
                    GerenciadorCarteirasEmpresas.criarOuCarregar(
                            empresa
                    );

            System.out.println(
                    empresa + ": " + carteira.getAddress()
            );
        }

        // Prepara a pasta das futuras carteiras individuais.
        Files.createDirectories(Path.of("wallets", "usuarios"));

        System.out.println(
                "\nCarteiras preparadas com sucesso!"
        );
    }
}
