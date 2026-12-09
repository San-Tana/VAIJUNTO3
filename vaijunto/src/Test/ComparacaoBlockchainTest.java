package vaijunto.src.Server;

import vaijunto.src.model.corrida;
import vaijunto.src.model.data;

import org.junit.jupiter.api.Test;

import org.web3j.tuples.generated.Tuple10;

import java.math.BigInteger;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ComparacaoBlockchainTest {

    @Test
    void deveConfirmarCorridaQuandoDadosCoincidem() {

        // Dados locais da corrida.
        corrida local = new corrida(
                "CAR001",
                "motorista1",
                "Feira de Santana",
                "Salvador",
                new data("10", "12", "2026", "08:30"),
                3,
                5000,
                List.of("Feira de Santana", "Salvador")
        );

        String idGlobal = "EMP1-CAR001";
        String idMotorista = "EMP1-MOT001";

        local.registrarMotoristaHistorico(idMotorista);

        long horario = local.getHorario()
                .paraLocalDateTime()
                .atZone(ZoneId.systemDefault())
                .toEpochSecond();

        // Simula os dados retornados pela blockchain.
        Tuple10<String, String, String, String,
                BigInteger, BigInteger, BigInteger,
                BigInteger, BigInteger, BigInteger> resposta =
                new Tuple10<>(
                        idGlobal,
                        idMotorista,
                        "Feira de Santana",
                        "Salvador",
                        BigInteger.valueOf(horario),
                        BigInteger.valueOf(3),
                        BigInteger.valueOf(5000),
                        BigInteger.ZERO,
                        BigInteger.ZERO,
                        BigInteger.ZERO
                );

        boolean resultado = servicosServidor.compararDadosBlockchain(
                local,
                idGlobal,
                idMotorista,
                resposta
        );

        assertTrue(resultado);

        assertEquals(
                corrida.StatusBlockchain.CONFIRMADA,
                local.getStatusBlockchain()
        );
    }
}