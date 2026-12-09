package vaijunto.src.Blockchain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class blockchain {

    private final List<bloco> blocos;

    public blockchain() {

        this.blocos = new ArrayList<>();

        // Toda blockchain começa com um bloco inicial.
        criarBlocoInicial();
    }

    private void criarBlocoInicial() {

        bloco genesis = new bloco(
            0,
            Instant.now(),
            "GENESIS",
            "0".repeat(64)
        );

        blocos.add(genesis);
    }

    public synchronized bloco adicionarBloco(String dados) {

        if (dados == null || dados.isBlank()) {
            throw new IllegalArgumentException(
                "Os dados do bloco não podem ser vazios."
            );
        }

        bloco anterior = blocos.get(blocos.size() - 1);

        bloco novoBloco = new bloco(
            anterior.getIndice() + 1,
            Instant.now(),
            dados,
            anterior.getHash()
        );

        blocos.add(novoBloco);

        return novoBloco;
    }

    public synchronized boolean validarCadeia() {

        for (int i = 0; i < blocos.size(); i++) {

            bloco atual = blocos.get(i);

            // Verifica se o índice está correto.
            if (atual.getIndice() != i) {
                return false;
            }

            // Verifica se o hash anterior corresponde ao bloco anterior.
            if (i > 0) {

                bloco anterior = blocos.get(i - 1);

                if (!atual.getHashAnterior()
                        .equals(anterior.getHash())) {
                    return false;
                }
            }

            // Recalcula o hash e compara com o armazenado.
            bloco verificado = new bloco(
                atual.getIndice(),
                atual.getTimestamp(),
                atual.getDados(),
                atual.getHashAnterior()
            );

            if (!atual.getHash().equals(verificado.getHash())) {
                return false;
            }
        }

        return true;
    }

    public synchronized List<bloco> getBlocos() {
        return Collections.unmodifiableList(
            new ArrayList<>(blocos)
        );
    }
}