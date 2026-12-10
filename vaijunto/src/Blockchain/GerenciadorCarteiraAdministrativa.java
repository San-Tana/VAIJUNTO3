package vaijunto.src.Blockchain;

import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;

public final class GerenciadorCarteiraAdministrativa {

    private static final Path PASTA = Path.of("wallets");
    private static final Path CAMINHO =
            PASTA.resolve("administrador.json");

    private static final String VARIAVEL_SENHA =
            "WALLET_PASSWORD";

    private GerenciadorCarteiraAdministrativa() {}

    private static String obterSenha() {
        String senha = System.getenv(VARIAVEL_SENHA);

        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "Variável WALLET_PASSWORD não configurada."
            );
        }

        return senha;
    }

    // Reutiliza a carteira existente ou cria uma nova.
    public static Credentials criarOuCarregar()
            throws Exception {

        Path caminho = CAMINHO.toAbsolutePath().normalize();

        if (Files.exists(caminho)) {
            return carregar();
        }

        Files.createDirectories(PASTA);

        String arquivoTemporario =
                WalletUtils.generateNewWalletFile(
                        obterSenha(),
                        PASTA.toFile()
                );

        Path temporario = PASTA.resolve(arquivoTemporario)
                .toAbsolutePath()
                .normalize();

        try {
            // Não substitui um arquivo que já exista.
            Files.move(temporario, caminho);
        } catch (Exception e) {
            Files.deleteIfExists(temporario);
            throw e;
        }

        return carregar();
    }

    // Carrega a carteira administrativa existente.
    public static Credentials carregar()
            throws Exception {

        Path pasta = PASTA.toAbsolutePath().normalize();
        Path caminho = CAMINHO.toAbsolutePath().normalize();

        if (!caminho.startsWith(pasta)
                || !Files.exists(caminho)) {
            throw new IllegalStateException(
                    "Carteira administrativa não encontrada."
            );
        }

        return WalletUtils.loadCredentials(
                obterSenha(),
                caminho.toString()
        );
    }

    // Retorna somente o endereço público.
    public static String obterEndereco()
            throws Exception {

        return carregar().getAddress();
    }
}
