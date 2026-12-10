
package vaijunto.src.Blockchain;

import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;

public final class GerenciadorCarteirasEmpresas {

    private static final Path PASTA =
            Path.of("wallets", "empresas");

    private static final String VARIAVEL_SENHA =
            "COMPANY_WALLET_PASSWORD";

    private GerenciadorCarteirasEmpresas() {}

    private static void validarEmpresa(String empresa) {
        if (!"EMP_A".equals(empresa)
                && !"EMP_B".equals(empresa)
                && !"EMP_C".equals(empresa)) {
            throw new IllegalArgumentException(
                    "Empresa não pertence ao consórcio."
            );
        }
    }

    private static String obterSenha() {
        String senha = System.getenv(VARIAVEL_SENHA);

        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "Variável COMPANY_WALLET_PASSWORD não configurada."
            );
        }

        return senha;
    }

    private static Path obterCaminho(String empresa) {
        validarEmpresa(empresa);

        return PASTA.resolve(empresa + ".json")
                .toAbsolutePath()
                .normalize();
    }

    // Cria uma carteira institucional uma única vez.
    public static Credentials criarPara(String empresa)
            throws Exception {

        Path caminho = obterCaminho(empresa);

        if (Files.exists(caminho)) {
            throw new IllegalStateException(
                    "A empresa já possui uma carteira."
            );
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
            Files.move(temporario, caminho);
        } catch (Exception e) {
            Files.deleteIfExists(temporario);
            throw e;
        }

        return carregar(empresa);
    }

    // Cria uma carteira ou reutiliza a existente.
    public static Credentials criarOuCarregar(String empresa)
            throws Exception {

        Path caminho = obterCaminho(empresa);

        if (Files.exists(caminho)) {
            return carregar(empresa);
        }

        return criarPara(empresa);
    }

    // Carrega a carteira institucional existente.
    public static Credentials carregar(String empresa)
            throws Exception {

        Path pasta = PASTA.toAbsolutePath().normalize();
        Path caminho = obterCaminho(empresa);

        if (!caminho.startsWith(pasta)
                || !Files.exists(caminho)) {
            throw new IllegalStateException(
                    "Carteira da empresa não encontrada: " + empresa
            );
        }

        return WalletUtils.loadCredentials(
                obterSenha(),
                caminho.toString()
        );
    }

    // Consulta o endereço público da carteira.
    public static String obterEndereco(String empresa)
            throws Exception {

        return carregar(empresa).getAddress();
    }
}
