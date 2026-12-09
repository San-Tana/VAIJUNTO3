
package vaijunto.src.Blockchain;

import java.nio.file.Files;
import java.nio.file.Path;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;

import vaijunto.src.model.cliente;

public final class GerenciadorCarteiras {

    private static final Path PASTA_CARTEIRAS =
            Path.of("wallets", "usuarios");

    private static final String VARIAVEL_SENHA =
            "USER_WALLET_PASSWORD";

    private GerenciadorCarteiras() {}

    // Recupera a senha administrativa usada para criptografar
    // os arquivos keystore dos usuários.
    private static String obterSenha() {

        String senha = System.getenv(VARIAVEL_SENHA);

        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "Variável USER_WALLET_PASSWORD não configurada."
            );
        }

        return senha;
    }

    // =====================================================
    // CRIAR CARTEIRA INDIVIDUAL
    // =====================================================

    public static void criarPara(cliente usuario)
            throws Exception {

        if (usuario == null) {
            throw new IllegalArgumentException(
                    "Usuário não informado."
            );
        }

        usuario.garantirIdentidade();

        if (usuario.getEnderecoCarteira() != null
                || usuario.getCaminhoCarteira() != null) {
            throw new IllegalStateException(
                    "Usuário já possui uma carteira associada."
            );
        }

        Files.createDirectories(PASTA_CARTEIRAS);

        String senha = obterSenha();

        // Gera um novo keystore Ethereum criptografado.
        String nomeArquivo = WalletUtils.generateNewWalletFile(
                senha,
                PASTA_CARTEIRAS.toFile()
        );

        Path caminho = PASTA_CARTEIRAS
                .resolve(nomeArquivo)
                .toAbsolutePath()
                .normalize();

        try {

            // Confirma que o arquivo pode ser carregado.
            Credentials credenciais =
                    WalletUtils.loadCredentials(
                            senha,
                            caminho.toString()
                    );

            // Associa os dados públicos ao usuário.
            usuario.setCarteira(
                    credenciais.getAddress(),
                    caminho.toString()
            );

            System.out.println(
                    "Carteira criada para "
                    + usuario.getUsuario()
                    + ": "
                    + credenciais.getAddress()
            );

        } catch (Exception e) {

            // Evita deixar um arquivo órfão.
            Files.deleteIfExists(caminho);

            throw new Exception(
                    "Não foi possível inicializar a carteira do usuário.",
                    e
            );
        }
    }

    // =====================================================
    // CARREGAR CARTEIRA EXISTENTE
    // =====================================================

    public static Credentials carregar(cliente usuario)
            throws Exception {

        if (usuario == null
                || usuario.getEnderecoCarteira() == null
                || usuario.getCaminhoCarteira() == null) {

            throw new IllegalStateException(
                    "Usuário não possui carteira cadastrada."
            );
        }

        Path pasta = PASTA_CARTEIRAS
                .toAbsolutePath()
                .normalize();

        Path caminho = Path.of(
                usuario.getCaminhoCarteira()
        ).toAbsolutePath().normalize();

        // Impede que o caminho salvo no JSON aponte
        // para arquivos fora da pasta de carteiras.
        if (!caminho.startsWith(pasta)) {
            throw new SecurityException(
                    "Caminho de carteira inválido."
            );
        }

        if (!Files.exists(caminho)) {
            throw new IllegalStateException(
                    "Arquivo da carteira não encontrado."
            );
        }

        Credentials credenciais =
                WalletUtils.loadCredentials(
                        obterSenha(),
                        caminho.toString()
                );

        // Confere se o arquivo realmente corresponde
        // ao endereço registrado no usuário.
        if (!credenciais.getAddress().equalsIgnoreCase(
                usuario.getEnderecoCarteira()
        )) {
            throw new SecurityException(
                    "O endereço da carteira não corresponde ao usuário."
            );
        }

        return credenciais;
    }

    // =====================================================
    // REMOVER ARQUIVO EM CASO DE FALHA NO CADASTRO
    // =====================================================

    public static void removerCarteira(cliente usuario) {

        if (usuario == null
                || usuario.getCaminhoCarteira() == null) {
            return;
        }

        try {

            Path pasta = PASTA_CARTEIRAS
                    .toAbsolutePath()
                    .normalize();

            Path caminho = Path.of(
                    usuario.getCaminhoCarteira()
            ).toAbsolutePath().normalize();

            if (caminho.startsWith(pasta)) {
                Files.deleteIfExists(caminho);
            }

        } catch (Exception e) {

            System.err.println(
                    "Não foi possível remover o keystore: "
                    + e.getMessage()
            );
        }
    }
}
