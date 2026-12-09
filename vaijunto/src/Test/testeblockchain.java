package vaijunto.src.Test;

import java.io.IOException;

import vaijunto.src.Blockchain.conexaoblockchain;

public class testeblockchain {

    public static void main(String[] args) {

        String endereco = "http://localhost:8545";

        try (conexaoblockchain conexao =
                 new conexaoblockchain(endereco)) {

            System.out.println("=== TESTE DE CONEXÃO BESU ===");

            // Consulta a versão do cliente
            String versao = conexao.obterVersaoCliente();
            System.out.println("Cliente: " + versao);

            // Consulta o identificador da rede
            String chainId = conexao.obterChainId();
            System.out.println("Chain ID: " + chainId);

            // Consulta o bloco mais recente
            String bloco = conexao.obterNumeroBloco();
            System.out.println("Bloco atual: " + bloco);

            System.out.println("\nConexão realizada com sucesso!");

        } catch (IOException e) {

            System.err.println("Erro ao comunicar com a blockchain:");
            e.printStackTrace();

        } catch (Exception e) {

            System.err.println("Erro inesperado:");
            e.printStackTrace();
        }
    }
}
