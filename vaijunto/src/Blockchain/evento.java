package vaijunto.src.Blockchain;

import java.time.Instant;
import java.util.UUID;

public record evento(
    String idEvento,
    tipoevento tipo,
    String empresa,
    String entidadeId,
    Instant ocorridoEm,
    String dados
) {

    public evento {

        if (idEvento == null || idEvento.isBlank()
                || tipo == null
                || empresa == null || empresa.isBlank()
                || entidadeId == null || entidadeId.isBlank()
                || ocorridoEm == null
                || dados == null) {

            throw new IllegalArgumentException(
                "Os dados do evento são inválidos."
            );
        }
    }

    public static evento criar(
            tipoevento tipo,
            String empresa,
            String entidadeId,
            String dados) {

        return new evento(
            UUID.randomUUID().toString(),
            tipo,
            empresa,
            entidadeId,
            Instant.now(),
            dados
        );
    }

    public String serializar() {

        StringBuilder conteudo = new StringBuilder();

        adicionarCampo(conteudo, idEvento);
        adicionarCampo(conteudo, tipo.name());
        adicionarCampo(conteudo, empresa);
        adicionarCampo(conteudo, entidadeId);
        adicionarCampo(conteudo, ocorridoEm.toString());
        adicionarCampo(conteudo, dados);

        return conteudo.toString();
    }

    private void adicionarCampo(StringBuilder destino, String valor) {

        destino.append(valor.length())
               .append(':')
               .append(valor);
    }
}